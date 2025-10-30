package org.acme.service;

import org.acme.model.PaymentEvent;
import org.acme.model.ProcessedPayment;
import org.acme.model.TransactionLog;
import org.acme.repository.TransactionLogRepository;
import org.jboss.logging.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;

@ApplicationScoped
public class PaymentProcessingService {

    private static final Logger LOG = Logger.getLogger(PaymentProcessingService.class);
    private static final double PAYMENT_FEE_PERCENTAGE = 0.02;

    @Inject
    TransactionLogRepository transactionLogRepository;

    // Hash PII data (userId)
    public String hashUserId(String userId) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(userId.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }

    public ProcessedPayment processPayment(PaymentEvent payment) {
        Double fee = payment.getAmount() * PAYMENT_FEE_PERCENTAGE;
        Double netAmount = payment.getAmount() - fee;

        ProcessedPayment processed = new ProcessedPayment();
        processed.setEventId(payment.getEventId().toString());
        processed.setPolicyId(payment.getPolicyId());
        processed.setUserIdHash(hashUserId(payment.getUserId()));
        processed.setAmount(payment.getAmount());
        processed.setNetAmount(netAmount);
        processed.setFee(fee);
        processed.setTimestamp(payment.getTimestamp());
        processed.setPaymentMethod(payment.getPaymentMethod());
        processed.setProcessedAt(LocalDateTime.now());

        return processed;
    }

    // Idempotency check
    public boolean isEventProcessed(String eventId) {
        return transactionLogRepository.existsByEventId(eventId);
    }

    // Save to audit log
    @Transactional
    public void saveTransactionLog(ProcessedPayment processedPayment) {
        // Double-check idempotency
        if (transactionLogRepository.existsByEventId(processedPayment.getEventId())) {
            return;
        }

        TransactionLog log = new TransactionLog();
        log.eventId = processedPayment.getEventId();
        log.eventType = "PAYMENT";
        log.policyId = processedPayment.getPolicyId();
        log.userIdHash = processedPayment.getUserIdHash();
        log.amount = processedPayment.getAmount();
        log.netAmount = processedPayment.getNetAmount();
        log.riskScore = "N/A"; // Payment tidak ada risk score
        log.processedAt = processedPayment.getProcessedAt();

        transactionLogRepository.persist(log);
    }

    // Validasi basic payload
    public boolean validatePayment(PaymentEvent payment) {
        if (payment.getEventId() == null) {
            LOG.error("Payment validation failed: eventId is null");
            return false;
        }
        if (payment.getPolicyId() == null || payment.getPolicyId().trim().isEmpty()) {
            LOG.error("Payment validation failed: policyId is null or empty");
            return false;
        }
        if (payment.getUserId() == null || payment.getUserId().trim().isEmpty()) {
            LOG.error("Payment validation failed: userId is null or empty");
            return false;
        }
        if (payment.getAmount() == null || payment.getAmount() <= 0) {
            LOG.error("Payment validation failed: amount is invalid");
            return false;
        }
        return true;
    }
}