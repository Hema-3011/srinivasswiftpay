package com.swiftpay.analytics.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "analytics_records", indexes = {
    @Index(name = "idx_analytics_transaction_id", columnList = "transaction_id", unique = true),
    @Index(name = "idx_analytics_timestamp", columnList = "timestamp"),
    @Index(name = "idx_analytics_currency", columnList = "currency")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsRecord {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false, unique = true, length = 100)
    private String transactionId;
    
    @Column(nullable = false)
    private Long senderId;
    
    @Column(nullable = false)
    private Long receiverId;
    
    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;
    
    @Column(nullable = false, length = 3)
    private String currency;
    
    @Column(nullable = false)
    @CreationTimestamp
    private LocalDateTime timestamp;
}
