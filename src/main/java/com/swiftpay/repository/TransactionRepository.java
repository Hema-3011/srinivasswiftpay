package com.swiftpay.repository;

import com.swiftpay.model.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    
    Optional<Transaction> findByReference(String reference);
    
    Optional<Transaction> findByIdempotencyKey(String idempotencyKey);
    
    boolean existsByReference(String reference);
    
    boolean existsByIdempotencyKey(String idempotencyKey);
    
    @Query("SELECT t FROM Transaction t WHERE t.sourceAccount.accountNumber = :accountNumber OR t.destinationAccount.accountNumber = :accountNumber")
    Page<Transaction> findByAccountNumber(@Param("accountNumber") String accountNumber, Pageable pageable);
    
    @Query("SELECT t FROM Transaction t WHERE t.sourceAccount.user.id = :userId OR t.destinationAccount.user.id = :userId")
    Page<Transaction> findByUserId(@Param("userId") Long userId, Pageable pageable);
    
    @Query("SELECT t FROM Transaction t WHERE t.status = :status")
    List<Transaction> findByStatus(@Param("status") Transaction.TransactionStatus status);
    
    @Query("SELECT t FROM Transaction t WHERE t.createdAt BETWEEN :startDate AND :endDate")
    List<Transaction> findByDateRange(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT COUNT(t) FROM Transaction t WHERE t.sourceAccount.accountNumber = :accountNumber AND t.createdAt >= :startDate")
    Long countTransactionsByAccountSince(@Param("accountNumber") String accountNumber, @Param("startDate") LocalDateTime startDate);
}
