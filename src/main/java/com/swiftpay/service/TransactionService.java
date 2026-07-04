package com.swiftpay.service;

import com.swiftpay.dto.TransactionRequest;
import com.swiftpay.dto.TransactionResponse;
import com.swiftpay.exception.AccountNotFoundException;
import com.swiftpay.exception.DuplicateTransactionException;
import com.swiftpay.exception.InsufficientBalanceException;
import com.swiftpay.model.Account;
import com.swiftpay.model.Transaction;
import com.swiftpay.repository.AccountRepository;
import com.swiftpay.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionService {
    
    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final AuditEventProducer auditEventProducer;
    
    @Value("${app.transaction.max-amount}")
    private BigDecimal maxAmount;
    
    @Value("${app.transaction.min-amount}")
    private BigDecimal minAmount;
    
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public TransactionResponse executeTransfer(TransactionRequest request) {
        log.info("Executing transfer from {} to {} for amount {}", 
                request.getSourceAccountNumber(), 
                request.getDestinationAccountNumber(), 
                request.getAmount());
        
        // Check for duplicate transaction using idempotency key
        transactionRepository.findByIdempotencyKey(request.getIdempotencyKey())
                .ifPresent(existing -> {
                    log.warn("Duplicate transaction detected with idempotency key: {}", request.getIdempotencyKey());
                    throw new DuplicateTransactionException("Transaction already processed with idempotency key: " + request.getIdempotencyKey());
                });
        
        // Validate amount
        if (request.getAmount().compareTo(minAmount) < 0) {
            throw new IllegalArgumentException("Amount must be at least " + minAmount);
        }
        if (request.getAmount().compareTo(maxAmount) > 0) {
            throw new IllegalArgumentException("Amount must not exceed " + maxAmount);
        }
        
        // Get accounts with pessimistic lock to prevent concurrent modifications
        Account sourceAccount = accountRepository.findByAccountNumberWithLock(request.getSourceAccountNumber())
                .orElseThrow(() -> new AccountNotFoundException("Source account not found: " + request.getSourceAccountNumber()));
        
        Account destinationAccount = accountRepository.findByAccountNumberWithLock(request.getDestinationAccountNumber())
                .orElseThrow(() -> new AccountNotFoundException("Destination account not found: " + request.getDestinationAccountNumber()));
        
        // Validate accounts are active
        if (!sourceAccount.getActive()) {
            throw new AccountNotFoundException("Source account is inactive: " + request.getSourceAccountNumber());
        }
        if (!destinationAccount.getActive()) {
            throw new AccountNotFoundException("Destination account is inactive: " + request.getDestinationAccountNumber());
        }
        
        // Check currency match
        if (!sourceAccount.getCurrency().equals(request.getCurrency()) || 
            !destinationAccount.getCurrency().equals(request.getCurrency())) {
            throw new IllegalArgumentException("Currency mismatch. Source: " + sourceAccount.getCurrency() + 
                    ", Destination: " + destinationAccount.getCurrency() + 
                    ", Requested: " + request.getCurrency());
        }
        
        // Check sufficient balance
        if (sourceAccount.getBalance().compareTo(request.getAmount()) < 0) {
            log.warn("Insufficient balance for account {}. Available: {}, Required: {}", 
                    sourceAccount.getAccountNumber(), 
                    sourceAccount.getBalance(), 
                    request.getAmount());
            throw new InsufficientBalanceException("Insufficient balance in source account. Available: " + 
                    sourceAccount.getBalance() + ", Required: " + request.getAmount());
        }
        
        // Create transaction record
        Transaction transaction = Transaction.builder()
                .sourceAccount(sourceAccount)
                .destinationAccount(destinationAccount)
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .reference(generateReference())
                .status(Transaction.TransactionStatus.PENDING)
                .description(request.getDescription())
                .idempotencyKey(request.getIdempotencyKey())
                .createdAt(LocalDateTime.now())
                .build();
        
        transaction = transactionRepository.save(transaction);
        
        try {
            // Perform the transfer
            sourceAccount.setBalance(sourceAccount.getBalance().subtract(request.getAmount()));
            destinationAccount.setBalance(destinationAccount.getBalance().add(request.getAmount()));
            
            accountRepository.save(sourceAccount);
            accountRepository.save(destinationAccount);
            
            // Update transaction status
            transaction.setStatus(Transaction.TransactionStatus.COMPLETED);
            transaction.setCompletedAt(LocalDateTime.now());
            transactionRepository.save(transaction);
            
            // Evict cache for affected accounts
            evictBalanceCache(sourceAccount.getAccountNumber());
            evictBalanceCache(destinationAccount.getAccountNumber());
            
            // Publish audit event
            auditEventProducer.publishTransactionCompleted(transaction);
            
            log.info("Transaction completed successfully. Reference: {}", transaction.getReference());
            
            return TransactionResponse.fromEntity(transaction);
            
        } catch (Exception e) {
            log.error("Transaction failed. Rolling back. Reference: {}", transaction.getReference(), e);
            
            // Rollback the transaction
            transaction.setStatus(Transaction.TransactionStatus.FAILED);
            transaction.setFailureReason(e.getMessage());
            transaction.setCompletedAt(LocalDateTime.now());
            transactionRepository.save(transaction);
            
            // Publish failure event
            auditEventProducer.publishTransactionFailed(transaction, e.getMessage());
            
            throw new RuntimeException("Transaction failed: " + e.getMessage(), e);
        }
    }
    
    @Transactional(readOnly = true)
    @Cacheable(value = "accountBalance", key = "#accountNumber")
    public BigDecimal getAccountBalance(String accountNumber) {
        log.debug("Fetching balance for account: {}", accountNumber);
        return accountRepository.findBalanceByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException("Account not found: " + accountNumber));
    }
    
    @Transactional(readOnly = true)
    public TransactionResponse getTransactionByReference(String reference) {
        Transaction transaction = transactionRepository.findByReference(reference)
                .orElseThrow(() -> new AccountNotFoundException("Transaction not found with reference: " + reference));
        return TransactionResponse.fromEntity(transaction);
    }
    
    @CacheEvict(value = "accountBalance", key = "#accountNumber")
    public void evictBalanceCache(String accountNumber) {
        log.debug("Evicting cache for account: {}", accountNumber);
    }
    
    private String generateReference() {
        return "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
