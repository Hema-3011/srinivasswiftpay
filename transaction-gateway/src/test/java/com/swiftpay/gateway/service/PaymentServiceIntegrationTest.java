package com.swiftpay.gateway.service;

import com.swiftpay.common.dto.PaymentRequest;
import com.swiftpay.common.dto.PaymentResponse;
import com.swiftpay.common.entity.Account;
import com.swiftpay.common.entity.Transaction;
import com.swiftpay.common.entity.User;
import com.swiftpay.gateway.repository.AccountRepository;
import com.swiftpay.gateway.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RedisContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
@EmbeddedKafka(partitions = 1, brokerProperties = { "listeners=PLAINTEXT://localhost:9092", "port=9092" })
class PaymentServiceIntegrationTest {
    
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");
    
    @Container
    static RedisContainer redis = new RedisContainer(DockerImageName.parse("redis:7-alpine"));
    
    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", redis::getFirstMappedPort);
    }
    
    @Autowired
    private PaymentService paymentService;
    
    @Autowired
    private AccountRepository accountRepository;
    
    @Autowired
    private TransactionRepository transactionRepository;
    
    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    private User senderUser;
    private User receiverUser;
    private Account senderAccount;
    private Account receiverAccount;
    
    @BeforeEach
    void setUp() {
        // Clear Redis
        redisTemplate.getConnectionFactory().getConnection().flushDb();
        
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
    }
    
    @Test
    void processPayment_Success() {
        // Arrange
        PaymentRequest request = PaymentRequest.builder()
                .transactionId("TXN-TEST-001")
                .senderId(senderUser.getId())
                .receiverId(receiverUser.getId())
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .description("Test payment")
                .build();
        
        // Act
        PaymentResponse response = paymentService.processPayment(request);
        
        // Assert
        assertNotNull(response);
        assertEquals("TXN-TEST-001", response.getTransactionId());
        assertEquals(senderUser.getId(), response.getSenderId());
        assertEquals(receiverUser.getId(), response.getReceiverId());
        assertEquals(new BigDecimal("100.00"), response.getAmount());
        assertEquals("USD", response.getCurrency());
        assertEquals("PENDING", response.getStatus());
        
        // Verify transaction saved to database
        Transaction transaction = transactionRepository.findByIdempotencyKey("TXN-TEST-001").orElse(null);
        assertNotNull(transaction);
        assertEquals("PENDING", transaction.getStatus().name());
        
        // Verify idempotency key set in Redis
        Boolean exists = redisTemplate.hasKey("payment:idempotency:TXN-TEST-001");
        assertTrue(exists);
    }
    
    @Test
    void processPayment_Idempotency_PreventsDuplicate() {
        // Arrange
        PaymentRequest request = PaymentRequest.builder()
                .transactionId("TXN-TEST-002")
                .senderId(senderUser.getId())
                .receiverId(receiverUser.getId())
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .build();
        
        // Act - First request
        PaymentResponse firstResponse = paymentService.processPayment(request);
        
        // Act - Second request with same transaction ID
        PaymentResponse secondResponse = paymentService.processPayment(request);
        
        // Assert
        assertEquals(firstResponse.getTransactionId(), secondResponse.getTransactionId());
        assertEquals(firstResponse.getStatus(), secondResponse.getStatus());
        
        // Verify only one transaction in database
        long count = transactionRepository.count();
        assertEquals(1, count);
    }
    
    @Test
    void processPayment_InsufficientBalance_ThrowsException() {
        // Arrange
        PaymentRequest request = PaymentRequest.builder()
                .transactionId("TXN-TEST-003")
                .senderId(senderUser.getId())
                .receiverId(receiverUser.getId())
                .amount(new BigDecimal("2000.00"))
                .currency("USD")
                .build();
        
        // Act & Assert
        assertThrows(IllegalArgumentException.class, () -> paymentService.processPayment(request));
    }
    
    @Test
    void processPayment_CurrencyMismatch_ThrowsException() {
        // Arrange
        PaymentRequest request = PaymentRequest.builder()
                .transactionId("TXN-TEST-004")
                .senderId(senderUser.getId())
                .receiverId(receiverUser.getId())
                .amount(new BigDecimal("100.00"))
                .currency("EUR")
                .build();
        
        // Act & Assert
        assertThrows(IllegalArgumentException.class, () -> paymentService.processPayment(request));
    }
}
