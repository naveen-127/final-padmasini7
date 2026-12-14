package com.padmasiniAdmin.padmasiniAdmin_1.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.padmasiniAdmin.padmasiniAdmin_1.model.PaymentRequest;
import com.padmasiniAdmin.padmasiniAdmin_1.repository.PaymentRequestRepository;

@Service
public class PaymentRequestService {

    private static final Logger log = LoggerFactory.getLogger(PaymentRequestService.class);
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final PaymentRequestRepository repo;
    private final RazorpayService razorpay;
    private final InvoiceNumberService numbers;
    private final InvoicePdfService pdf;
    private final PaymentEmailService mail;
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${app.payment.link-expiry-days:7}")
    private int expiryDays;

    public PaymentRequestService(PaymentRequestRepository repo, RazorpayService razorpay,
                                 InvoiceNumberService numbers, InvoicePdfService pdf,
                                 PaymentEmailService mail) {
        this.repo = repo;
        this.razorpay = razorpay;
        this.numbers = numbers;
        this.pdf = pdf;
        this.mail = mail;
    }

    // ── Create the Razorpay Payment Link ────────────────────────────────────
    public PaymentRequest create(String name, String email, String mobile, String planName,
                                 String period, Integer months, BigDecimal amount, BigDecimal planTotal) {
        if (blank(name)) throw new IllegalArgumentException("Client name is required");
        if (blank(email) || !email.contains("@")) throw new IllegalArgumentException("A valid client email is required");
        if (blank(planName)) throw new IllegalArgumentException("Plan name is required");
        if (amount == null || amount.compareTo(BigDecimal.ONE) < 0) throw new IllegalArgumentException("Amount must be at least Rs. 1");

        long paise = amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();

        // what this client already paid for the same plan, and the total plan amount
        long paidAlready = repo.findByEmailIgnoreCaseAndPlanNameIgnoreCaseAndStatus(email.trim(), planName.trim(), "PAID")
                .stream().mapToLong(o -> o.amountPaise).sum();
        long planTotalPaise = paidAlready + paise;                    // no total given -> this payment completes the plan
        if (planTotal != null && planTotal.signum() > 0) {
            planTotalPaise = planTotal.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
            if (planTotalPaise < paidAlready + paise) {
                throw new IllegalArgumentException(
                        "Total plan amount cannot be less than the amount already paid plus this payment");
            }
        }
        String periodLabel = blank(period) ? "Custom" : period;
        String ref = "PR" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);

        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("name", name.trim());
        customer.put("email", email.trim());
        String contact = normalizePhone(mobile);
        if (contact != null) customer.put("contact", contact);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", paise);
        body.put("currency", "INR");
        body.put("accept_partial", false);
        body.put("description", planName.trim() + " - " + periodLabel);
        body.put("reference_id", ref);
        body.put("customer", customer);
        body.put("notify", Map.of("sms", false, "email", false));   // we send the mail ourselves
        body.put("reminder_enable", false);
        body.put("expire_by", Instant.now().plus(expiryDays, ChronoUnit.DAYS).getEpochSecond());
        body.put("notes", Map.of("planName", planName.trim(), "period", periodLabel));

        Map<String, Object> res = razorpay.createPaymentLink(body);

