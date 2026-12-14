package com.padmasiniAdmin.padmasiniAdmin_1.service;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import com.padmasiniAdmin.padmasiniAdmin_1.model.PaymentRequest;

import jakarta.mail.internet.MimeMessage;

@Service
public class PaymentEmailService {

    private final JavaMailSender mailSender;

    @Value("${app.mail.from}")
    private String from;

    @Value("${app.company.name:Padmasini Innovations Pvt. Ltd.}")
    private String companyName;

    public PaymentEmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    private static String rupees(long paise) {
        return BigDecimal.valueOf(paise).movePointLeft(2).setScale(2).toPlainString();
    }

    private static String row(String label, String value) {
        return "<tr><td style=\"padding:4px 16px 4px 0;color:#666\">" + label
                + "</td><td><b>" + value + "</b></td></tr>";
    }

    /** "Payment Successful!" mail with the invoice PDF attached. */
    public void sendInvoice(PaymentRequest p, byte[] pdf, String fileName, long duePaise) throws Exception {
        String name = HtmlUtils.htmlEscape(p.customerName);
        String plan = HtmlUtils.htmlEscape(p.planName);

        // plan total + balance rows (only for requests that have a plan total)
        String extra = "";
        if (p.planTotalPaise > 0) {
            extra = row("Total plan amount", "Rs. " + rupees(p.planTotalPaise))
                  + row("Balance due", duePaise > 0 ? "Rs. " + rupees(duePaise) : "Rs. 0.00 (fully paid)");
        }

        String html = """
                <div style="font-family:Arial,sans-serif;font-size:15px;color:#222;max-width:560px">
                  <h2 style="color:#2e7d32;margin:0 0 16px">Payment Successful!</h2>
                  <p>Hi %s,</p>
                  <p>Your <b>%s</b> plan has been activated successfully.</p>
                  <p>Please find the official invoice attached.</p>
                  <table style="border-collapse:collapse;margin:12px 0">
                    <tr><td style="padding:4px 16px 4px 0;color:#666">Amount paid</td><td><b>Rs. %s</b></td></tr>
                    <tr><td style="padding:4px 16px 4px 0;color:#666">Payment ID</td><td><b>%s</b></td></tr>
                    <tr><td style="padding:4px 16px 4px 0;color:#666">Invoice No</td><td><b>%s</b></td></tr>
                    %s
                  </table>
                  <p>Our team will share your login credentials shortly.</p>
                  <p>Regards,<br>%s</p>
                </div>
                """.formatted(name, plan, rupees(p.amountPaise),
                HtmlUtils.htmlEscape(String.valueOf(p.paymentId)),
                HtmlUtils.htmlEscape(String.valueOf(p.invoiceNo)),
                extra,
                HtmlUtils.htmlEscape(companyName));

        MimeMessage msg = mailSender.createMimeMessage();
        MimeMessageHelper h = new MimeMessageHelper(msg, true, "UTF-8");
        h.setFrom(from, companyName);
        h.setTo(p.email);
        h.setSubject("Payment Successful - " + p.planName + " | Invoice " + p.invoiceNo);
        h.setText(html, true);
        h.addAttachment(fileName, new ByteArrayResource(pdf), "application/pdf");
        mailSender.send(msg);
    }

    /** Sends the payment link to the client (the "Email link" button). */
    public void sendPaymentLink(PaymentRequest p) throws Exception {
        String html = """
                <div style="font-family:Arial,sans-serif;font-size:15px;color:#222;max-width:560px">
                  <p>Hi %s,</p>
                  <p>Please complete your payment of <b>Rs. %s</b> for <b>%s (%s)</b> using the secure link below.</p>
                  <p><a href="%s" style="background:#4f46e5;color:#fff;padding:10px 22px;border-radius:6px;text-decoration:none;display:inline-block">Pay now</a></p>
                  <p style="color:#666;font-size:13px">Or open: %s</p>
                  <p>After the payment, you will receive your invoice by email.</p>
                  <p>Regards,<br>%s</p>
                </div>
                """.formatted(
                HtmlUtils.htmlEscape(p.customerName), rupees(p.amountPaise),
                HtmlUtils.htmlEscape(p.planName), HtmlUtils.htmlEscape(p.period),
                p.shortUrl, p.shortUrl, HtmlUtils.htmlEscape(companyName));

        MimeMessage msg = mailSender.createMimeMessage();
        MimeMessageHelper h = new MimeMessageHelper(msg, true, "UTF-8");
        h.setFrom(from, companyName);
        h.setTo(p.email);
        h.setSubject("Payment link - " + p.planName);
        h.setText(html, true);
        mailSender.send(msg);
    }
}