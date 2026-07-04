package com.swiftpay.gateway.service;

import com.swiftpay.common.dto.PaymentRequest;
import com.swiftpay.common.dto.PaymentResponse;
import com.swiftpay.common.entity.Account;
import com.swiftpay.common.entity.Transaction;
import com.swiftpay.common.event.PaymentInitiatedEvent;
import com.swiftpay.gateway.repository.AccountRepository;
import com.swiftpay.gateway.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {
    
    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final RedisTemplate<String, String> redisTemplate;
    private final KafkaTemplate<String, PaymentInitiatedEvent> kafkaTemplate;
    
    @Value("${app.idempotency.ttl-hours:24}")
    private int idempotencyTtlHours;
    
    private static final String IDEMPOTENCY_KEY_PREFIX = "payment:idempotency:";
    private static final String PAYMENT_INITIATED_TOPIC = "payment.initiated";
    
    @Transactional
    public PaymentResponse processPayment(PaymentRequest request) {
        log.info("Processing payment request: transactionId={}, senderId={}, receiverId={}, amount={}", 
                request.getTransactionId(), request.getSenderId(), request.getReceiverId(), request.getAmount());
        
        // Check idempotency using Redis (24-hour window)
        String redisKey = IDEMPOTENCY_KEY_PREFIX + request.getTransactionId();
        Boolean exists = redisTemplate.hasKey(redisKey);
        
        if (Boolean.TRUE.equals(exists)) {
            log.warn("Duplicate transaction detected: {}", request.getTransactionId());
            // Return existing transaction if found in database
            return transactionRepository.findByIdempotencyKey(request.getTransactionId())
                    .map(this::mapToResponse)
                    .orElseThrow(() -> new IllegalStateException("Duplicate transaction found in Redis but not in database"));
        }
        
        // Check if transaction already exists in database
        transactionRepository.findByIdempotencyKey(request.getTransactionId())
                .ifPresent(existing -> {
                    log.warn("Transaction already exists in database: {}", request.getTransactionId());
                    throw new IllegalStateException("Transaction already processed: " + request.getTransactionId());
                });
        
        // Validate sender has account
        Account senderAccount = accountRepository.findByUserIdAndActiveTrue(request.getSenderId())
                .orElseThrow(() -> new IllegalArgumentException("Sender account not found or inactive"));
        
        // Validate receiver has account
        Account receiverAccount = accountRepository.findByUserIdAndActiveTrue(request.getReceiverId())
                .orElseThrow(() -> new IllegalArgumentException("Receiver account not found or inactive"));
        
        // Check currency match
        if (!senderAccount.getCurrency().equals(request.getCurrency()) || 
            !receiverAccount.getCurrency().equals(request.getCurrency())) {
            throw new IllegalArgumentException("Currency mismatch");
        }
        
        // Check sufficient balance
        if (senderAccount.getBalance().compareTo(request.getAmount()) < 0) {
            log.warn("Insufficient balance for sender {}. Available: {}, Required: {}", 
                    request.getSenderId(), senderAccount.getBalance(), request.getAmount());
            throw new IllegalArgumentException("Insufficient balance");
        }
        
        // Create transaction record with PENDING status
        Transaction transaction = Transaction.builder()
                .sourceAccount(senderAccount)
                .destinationAccount(receiverAccount)
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .reference(generateReference())
                .status(Transaction.TransactionStatus.PENDING)
                .description(request.getDescription())
                .idempotencyKey(request.getTransactionId())
                .createdAt(LocalDateTime.now())
                .completedAt(LocalDateTime.now())
                .build();
        
        transaction = transactionRepository.save(transaction);
        
        // Set idempotency key in Redis with 24-hour TTL
        redisTemplate.opsForValue().set(redisKey, transaction.getId().toString(), 
                Duration.ofHours(idempotencyTtlHours));
        
        // Emit PaymentInitiated event to Kafka
        PaymentInitiatedEvent event = PaymentInitiatedEvent.builder()
                .transactionId(request.getTransactionId())
                .senderId(request.getSenderId())
                .receiverId(request.getReceiverId())
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .description(request.getDescription())
                .timestamp(LocalDateTime.now())
                .build();
        
        try {
            kafkaTemplate.send(PAYMENT_INITIATED_TOPIC, request.getTransactionId(), event);
            log.info("PaymentInitiated event sent to Kafka for transaction: {}", request.getTransactionId());
        } catch (Exception e) {
            log.error("Failed to send PaymentInitiated event for transaction: {}", request.getTransactionId(), e);
            // Continue as transaction is saved, event failure can be handled by retry mechanism
        }
        
        log.info("Payment request processed successfully: {}", request.getTransactionId());
        return mapToResponse(transaction);
    }
    
    private PaymentResponse mapToResponse(Transaction transaction) {
        return PaymentResponse.builder()
                .transactionId(transaction.getIdempotencyKey())
                .senderId(transaction.getSourceAccount().getUser().getId())
                .receiverId(transaction.getDestinationAccount().getUser().getId())
                .amount(transaction.getAmount())
                .currency(transaction.getCurrency())
                .status(transaction.getStatus().name())
                .description(transaction.getDescription())
                .createdAt(transaction.getCreatedAt())
                .completedAt(transaction.getCompletedAt())
                .failureReason(transaction.getFailureReason())
                .build();
    }
    
    public PaymentResponse getPaymentStatus(String transactionId) {
        log.info("Fetching payment status for transactionId: {}", transactionId);
        return transactionRepository.findByIdempotencyKey(transactionId)
                .map(this::mapToResponse)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + transactionId));
    }
    
    private String generateReference() {
        return "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
