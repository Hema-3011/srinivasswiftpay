package com.swiftpay.kafka;

import com.swiftpay.model.Transaction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditEventProducer {
    
    private final KafkaTemplate<String, AuditEvent> kafkaTemplate;
    
    private static final String AUDIT_TOPIC = "swiftpay.audit.events";
    
    public void publishTransactionCompleted(Transaction transaction) {
        AuditEvent event = AuditEvent.builder()
                .eventType("TRANSACTION_COMPLETED")
                .transactionReference(transaction.getReference())
                .sourceAccountNumber(transaction.getSourceAccount().getAccountNumber())
                .destinationAccountNumber(transaction.getDestinationAccount().getAccountNumber())
                .amount(transaction.getAmount())
                .currency(transaction.getCurrency())
                .status(transaction.getStatus().name())
                .timestamp(LocalDateTime.now())
                .userId(transaction.getSourceAccount().getUser().getId().toString())
                .build();
        
        try {
            kafkaTemplate.send(AUDIT_TOPIC, transaction.getReference(), event);
            log.info("Published audit event for completed transaction: {}", transaction.getReference());
        } catch (Exception e) {
            log.error("Failed to publish audit event for transaction: {}", transaction.getReference(), e);
        }
    }
    
    public void publishTransactionFailed(Transaction transaction, String failureReason) {
        AuditEvent event = AuditEvent.builder()
                .eventType("TRANSACTION_FAILED")
                .transactionReference(transaction.getReference())
                .sourceAccountNumber(transaction.getSourceAccount().getAccountNumber())
                .destinationAccountNumber(transaction.getDestinationAccount().getAccountNumber())
                .amount(transaction.getAmount())
                .currency(transaction.getCurrency())
                .status(transaction.getStatus().name())
                .failureReason(failureReason)
                .timestamp(LocalDateTime.now())
                .userId(transaction.getSourceAccount().getUser().getId().toString())
                .build();
        
        try {
            kafkaTemplate.send(AUDIT_TOPIC, transaction.getReference(), event);
            log.info("Published audit event for failed transaction: {}", transaction.getReference());
        } catch (Exception e) {
            log.error("Failed to publish audit event for transaction: {}", transaction.getReference(), e);
        }
    }
    
    public void publishTransactionInitiated(Transaction transaction) {
        AuditEvent event = AuditEvent.builder()
                .eventType("TRANSACTION_INITIATED")
                .transactionReference(transaction.getReference())
                .sourceAccountNumber(transaction.getSourceAccount().getAccountNumber())
                .destinationAccountNumber(transaction.getDestinationAccount().getAccountNumber())
                .amount(transaction.getAmount())
                .currency(transaction.getCurrency())
                .status(transaction.getStatus().name())
                .timestamp(LocalDateTime.now())
                .userId(transaction.getSourceAccount().getUser().getId().toString())
                .build();
        
        try {
            kafkaTemplate.send(AUDIT_TOPIC, transaction.getReference(), event);
            log.info("Published audit event for initiated transaction: {}", transaction.getReference());
        } catch (Exception e) {
            log.error("Failed to publish audit event for transaction: {}", transaction.getReference(), e);
        }
    }
}
