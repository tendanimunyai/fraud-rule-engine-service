package com.example.fraud.api.controller;

import com.example.fraud.api.transaction.TransactionRequest;
import com.example.fraud.api.transaction.TransactionResponse;
import com.example.fraud.application.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/transactions")
@Tag(name = "Transactions", description = "Ingest and retrieve fraud-assessed transaction events")
@RequiredArgsConstructor
public class TransactionController {
  private final TransactionService service;

  @PostMapping
  @Operation(
      summary = "Process a transaction",
      description =
          "Evaluates every configured fraud rule and persists the event, decisions, and audit records.")
  @ApiResponse(responseCode = "201", description = "Transaction stored and assessed")
  @ApiResponse(responseCode = "409", description = "External transaction ID was already processed")
  public ResponseEntity<TransactionResponse> process(
      @Valid @RequestBody TransactionRequest request) {
    TransactionResponse response = service.process(request);
    return ResponseEntity.created(URI.create("/api/v1/transactions/" + response.id()))
        .body(response);
  }

  @GetMapping("/{id}")
  @Operation(summary = "Retrieve a transaction assessment")
  public TransactionResponse get(@PathVariable UUID id) {
    return service.get(id);
  }
}