        PaymentRequest p = new PaymentRequest();
        p.referenceId = ref;
        p.customerName = name.trim();
        p.email = email.trim();
        p.mobile = mobile == null ? "" : mobile.trim();
        p.planName = planName.trim();
        p.period = periodLabel;
        p.months = months;
        p.amountPaise = paise;
        p.planTotalPaise = planTotalPaise;
        p.paymentLinkId = String.valueOf(res.get("id"));
        p.shortUrl = String.valueOf(res.get("short_url"));
        p.status = "CREATED";
        p.createdAt = Instant.now();
        return repo.save(p);
    }

    public List<PaymentRequest> list() {
        return repo.findAllByOrderByCreatedAtDesc();
    }

    public PaymentRequest get(String id) {
        return repo.findById(id).orElseThrow(() -> new NoSuchElementException("Payment request not found"));
    }

    public PaymentRequest findByPaymentId(String paymentId) {
        return repo.findByPaymentId(paymentId.trim())
                .orElseThrow(() -> new NoSuchElementException("No payment found with this payment ID"));
    }

    // ── Webhook (Razorpay -> us). Signature is verified before anything is trusted ──
    public void handleWebhook(String rawBody, String signature) throws Exception {
        if (signature == null || !razorpay.verifyWebhookSignature(rawBody, signature)) {
            throw new SecurityException("Invalid webhook signature");
        }

        JsonNode root = mapper.readTree(rawBody);
        String event = root.path("event").asText();
        JsonNode link = root.path("payload").path("payment_link").path("entity");
        JsonNode pay = root.path("payload").path("payment").path("entity");
        String linkId = link.path("id").asText();

        PaymentRequest p = repo.findByPaymentLinkId(linkId).orElse(null);
        if (p == null) {
            log.warn("Webhook {} for unknown payment link {}", event, linkId);
            return;
        }

        switch (event) {
            case "payment_link.paid" -> markPaid(p.id, pay.path("id").asText(null), pay.path("method").asText(null));
            case "payment_link.expired" -> setStatusIfOpen(p, "EXPIRED");
            case "payment_link.cancelled" -> setStatusIfOpen(p, "CANCELLED");
            default -> log.info("Ignoring webhook event {}", event);
        }
    }

    // ── Manual "Refresh" (asks Razorpay directly; useful on localhost without a webhook) ──
    @SuppressWarnings("unchecked")
    public PaymentRequest sync(String id) {
        PaymentRequest p = get(id);
        if ("PAID".equals(p.status)) return p;

        Map<String, Object> link = razorpay.fetchPaymentLink(p.paymentLinkId);
        String status = String.valueOf(link.get("status"));

        if ("paid".equals(status)) {
            String paymentId = null;
            String method = null;
            Object payments = link.get("payments");
            if (payments instanceof List<?> list) {
                for (Object o : list) {
                    Map<String, Object> m = (Map<String, Object>) o;
                    if ("captured".equals(String.valueOf(m.get("status")))) {
                        paymentId = String.valueOf(m.get("payment_id"));
                        method = m.get("method") == null ? null : String.valueOf(m.get("method"));
                        break;
                    }
                }
            }
            if (paymentId == null) {
                throw new IllegalStateException("Paid, but Razorpay did not return the payment ID yet. Try again in a minute.");
            }
            return markPaid(p.id, paymentId, method);
        }
        if ("expired".equals(status)) return setStatusIfOpen(p, "EXPIRED");
        if ("cancelled".equals(status)) return setStatusIfOpen(p, "CANCELLED");
        return p;
    }

    public PaymentRequest cancel(String id) {
        PaymentRequest p = get(id);
        if (!"CREATED".equals(p.status)) throw new IllegalStateException("Only unpaid requests can be cancelled");
        razorpay.cancelPaymentLink(p.paymentLinkId);
        p.status = "CANCELLED";
        return repo.save(p);
    }

    // ── Paid: save, number the invoice, generate PDF, send the mail ─────────
    // synchronized + re-read from DB => Razorpay webhook retries can't create two invoices
    private synchronized PaymentRequest markPaid(String id, String paymentId, String method) {
        PaymentRequest p = get(id);

        if (!"PAID".equals(p.status)) {
            p.status = "PAID";
            p.paymentId = paymentId;
            p.paymentMethod = method;
            p.paidAt = Instant.now();
        }
        if (p.invoiceNo == null) {
            p.invoiceNo = numbers.next(LocalDate.now(IST));
        }
        p = repo.save(p);

        if (!p.emailSent) {
            sendInvoice(p);
        }
        return p;
    }

    public PaymentRequest resendInvoice(String id) {
        PaymentRequest p = get(id);
        if (!"PAID".equals(p.status)) throw new IllegalStateException("Payment is not completed yet");
        sendInvoice(p);
        return p;
    }

    private void sendInvoice(PaymentRequest p) {
        try {
            long before = paidBefore(p);
            byte[] bytes = pdf.generate(p, before);
            mail.sendInvoice(p, bytes, fileName(p), dueAfter(p, before));
            p.emailSent = true;
            p.emailError = null;
        } catch (Exception e) {
            log.error("Invoice mail failed for {}", p.paymentId, e);
            p.emailSent = false;
            p.emailError = e.getMessage();
        }
        repo.save(p);
    }

    public byte[] invoicePdf(String id) throws Exception {
        PaymentRequest p = get(id);
        if (!"PAID".equals(p.status)) throw new IllegalStateException("Invoice is available only after payment");
        return pdf.generate(p, paidBefore(p));
    }

    public String fileName(PaymentRequest p) {
        return "Invoice_" + String.valueOf(p.invoiceNo).replace("/", "-") + ".pdf";
    }

    public PaymentRequest emailLink(String id) throws Exception {
        PaymentRequest p = get(id);
        if (!"CREATED".equals(p.status)) throw new IllegalStateException("This link is no longer active");
        mail.sendPaymentLink(p);
        return p;
    }

    // ── helpers ──────────────────────────────────────────────────────────────
    // paid for the same client + plan BEFORE this payment (so every invoice shows its own balance)
    private long paidBefore(PaymentRequest p) {
        return repo.findByEmailIgnoreCaseAndPlanNameIgnoreCaseAndStatus(p.email, p.planName, "PAID").stream()
                .filter(o -> o.id != null && !o.id.equals(p.id)
                        && o.paidAt != null && p.paidAt != null && o.paidAt.isBefore(p.paidAt))
                .mapToLong(o -> o.amountPaise).sum();
    }

    // balance left after this payment; -1 = old record without a plan total
    private long dueAfter(PaymentRequest p, long before) {
        return p.planTotalPaise > 0 ? Math.max(0, p.planTotalPaise - before - p.amountPaise) : -1;
    }

    private PaymentRequest setStatusIfOpen(PaymentRequest p, String status) {
        if ("CREATED".equals(p.status)) {
            p.status = status;
            return repo.save(p);
        }
        return p;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static String normalizePhone(String raw) {
        if (raw == null) return null;
        String d = raw.replaceAll("\\D", "");
        if (d.length() == 10) return "+91" + d;
        if (d.length() == 12 && d.startsWith("91")) return "+" + d;
        return d.length() >= 8 ? "+" + d : null;
    }
}