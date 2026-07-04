package com.swiftpay.ledger.controller;

import com.swiftpay.ledger.dto.TransactionHistoryResponse;
import com.swiftpay.ledger.service.TransactionHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/v1/transactions")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Transaction History", description = "APIs for fetching transaction history")
public class TransactionHistoryController {
    
    private final TransactionHistoryService transactionHistoryService;
    
    @GetMapping("/history/{userId}")
    @Operation(summary = "Get transaction history for a user", description = "Retrieve paginated transaction history for a specific user")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Transaction history retrieved successfully"),
        @ApiResponse(responseCode = "400", description = "Invalid request parameters"),
        @ApiResponse(responseCode = "404", description = "User not found")
    })
    public ResponseEntity<List<TransactionHistoryResponse>> getUserTransactionHistory(
            @Parameter(description = "User ID") @PathVariable Long userId,
            @Parameter(description = "Page number (0-indexed)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "20") int size) {
        log.info("Fetching transaction history for userId: {}, page: {}, size: {}", userId, page, size);
        
        List<TransactionHistoryResponse> history = transactionHistoryService.getUserTransactionHistory(userId, page, size);
        return ResponseEntity.ok(history);
    }
}
