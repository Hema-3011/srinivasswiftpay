package com.swiftpay.analytics.repository;

import com.swiftpay.analytics.entity.AnalyticsRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface AnalyticsRecordRepository extends JpaRepository<AnalyticsRecord, Long> {
    
    Optional<AnalyticsRecord> findByTransactionId(String transactionId);
    
    boolean existsByTransactionId(String transactionId);
    
    @Query("SELECT COALESCE(SUM(a.amount), 0) FROM AnalyticsRecord a WHERE a.timestamp >= :startTime")
    BigDecimal getTotalVolumeSince(@Param("startTime") LocalDateTime startTime);
    
    @Query("SELECT COUNT(a) FROM AnalyticsRecord a WHERE a.timestamp >= :startTime")
    Long getTransactionCountSince(@Param("startTime") LocalDateTime startTime);
}
