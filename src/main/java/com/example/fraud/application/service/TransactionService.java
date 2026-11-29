package com.example.fraud.application.service;

import com.example.fraud.api.transaction.TransactionRequest;
import com.example.fraud.api.transaction.TransactionResponse;
import com.example.fraud.application.exception.DuplicateTransactionException;
import com.example.fraud.application.exception.TransactionNotFoundException;
import com.example.fraud.application.rule.evaluation.RuleEvaluator;
import com.example.fraud.domain.assessment.FraudAssessment;
import com.example.fraud.domain.transaction.TransactionEvent;
import com.example.fraud.persistence.transaction.TransactionEntity;
import com.example.fraud.persistence.transaction.TransactionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Application use case for persisting and assessing transaction events. */
@Service
@RequiredArgsConstructor
public class TransactionService {
  private final TransactionRepository repository;
  private final RuleEvaluator ruleEvaluator;
  private final Clock clock;

  @Transactional
  public TransactionResponse process(TransactionRequest request) {
    // This is an inexpensive fast path for retries received after an earlier request has committed.
    // It is not sufficient for concurrent requests because separate pods can both observe no row.
    if (repository.existsByExternalTransactionId(request.externalTransactionId())) {
      throw new DuplicateTransactionException(request.externalTransactionId());
    }
    UUID id = UUID.randomUUID();
    Instant now = clock.instant();
    TransactionEvent event =
        new TransactionEvent(
            id,
            request.externalTransactionId(),
            request.customerId(),
            request.category(),
            request.amount(),
            request.currency(),
            request.merchantName(),
            request.countryCode(),
            request.occurredAt(),
            request.attributes());
    FraudAssessment assessment = ruleEvaluator.assess(event);
    TransactionEntity entity =
        new TransactionEntity(
            id,
            event.externalTransactionId(),
            event.customerId(),
            event.category(),
            event.amount(),
            event.currency(),
            event.merchantName(),
            event.countryCode(),
            event.occurredAt(),
            event.attributes(),
            assessment.flagged(),
            now);
    // Keep receipt, every rule outcome, and completion audit in the same database transaction.
    entity.addAudit("RECEIVED", "Transaction event accepted for evaluation", now);
    assessment
        .evaluations()
        .forEach(
            result ->
                entity.addEvaluation(result.ruleCode(), result.triggered(), result.reason(), now));
    entity.addAudit(
        "EVALUATED", "Fraud evaluation completed; fraudFlag=" + assessment.flagged(), now);
    try {
      // The unique constraint on transaction_event.external_transaction_id serializes competing
      // inserts from every pod. saveAndFlush executes the insert here, so a uniqueness violation
      // can be mapped to the API's idempotency response instead of escaping at transaction commit.
      return TransactionResponse.from(repository.saveAndFlush(entity));
    } catch (DataIntegrityViolationException ex) {
      // Another pod won the race after this request performed its fast-path lookup.
      throw new DuplicateTransactionException(request.externalTransactionId());
    }
  }

  @Transactional(readOnly = true)
  public TransactionResponse get(UUID id) {
    return repository
        .findDetailedById(id)
        .map(TransactionResponse::from)
        .orElseThrow(() -> new TransactionNotFoundException(id));
  }
}
