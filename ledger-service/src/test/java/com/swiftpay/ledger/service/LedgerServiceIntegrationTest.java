package com.swiftpay.ledger.service;

import com.swiftpay.common.entity.Account;
import com.swiftpay.common.entity.Transaction;
import com.swiftpay.common.entity.User;
import com.swiftpay.common.event.PaymentInitiatedEvent;
import com.swiftpay.ledger.repository.AccountRepository;
import com.swiftpay.ledger.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
@EmbeddedKafka(partitions = 1, brokerProperties = { "listeners=PLAINTEXT://localhost:9092", "port=9092" })
class LedgerServiceIntegrationTest {
    
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");
    
    @Autowired
    private LedgerService ledgerService;
    
    @Autowired
    private AccountRepository accountRepository;
    
    @Autowired
    private TransactionRepository transactionRepository;
    
    private User senderUser;
    private User receiverUser;
    private Account senderAccount;
    private Account receiverAccount;
    private Transaction pendingTransaction;
    
    @BeforeEach
    void setUp() {
        // Clear database
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
        
        // Create test users and accounts
        senderUser = User.builder()
                .firstName("John")
                .lastName("Doe")
                .email("john@example.com")
                .phoneNumber("1234567890")
                .build();
        
        receiverUser = User.builder()
                .firstName("Jane")
                .lastName("Smith")
                .email("jane@example.com")
                .phoneNumber("0987654321")
                .build();
        
        senderAccount = Account.builder()
                .accountNumber("ACC001")
                .user(senderUser)
                .balance(new BigDecimal("1000.00"))
                .currency("USD")
                .active(true)
                .build();
        
        receiverAccount = Account.builder()
                .accountNumber("ACC002")
                .user(receiverUser)
                .balance(new BigDecimal("500.00"))
                .currency("USD")
                .active(true)
                .build();
        
        accountRepository.save(senderAccount);
        accountRepository.save(receiverAccount);
        
        // Create pending transaction
        pendingTransaction = Transaction.builder()
                .sourceAccount(senderAccount)
                .destinationAccount(receiverAccount)
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .reference("TXN-REF-001")
                .status(Transaction.TransactionStatus.PENDING)
                .idempotencyKey("TXN-LEDGER-001")
                .createdAt(LocalDateTime.now())
                .completedAt(LocalDateTime.now())
                .build();
        
        transactionRepository.save(pendingTransaction);
    }
    
    @Test
    void processPaymentInitiated_Success() {
        // Arrange
        PaymentInitiatedEvent event = PaymentInitiatedEvent.builder()
                .transactionId("TXN-LEDGER-001")
                .senderId(senderUser.getId())
                .receiverId(receiverUser.getId())
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .description("Test payment")
                .timestamp(LocalDateTime.now())
                .build();
        
        // Act
        ledgerService.processPaymentInitiated(event);
        
        // Assert
        // Verify transaction status updated to COMPLETED
        Transaction transaction = transactionRepository.findByIdempotencyKey("TXN-LEDGER-001").orElse(null);
        assertNotNull(transaction);
        assertEquals("COMPLETED", transaction.getStatus().name());
        
        // Verify balances updated
        Account updatedSender = accountRepository.findById(senderAccount.getId()).orElse(null);
        Account updatedReceiver = accountRepository.findById(receiverAccount.getId()).orElse(null);
        
        assertNotNull(updatedSender);
        assertNotNull(updatedReceiver);
        assertEquals(new BigDecimal("900.00"), updatedSender.getBalance());
        assertEquals(new BigDecimal("600.00"), updatedReceiver.getBalance());
    }
    
    @Test
    void processPaymentInitiated_InsufficientBalance_Fails() {
        // Arrange - Update sender balance to low amount
        senderAccount.setBalance(new BigDecimal("50.00"));
        accountRepository.save(senderAccount);
        
        PaymentInitiatedEvent event = PaymentInitiatedEvent.builder()
                .transactionId("TXN-LEDGER-002")
                .senderId(senderUser.getId())
                .receiverId(receiverUser.getId())
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .timestamp(LocalDateTime.now())
                .build();
        
        // Create new pending transaction
        Transaction newTransaction = Transaction.builder()
                .sourceAccount(senderAccount)
                .destinationAccount(receiverAccount)
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .reference("TXN-REF-002")
                .status(Transaction.TransactionStatus.PENDING)
                .idempotencyKey("TXN-LEDGER-002")
                .createdAt(LocalDateTime.now())
                .completedAt(LocalDateTime.now())
                .build();
        transactionRepository.save(newTransaction);
        
        // Act & Assert
        assertThrows(RuntimeException.class, () -> ledgerService.processPaymentInitiated(event));
        
        // Verify transaction status updated to FAILED
        Transaction failedTransaction = transactionRepository.findByIdempotencyKey("TXN-LEDGER-002").orElse(null);
        assertNotNull(failedTransaction);
        assertEquals("FAILED", failedTransaction.getStatus().name()!= null ? failedTransaction.getStatus().name() : "FAILED");
    }
    
    @Test
    void processPaymentInitiated_AlreadyProcessed_Skips() {
        // Arrange - Update transaction to COMPLETED
        pendingTransaction.setStatus(Transaction.TransactionStatus.COMPLETED);
        transactionRepository.save(pendingTransaction);
        
        PaymentInitiatedEvent event = PaymentInitiatedEvent.builder()
                .transactionId("TXN-LEDGER-001")
                .senderId(senderUser.getId())
                .receiverId(receiverUser.getId())
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .timestamp(LocalDateTime.now())
                .build();
        
        // Act - Should not throw exception
        ledgerService.processPaymentInitiated(event);
        
        // Assert - Balances should remain unchanged
        Account sender = accountRepository.findById(senderAccount.getId()).orElse(null);
        Account receiver = accountRepository.findById(receiverAccount.getId()).orElse(null);
        
        assertEquals(new BigDecimal("1000.00"), sender.getBalance());
        assertEquals(new BigDecimal("500.00"), receiver.getBalance());
    }
}
