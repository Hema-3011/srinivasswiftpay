package com.swiftpay.gateway.repository;

import com.swiftpay.common.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {
    
    Optional<Account> findByUserIdAndActiveTrue(Long userId);
    
    @Query("SELECT a.balance FROM Account a WHERE a.user.id = :userId AND a.active = true")
    Optional<BigDecimal> findBalanceByUserId(Long userId);
    
    boolean existsByUserIdAndActiveTrue(Long userId);
}
