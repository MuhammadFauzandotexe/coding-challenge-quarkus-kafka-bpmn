package org.acme.processor;

import org.acme.model.PaymentEvent;
import org.acme.model.ProcessedPayment;
import org.acme.service.PaymentProcessingService;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.eclipse.microprofile.reactive.messaging.Outgoing;
import org.jboss.logging.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class PaymentProcessor {

    private static final Logger LOG = Logger.getLogger(PaymentProcessor.class);

    @Inject
    PaymentProcessingService processingService;

    private final Jsonb jsonb = JsonbBuilder.create();

    @Incoming("premi-payments")
    @Outgoing("processed-payments")
    @Transactional
    public String processPayment(String rawPayment) {
        try {
            LOG.infof("Received payment event: %s", rawPayment);

            // Parse JSON to PaymentEvent
            PaymentEvent payment = jsonb.fromJson(rawPayment, PaymentEvent.class);

            // Validasi payload
            if (!processingService.validatePayment(payment)) {
                LOG.errorf("Payment validation failed for event: %s", payment.getEventId());
                throw new RuntimeException("Payment validation failed");
            }

            // Idempotency check
            if (processingService.isEventProcessed(payment.getEventId().toString())) {
                LOG.infof("Payment event already processed, skipping: %s", payment.getEventId());
                return null; // Skip duplicate event
            }

            // Process payment (hitung fee, net amount, hash userId)
            ProcessedPayment processed = processingService.processPayment(payment);

            // Save to audit log
            processingService.saveTransactionLog(processed);

            // Convert to JSON untuk dikirim ke output topic
            String processedJson = jsonb.toJson(processed);

            LOG.infof("Payment processed successfully: %s, Amount: %s, Net: %s, Fee: %s",
                    payment.getEventId(), processed.getAmount(), processed.getNetAmount(), processed.getFee());

            return processedJson;

        } catch (Exception e) {
            LOG.errorf(e, "Failed to process payment: %s", rawPayment);
            throw new RuntimeException("Payment processing failed: " + e.getMessage(), e);
        }
    }
}