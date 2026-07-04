package com.swiftpay.ledger.kafka;

import com.swiftpay.common.event.PaymentInitiatedEvent;
import com.swiftpay.ledger.service.LedgerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentInitiatedConsumer {
    
    private final LedgerService ledgerService;
    
    @KafkaListener(
        topics = "payment.initiated",
        groupId = "ledger-service-group",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void handlePaymentInitiated(
            @Payload PaymentInitiatedEvent event,
            @Header(KafkaHeaders.RECEIVED_KEY) String key,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment acknowledgment) {
        
        log.info("Received PaymentInitiated event: key={}, topic={}, partition={}, offset={}, transactionId={}", 
                key, topic, partition, offset, event.getTransactionId());
        
        try {
            ledgerService.processPaymentInitiated(event);
            
            // Manually acknowledge after successful processing
            if (acknowledgment != null) {
                acknowledgment.acknowledge();
                log.info("Acknowledged message for transaction: {}", event.getTransactionId());
            }
            
        } catch (Exception e) {
            log.error("Failed to process PaymentInitiated event: transactionId={}", event.getTransactionId(), e);
            
            // Don't acknowledge on failure to enable retry
            // The message will be redelivered based on Kafka configuration
            throw new RuntimeException("Failed to process payment initiated event", e);
        }
    }
}
