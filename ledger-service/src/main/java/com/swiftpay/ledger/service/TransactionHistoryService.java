package com.swiftpay.ledger.service;

import com.swiftpay.common.entity.Transaction;
import com.swiftpay.ledger.dto.TransactionHistoryResponse;
import com.swiftpay.ledger.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionHistoryService {
    
    private final TransactionRepository transactionRepository;
    
    public List<TransactionHistoryResponse> getUserTransactionHistory(Long userId, int page, int size) {
        log.info("Fetching transaction history for userId: {}, page: {}, size: {}", userId, page, size);
        
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Transaction> transactions = transactionRepository.findByUserId(userId, pageable);
        
        return transactions.stream()
                .map(this::mapToResponse)
                .toList();
    }
    
    private TransactionHistoryResponse mapToResponse(Transaction transaction) {
        return TransactionHistoryResponse.builder()
                .id(transaction.getId())
                .reference(transaction.getReference())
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
}
