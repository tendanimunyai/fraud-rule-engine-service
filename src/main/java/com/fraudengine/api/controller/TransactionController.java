package com.fraudengine.api.controller;

import com.fraudengine.api.transaction.ReviewRequest;
import com.fraudengine.api.transaction.TransactionRequest;
import com.fraudengine.api.transaction.TransactionResponse;
import com.fraudengine.application.exception.DuplicateTransactionException;
import com.fraudengine.application.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** Handles assessment submissions, idempotent retries, retrieval and review decisions. */
@RestController
@Validated
@RequestMapping("/api/v1/transactions")
@Tag(name = "Transactions", description = "Ingest and retrieve fraud-assessed transaction events")
@RequiredArgsConstructor
@Slf4j
public class TransactionController {
  private final TransactionService service;

  @PostMapping
  @Operation(
      summary = "Process a transaction",
      description =
          "Evaluates every configured fraud rule and persists the event, decisions, and audit records.")
  @ApiResponse(responseCode = "201", description = "Transaction stored and assessed")
  @ApiResponse(
      responseCode = "200",
      description = "Matching retry returned the original assessment")
  @ApiResponse(
      responseCode = "409",
      description = "External transaction ID belongs to different transaction details")
  public ResponseEntity<TransactionResponse> process(
      @Valid @RequestBody TransactionRequest request) {
    try {
      TransactionResponse response = service.process(request);
      log.info(
          "Assessment created: transactionId={} decision={} matchedRules={}",
          response.id(),
          response.paymentDecision(),
          response.ruleEvaluations().stream().filter(e -> e.triggered()).count());
      return ResponseEntity.created(URI.create("/api/v1/transactions/" + response.id()))
          .body(response);
    } catch (DuplicateTransactionException ex) {
      TransactionResponse response = service.replay(request);
      log.info("Original assessment returned for retry: transactionId={}", response.id());
      return ResponseEntity.ok()
          .location(URI.create("/api/v1/transactions/" + response.id()))
          .body(response);
    }
  }

  @GetMapping("/{id}")
  @Operation(summary = "Retrieve a transaction assessment")
  public TransactionResponse get(@PathVariable UUID id) {
    return service.get(id);
  }

  @GetMapping("/reviews")
  @Operation(summary = "List pending reviews, 50 per page")
  public List<TransactionResponse> pendingReviews(
      @RequestParam(defaultValue = "0") @Min(0) int page) {
    return service.pendingReviews(page);
  }

  @PostMapping("/{id}/review")
  @Operation(summary = "Approve or reject a pending fraud review")
  public TransactionResponse review(
      @PathVariable UUID id, @Valid @RequestBody ReviewRequest request) {
    TransactionResponse response = service.review(id, request);
    log.info(
        "Review completed: transactionId={} decision={}",
        response.id(),
        response.paymentDecision());
    return response;
  }
}
