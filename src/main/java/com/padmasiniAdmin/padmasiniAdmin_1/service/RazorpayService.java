package com.padmasiniAdmin.padmasiniAdmin_1.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

/** Thin wrapper over the Razorpay REST API (Payment Links). No SDK needed. */
@Service
public class RazorpayService {

    private static final String BASE = "https://api.razorpay.com/v1";

    @Value("${razorpay.key-id}")
    private String keyId;

    @Value("${razorpay.key-secret}")
    private String keySecret;

    @Value("${razorpay.webhook-secret:}")
    private String webhookSecret;

    private final RestTemplate rest = new RestTemplate();

    private HttpHeaders headers() {
        HttpHeaders h = new HttpHeaders();
        h.setBasicAuth(keyId, keySecret);
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    private Map<String, Object> call(HttpMethod method, String path, Object body) {
        try {
            ResponseEntity<Map<String, Object>> res = rest.exchange(
                    BASE + path, method, new HttpEntity<>(body, headers()),
                    new ParameterizedTypeReference<Map<String, Object>>() {});
            return res.getBody();
        } catch (HttpStatusCodeException e) {
            throw new IllegalStateException("Razorpay error: " + e.getResponseBodyAsString());
        }
    }

    public Map<String, Object> createPaymentLink(Map<String, Object> body) {
        return call(HttpMethod.POST, "/payment_links", body);
    }

    public Map<String, Object> fetchPaymentLink(String paymentLinkId) {
        return call(HttpMethod.GET, "/payment_links/" + paymentLinkId, null);
    }

    public Map<String, Object> cancelPaymentLink(String paymentLinkId) {
        return call(HttpMethod.POST, "/payment_links/" + paymentLinkId + "/cancel", null);
    }

    /** Razorpay signs the RAW webhook body with HMAC-SHA256 using the webhook secret. */
    public boolean verifyWebhookSignature(String rawBody, String signature) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            return false;   // webhook not used: every webhook call is rejected
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = HexFormat.of().formatHex(mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }
}