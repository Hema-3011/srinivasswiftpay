package com.swiftpay.controller;

import com.swiftpay.dto.TransactionRequest;
import com.swiftpay.dto.TransactionResponse;
import com.swiftpay.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/transactions")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Transaction Management", description = "APIs for managing P2P money transfers")
public class TransactionController {
    
    private final TransactionService transactionService;
    
    @PostMapping
    @Operation(summary = "Execute a P2P money transfer", description = "Transfer funds from one account to another with idempotency support")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Transaction executed successfully"),
        @ApiResponse(responseCode = "400", description = "Invalid request parameters"),
        @ApiResponse(responseCode = "404", description = "Account not found"),
        @ApiResponse(responseCode = "409", description = "Duplicate transaction"),
        @ApiResponse(responseCode = "500", description = "Internal server error")
    })
    public ResponseEntity<TransactionResponse> executeTransfer(
            @Valid @RequestBody TransactionRequest request) {
        log.info("Received transfer request from {} to {} for amount {}", 
                request.getSourceAccountNumber(), 
                request.getDestinationAccountNumber(), 
                request.getAmount());
        
        TransactionResponse response = transactionService.executeTransfer(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
    
    @GetMapping("/{reference}")
    @Operation(summary = "Get transaction by reference", description = "Retrieve transaction details using the unique reference")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Transaction found"),
        @ApiResponse(responseCode = "404", description = "Transaction not found")
    })
    public ResponseEntity<TransactionResponse> getTransactionByReference(
            @Parameter(description = "Transaction reference") @PathVariable String reference) {
        log.info("Fetching transaction with reference: {}", reference);
        TransactionResponse response = transactionService.getTransactionByReference(reference);
        return ResponseEntity.ok(response);
    }
    
    @GetMapping("/balance/{accountNumber}")
    @Operation(summary = "Get account balance", description = "Retrieve current balance for an account (cached)")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Balance retrieved successfully"),
        @ApiResponse(responseCode = "404", description = "Account not found")
    })
    public ResponseEntity<BalanceResponse> getAccountBalance(
            @Parameter(description = "Account number") @PathVariable String accountNumber) {
        log.info("Fetching balance for account: {}", accountNumber);
        var balance = transactionService.getAccountBalance(accountNumber);
        return ResponseEntity.ok(new BalanceResponse(accountNumber, balance));
    }
    
    public record BalanceResponse(String accountNumber, java.math.BigDecimal balance) {}
}
