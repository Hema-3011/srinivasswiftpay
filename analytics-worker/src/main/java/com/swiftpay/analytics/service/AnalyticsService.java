package com.swiftpay.analytics.service;

import com.swiftpay.analytics.entity.AnalyticsRecord;
import com.swiftpay.analytics.repository.AnalyticsRecordRepository;
import com.swiftpay.common.event.PaymentCompletedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class AnalyticsService {
    
    private final AnalyticsRecordRepository analyticsRecordRepository;
    
    @Transactional
    public void processPaymentCompleted(PaymentCompletedEvent event) {
        log.info("Processing PaymentCompleted event for analytics: transactionId={}", event.getTransactionId());
        
        // Check if already processed
        if (analyticsRecordRepository.existsByTransactionId(event.getTransactionId())) {
            log.warn("Analytics record already exists for transaction: {}", event.getTransactionId());
            return;
        }
        
        // Create analytics record
        AnalyticsRecord record = AnalyticsRecord.builder()
                .transactionId(event.getTransactionId())
                .senderId(event.getSenderId())
                .receiverId(event.getReceiverId())
                .amount(event.getAmount())
                .currency(event.getCurrency())
                .timestamp(event.getTimestamp())
                .build();
        
        analyticsRecordRepository.save(record);
        log.info("Analytics record saved for transaction: {}", event.getTransactionId());
    }
    
    @Transactional(readOnly = true)
    public BigDecimal getTotalVolume(LocalDateTime startTime) {
        return analyticsRecordRepository.getTotalVolumeSince(startTime);
    }
    
    @Transactional(readOnly = true)
    public Long getTransactionCount(LocalDateTime startTime) {
        return analyticsRecordRepository.getTransactionCountSince(startTime);
    }
}
