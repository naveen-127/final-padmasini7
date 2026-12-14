package com.padmasiniAdmin.padmasiniAdmin_1.model;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One payment request created by the admin (a Razorpay Payment Link sent to a client).
 * Stored in the "payment_requests" collection.
 * status: CREATED -> PAID | EXPIRED | CANCELLED
 */
@Document(collection = "payment_requests")
public class PaymentRequest {

    @Id
    public String id;

    public String referenceId;          // our own id sent to Razorpay (PRxxxxxxxx)

    // client details
    public String customerName;
    public String email;
    public String mobile;

    // what they are paying for
    public String planName;             // e.g. "NEET 2027"
    public String period;               // Monthly / Quarterly / Half Yearly / Yearly / "2 months"
    public Integer months;              // 1, 3, 6, 12 ...
    public long amountPaise;            // amount collected by THIS payment in paise (GST included)
    public long planTotalPaise;         // total plan amount in paise (0 = not given, old records)

    // razorpay
    @Indexed
    public String paymentLinkId;        // plink_xxx
    public String shortUrl;             // https://rzp.io/...
    public String status;

    // filled when paid
    @Indexed
    public String paymentId;            // pay_xxx  (the id the client can show you)
    public String paymentMethod;        // upi / card / netbanking / wallet
    public Instant paidAt;

    // invoice + mail
    public String invoiceNo;            // PLF/26-27/00046
    public boolean emailSent;
    public String emailError;

    public Instant createdAt;
}