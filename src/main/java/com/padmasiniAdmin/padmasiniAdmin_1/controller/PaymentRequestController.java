package com.padmasiniAdmin.padmasiniAdmin_1.controller;

import java.math.BigDecimal;
import java.util.Map;
import java.util.NoSuchElementException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.padmasiniAdmin.padmasiniAdmin_1.model.PaymentRequest;
import com.padmasiniAdmin.padmasiniAdmin_1.service.PaymentRequestService;

/**
 * Admin payment requests (Razorpay Payment Link / QR).
 * Everything here is admin-only EXCEPT POST /api/payment-requests/webhook, which Razorpay calls
 * (it is protected by the HMAC signature instead of a login).
 */
@RestController
@RequestMapping("/api/payment-requests")
public class PaymentRequestController {

    private static final Logger log = LoggerFactory.getLogger(PaymentRequestController.class);

    private final PaymentRequestService service;

    public PaymentRequestController(PaymentRequestService service) {
        this.service = service;
    }

    public static class CreateReq {
        public String customerName;
        public String email;
        public String mobile;
        public String planName;
        public String period;
        public Integer months;
        public BigDecimal amount;       // rupees collected now, GST included
        public BigDecimal planTotal;    // rupees, total plan amount (optional)
    }

    @GetMapping
    public ResponseEntity<?> list() {
        return ResponseEntity.ok(service.list());
    }

    @PostMapping("/create")
    public ResponseEntity<?> create(@RequestBody CreateReq r) {
        try {
            return ResponseEntity.ok(service.create(r.customerName, r.email, r.mobile,
                    r.planName, r.period, r.months, r.amount, r.planTotal));
        } catch (Exception e) {
            return fail(HttpStatus.BAD_REQUEST, e);
        }
    }

    @PostMapping("/{id}/sync")
    public ResponseEntity<?> sync(@PathVariable String id) {
        try {
            return ResponseEntity.ok(service.sync(id));
        } catch (Exception e) {
            return fail(HttpStatus.BAD_REQUEST, e);
        }
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<?> cancel(@PathVariable String id) {
        try {
            return ResponseEntity.ok(service.cancel(id));
        } catch (Exception e) {
            return fail(HttpStatus.BAD_REQUEST, e);
        }
    }

    @PostMapping("/{id}/send-link")
    public ResponseEntity<?> sendLink(@PathVariable String id) {
        try {
            return ResponseEntity.ok(service.emailLink(id));
        } catch (Exception e) {
            return fail(HttpStatus.BAD_REQUEST, e);
        }
    }

    @PostMapping("/{id}/resend")
    public ResponseEntity<?> resend(@PathVariable String id) {
        try {
            return ResponseEntity.ok(service.resendInvoice(id));
        } catch (Exception e) {
            return fail(HttpStatus.BAD_REQUEST, e);
        }
    }

    @GetMapping("/{id}/invoice")
    public ResponseEntity<?> invoice(@PathVariable String id) {
        try {
            PaymentRequest p = service.get(id);
            byte[] pdf = service.invoicePdf(id);
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + service.fileName(p) + "\"")
                    .body(pdf);
        } catch (Exception e) {
            return fail(HttpStatus.BAD_REQUEST, e);
        }
    }

    /** Admin pastes the payment ID the client sent -> confirms it is a real, paid payment. */
    @GetMapping("/by-payment-id/{paymentId}")
    public ResponseEntity<?> byPaymentId(@PathVariable String paymentId) {
        try {
            return ResponseEntity.ok(service.findByPaymentId(paymentId));
        } catch (NoSuchElementException e) {
            return fail(HttpStatus.NOT_FOUND, e);
        }
    }

    // ── Razorpay webhook ────────────────────────────────────────────────────
    @PostMapping("/webhook")
    public ResponseEntity<String> webhook(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature) {
        try {
            service.handleWebhook(rawBody, signature);
            return ResponseEntity.ok("ok");
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("invalid signature");
        } catch (Exception e) {
            log.error("Webhook processing failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("error"); // Razorpay will retry
        }
    }

    private ResponseEntity<?> fail(HttpStatus status, Exception e) {
        return ResponseEntity.status(status)
                .body(Map.of("status", "fail", "message", String.valueOf(e.getMessage())));
    }
}