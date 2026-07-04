package com.swiftpay.gateway.controller;

import com.swiftpay.common.dto.PaymentRequest;
import com.swiftpay.common.dto.PaymentResponse;
import com.swiftpay.gateway.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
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
@RequestMapping("/v1/payments")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Payment Gateway", description = "REST API for accepting payment requests")
public class PaymentController {
    
    private final PaymentService paymentService;
    
    @PostMapping
    @Operation(summary = "Accept a payment request", description = "Process a P2P payment request with idempotency support")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Payment request accepted and queued for processing"),
        @ApiResponse(responseCode = "400", description = "Invalid request parameters"),
        @ApiResponse(responseCode = "409", description = "Duplicate transaction (idempotency violation)"),
        @ApiResponse(responseCode = "500", description = "Internal server error")
    })
    public ResponseEntity<PaymentResponse> createPayment(
            @Valid @RequestBody PaymentRequest request) {
        log.info("Received payment request: transactionId={}, senderId={}, receiverId={}, amount={}", 
                request.getTransactionId(), request.getSenderId(), request.getReceiverId(), request.getAmount());
        
        PaymentResponse response = paymentService.processPayment(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
    
    @GetMapping("/{transactionId}")
    @Operation(summary = "Get payment status", description = "Retrieve the status of a payment by transaction ID")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Payment status retrieved"),
        @ApiResponse(responseCode = "404", description = "Payment not found")
    })
    public ResponseEntity<PaymentResponse> getPaymentStatus(
            @PathVariable String transactionId) {
        log.info("Fetching payment status for transactionId: {}", transactionId);
        PaymentResponse response = paymentService.getPaymentStatus(transactionId);
        return ResponseEntity.ok(response);
    }
}
