package com.swiftpay.ledger.service;

import com.swiftpay.common.entity.Account;
import com.swiftpay.common.entity.Transaction;
import com.swiftpay.common.event.PaymentCompletedEvent;
import com.swiftpay.common.event.PaymentFailedEvent;
import com.swiftpay.common.event.PaymentInitiatedEvent;
import com.swiftpay.ledger.repository.AccountRepository;
import com.swiftpay.ledger.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class LedgerService {
    
    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final KafkaTemplate<String, PaymentCompletedEvent> paymentCompletedKafkaTemplate;
    private final KafkaTemplate<String, PaymentFailedEvent> paymentFailedKafkaTemplate;
    
    private static final String PAYMENT_COMPLETED_TOPIC = "payment.completed";
    private static final String PAYMENT_FAILED_TOPIC = "payment.failed";
    
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.SERIALIZABLE)
    public void processPaymentInitiated(PaymentInitiatedEvent event) {
        log.info("Processing PaymentInitiated event: transactionId={}, senderId={}, receiverId={}, amount={}", 
                event.getTransactionId(), event.getSenderId(), event.getReceiverId(), event.getAmount());
        
        try {
            // Lock transaction record to prevent concurrent processing
            Transaction transaction = transactionRepository.findByIdempotencyKeyWithLock(event.getTransactionId())
                    .orElseThrow(() -> new IllegalStateException("Transaction not found: " + event.getTransactionId()));
            
            // Check if already processed
            if (transaction.getStatus() != Transaction.TransactionStatus.PENDING) {
                log.warn("Transaction already processed: {} with status: {}", 
                        event.getTransactionId(), transaction.getStatus());
                return;
            }
            
            // Lock accounts for atomic operation
            Account senderAccount = accountRepository.findByUserIdWithLock(event.getSenderId())
                    .orElseThrow(() -> new IllegalStateException("Sender account not found: " + event.getSenderId()));
            
            Account receiverAccount = accountRepository.findByUserIdWithLock(event.getReceiverId())
                    .orElseThrow(() -> new IllegalStateException("Receiver account not found: " + event.getReceiverId()));
            
            // Validate accounts are active
            if (!senderAccount.getActive()) {
                throw new IllegalStateException("Sender account is inactive");
            }
            if (!receiverAccount.getActive()) {
                throw new IllegalStateException("Receiver account is inactive");
            }
            
            // Validate currency match
            if (!senderAccount.getCurrency().equals(event.getCurrency()) || 
                !receiverAccount.getCurrency().equals(event.getCurrency())) {
                throw new IllegalStateException("Currency mismatch");
            }
            
            // Check sufficient balance
            if (senderAccount.getBalance().compareTo(event.getAmount()) < 0) {
                throw new IllegalStateException("Insufficient balance. Available: " + 
                        senderAccount.getBalance() + ", Required: " + event.getAmount());
            }
            
            // Perform atomic debit/credit operations
            senderAccount.setBalance(senderAccount.getBalance().subtract(event.getAmount()));
            receiverAccount.setBalance(receiverAccount.getBalance().add(event.getAmount()));
            
            // Save account updates
            accountRepository.save(senderAccount);
            accountRepository.save(receiverAccount);
            
            // Update transaction status to COMPLETED
            transaction.setStatus(Transaction.TransactionStatus.COMPLETED);
            transaction.setCompletedAt(LocalDateTime.now());
            transactionRepository.save(transaction);
            
            // Emit PaymentCompleted event
            PaymentCompletedEvent completedEvent = PaymentCompletedEvent.builder()
                    .transactionId(event.getTransactionId())
                    .senderId(event.getSenderId())
                    .receiverId(event.getReceiverId())
                    .amount(event.getAmount())
                    .currency(event.getCurrency())
                    .timestamp(LocalDateTime.now())
                    .build();
            
            paymentCompletedKafkaTemplate.send(PAYMENT_COMPLETED_TOPIC, event.getTransactionId(), completedEvent);
            log.info("PaymentCompleted event sent for transaction: {}", event.getTransactionId());
            
            log.info("Payment processed successfully: {}", event.getTransactionId());
            
        } catch (Exception e) {
            log.error("Failed to process payment: {}", event.getTransactionId(), e);
            
            // Update transaction status to FAILED
            try {
                Transaction transaction = transactionRepository.findByIdempotencyKey(event.getTransactionId())
                        .orElse(null);
                
                if (transaction != null && transaction.getStatus() == Transaction.TransactionStatus.PENDING) {
                    transaction.setStatus(Transaction.TransactionStatus.FAILED);
                    transaction.setFailureReason(e.getMessage());
                    transaction.setCompletedAt(LocalDateTime.now());
                    transactionRepository.save(transaction);
                    
                    // Emit PaymentFailed event
                    PaymentFailedEvent failedEvent = PaymentFailedEvent.builder()
                            .transactionId(event.getTransactionId())
                            .senderId(event.getSenderId())
                            .receiverId(event.getReceiverId())
                            .amount(event.getAmount())
                            .currency(event.getCurrency())
                            .failureReason(e.getMessage())
                            .timestamp(LocalDateTime.now())
                            .build();
                    
                    paymentFailedKafkaTemplate.send(PAYMENT_FAILED_TOPIC, event.getTransactionId(), failedEvent);
                    log.info("PaymentFailed event sent for transaction: {}", event.getTransactionId());
                }
            } catch (Exception ex) {
                log.error("Failed to update transaction status to FAILED: {}", event.getTransactionId(), ex);
            }
            
            throw new RuntimeException("Payment processing failed: " + e.getMessage(), e);
        }
    }
}
