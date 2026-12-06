package com.bookbyown.backend.integration;

import com.bookbyown.backend.config.RazorpayProperties;
import com.bookbyown.backend.exception.ApiException;
import com.razorpay.RazorpayClient;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/** Thin adapter around the Razorpay Java SDK. Never exposes the secret to clients. */
@Component
public class RazorpayGateway {
    private static final Logger log = LoggerFactory.getLogger(RazorpayGateway.class);
    private final RazorpayProperties properties;

    public RazorpayGateway(RazorpayProperties properties) { this.properties = properties; }

    public String createOrder(BigDecimal amount, String receipt) {
        try {
            JSONObject request = new JSONObject()
                    .put("amount", amount.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).intValue())
                    .put("currency", "INR")
                    .put("receipt", receipt);
            RazorpayClient client = new RazorpayClient(properties.getKeyId(), properties.getKeySecret());
            return client.orders.create(request).get("id");
        } catch (Exception e) {
            log.error("Razorpay order creation failed", e);
            throw ApiException.badRequest("Payment order could not be created: " + e.getMessage());
        }
    }

    public String createRefund(String paymentId, BigDecimal amount, String reason) {
        try {
            JSONObject request = new JSONObject()
                    .put("payment_id", paymentId)
                    .put("amount", amount.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).intValue())
                    .put("notes", new JSONObject().put("reason", reason == null ? "customer cancellation" : reason));
            RazorpayClient client = new RazorpayClient(properties.getKeyId(), properties.getKeySecret());
            return client.refunds.create(request).get("id");
        } catch (Exception e) {
            log.error("Razorpay refund failed", e);
            throw ApiException.badRequest("Refund could not be processed: " + e.getMessage());
        }
    }

    /** Razorpay checkout signature = HMAC_SHA256(order_id + '|' + payment_id, key_secret). */
    public boolean verifyCheckoutSignature(String orderId, String paymentId, String signature) {
        return signature != null && hmac(orderId + "|" + paymentId, properties.getKeySecret(), signature);
    }

    /** Webhook signature = HMAC_SHA256(raw_body, webhook_secret). */
    public boolean verifyWebhookSignature(String rawBody, String signature) {
        String secret = properties.getWebhookSecret() != null && !properties.getWebhookSecret().isBlank()
                ? properties.getWebhookSecret() : properties.getKeySecret();
        return signature != null && hmac(rawBody, secret, signature);
    }

    private boolean hmac(String payload, String secret, String expected) {
        if (secret == null || secret.isBlank()) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String computed = HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
            return MessageDigestCompare.constantTimeEquals(computed, expected);
        } catch (Exception e) {
            throw new IllegalStateException("Signature verification failed", e);
        }
    }

    private static final class MessageDigestCompare {
        static boolean constantTimeEquals(String a, String b) {
            if (a == null || b == null || a.length() != b.length()) return false;
            int diff = 0;
            for (int i = 0; i < a.length(); i++) diff |= a.charAt(i) ^ b.charAt(i);
            return diff == 0;
        }
    }
}
