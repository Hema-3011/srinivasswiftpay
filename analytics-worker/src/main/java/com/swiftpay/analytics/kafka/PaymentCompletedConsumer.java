package com.swiftpay.analytics.kafka;

import com.swiftpay.common.event.PaymentCompletedEvent;
import com.swiftpay.analytics.service.AnalyticsService;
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
public class PaymentCompletedConsumer {
    
    private final AnalyticsService analyticsService;
    
    @KafkaListener(
        topics = "payment.completed",
        groupId = "analytics-worker-group",
        containerFactory = "analyticsKafkaListenerContainerFactory"
    )
    public void handlePaymentCompleted(
            @Payload PaymentCompletedEvent event,
            @Header(KafkaHeaders.RECEIVED_KEY) String key,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment acknowledgment) {
        
        log.info("Received PaymentCompleted event for analytics: key={}, topic={}, partition={}, offset={}, transactionId={}", 
                key, topic, partition, offset, event.getTransactionId());
        
        try {
            analyticsService.processPaymentCompleted(event);
            
            if (acknowledgment != null) {
                acknowledgment.acknowledge();
                log.info("Acknowledged analytics message for transaction: {}", event.getTransactionId());
            }
            
        } catch (Exception e) {
            log.error("Failed to process PaymentCompleted event for analytics: transactionId={}", 
                    event.getTransactionId(), e);
            throw new RuntimeException("Failed to process analytics event", e);
        }
    }
}
