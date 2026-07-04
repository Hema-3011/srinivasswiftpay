package com.swiftpay.common.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "transactions", indexes = {
    @Index(name = "idx_transactions_reference", columnList = "reference", unique = true),
    @Index(name = "idx_transactions_source_account", columnList = "source_account_id"),
    @Index(name = "idx_transactions_destination_account", columnList = "destination_account_id"),
    @Index(name = "idx_transactions_status", columnList = "status"),
    @Index(name = "idx_transactions_created_at", columnList = "created_at")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Transaction {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @NotNull(message = "Source account is required")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_account_id", nullable = false)
    private Account sourceAccount;
    
    @NotNull(message = "Destination account is required")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destination_account_id", nullable = false)
    private Account destinationAccount;
    
    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;
    
    @NotNull(message = "Currency is required")
    @Column(nullable = false, length = 3)
    private String currency;
    
    @Column(nullable = false, unique = true, length = 50)
    private String reference;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private TransactionStatus status = TransactionStatus.PENDING;
    
    @Column(length = 500)
    private String description;
    
    @Column(nullable = false)
    @CreationTimestamp
    private LocalDateTime createdAt;
    
    @Column(nullable = false)
    private LocalDateTime completedAt;
    
    @Column(length = 500)
    private String failureReason;
    
    @Column(nullable = false)
    @Builder.Default
    private String idempotencyKey;
}

enum TransactionStatus {
    PENDING,
    COMPLETED,
    FAILED,
    ROLLED_BACK
}
