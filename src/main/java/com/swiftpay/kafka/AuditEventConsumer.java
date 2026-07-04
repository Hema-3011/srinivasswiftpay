package com.swiftpay.kafka;

import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class AuditEventConsumer {
    
    @KafkaListener(topics = "swiftpay.audit.events", groupId = "swiftpay-audit-group")
    public void handleAuditEvent(AuditEvent event) {
        log.info("Received audit event: Type={}, Reference={}, Amount={}, Status={}", 
                event.getEventType(), 
                event.getTransactionReference(), 
                event.getAmount(), 
                event.getStatus());
        
        // Here you would typically:
        // 1. Store the audit event in a separate audit database/table
        // 2. Send notifications to relevant parties
        // 3. Update analytics systems
        // 4. Trigger compliance checks
        
        switch (event.getEventType()) {
            case "TRANSACTION_COMPLETED":
                handleTransactionCompleted(event);
                break;
            case "TRANSACTION_FAILED":
                handleTransactionFailed(event);
                break;
            case "TRANSACTION_INITIATED":
                handleTransactionInitiated(event);
                break;
            default:
                log.warn("Unknown event type: {}", event.getEventType());
        }
    }
    
    private void handleTransactionCompleted(AuditEvent event) {
        log.info("Processing completed transaction audit: {}", event.getTransactionReference());
        // Implement audit storage logic here
    }
    
    private void handleTransactionFailed(AuditEvent event) {
        log.info("Processing failed transaction audit: {} - Reason: {}", 
                event.getTransactionReference(), event.getFailureReason());
        // Implement audit storage logic here
    }
    
    private void handleTransactionInitiated(AuditEvent event) {
        log.info("Processing initiated transaction audit: {}", event.getTransactionReference());
        // Implement audit storage logic here
    }
}
