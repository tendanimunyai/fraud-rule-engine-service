package com.fraudengine.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraudengine.api.transaction.ReviewRequest;
import com.fraudengine.api.transaction.TransactionRequest;
import com.fraudengine.api.transaction.TransactionResponse;
import com.fraudengine.application.exception.DuplicateTransactionException;
import com.fraudengine.application.exception.ReviewConflictException;
import com.fraudengine.application.exception.TransactionNotFoundException;
import com.fraudengine.application.rule.evaluation.RuleEvaluator;
import com.fraudengine.domain.assessment.FraudAssessment;
import com.fraudengine.domain.assessment.PaymentDecision;
import com.fraudengine.domain.assessment.ReviewStatus;
import com.fraudengine.domain.transaction.TransactionEvent;
import com.fraudengine.persistence.transaction.TransactionEntity;
import com.fraudengine.persistence.transaction.TransactionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Application use case for persisting and assessing transaction events. */
@Service
@RequiredArgsConstructor
public class TransactionService {
  private final TransactionRepository repository;
  private final RuleEvaluator ruleEvaluator;
  private final Clock clock;
  private final ObjectMapper objectMapper;

  /**
   * Creates the assessment, rule results, audit entries and replay snapshot in a single
   * transaction.
   */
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
            request.occurredAt().truncatedTo(java.time.temporal.ChronoUnit.MICROS),
            request.attributes(),
            repository.countByCustomerIdAndOccurredAtBefore(
                request.customerId(),
                request.occurredAt().truncatedTo(java.time.temporal.ChronoUnit.MICROS)));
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
    entity.getAssessment().addAudit("RECEIVED", "Transaction event accepted for evaluation", now);
    entity
        .getAssessment()
        .addAudit(
            "HISTORY_CHECKED",
            "Prior customer transaction count=" + event.previousTransactionCount(),
            now);
    assessment
        .evaluations()
        .forEach(
            result ->
                entity
                    .getAssessment()
                    .addEvaluation(
                        result.ruleCode(),
                        result.triggered(),
                        result.reason(),
                        now,
                        result.ruleSnapshot()));
    entity
        .getAssessment()
        .addAudit(
            "EVALUATED", "Fraud evaluation completed; fraudFlag=" + assessment.flagged(), now);
    try {
      // The unique constraint on transaction_event.external_transaction_id serializes competing
      // inserts from every pod. saveAndFlush executes the insert here, so a uniqueness violation
      // can be mapped to the API's idempotency response instead of escaping at transaction commit.
      TransactionEntity saved = repository.saveAndFlush(entity);
      TransactionResponse response = TransactionResponse.from(saved);
      try {
        saved.getAssessment().recordOriginalAssessment(objectMapper.writeValueAsString(response));
      } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
        throw new IllegalStateException("Could not store original assessment", ex);
      }
      repository.saveAndFlush(saved);
      return response;
    } catch (DataIntegrityViolationException ex) {
      // Another pod won the race after this request performed its fast-path lookup.
      if (ConstraintViolations.isUniqueConstraint(
              ex, "transaction_event_external_transaction_id_key")
          || ConstraintViolations.isH2TransactionExternalIdConflict(ex)) {
        throw new DuplicateTransactionException(request.externalTransactionId());
      }
      throw ex;
    }
  }

  /**
   * Returns the original response for equivalent inputs, including after a review changes the
   * current decision.
   */
  @Transactional(readOnly = true)
  public TransactionResponse replay(TransactionRequest request) {
    TransactionEntity entity =
        repository
            .findByExternalTransactionId(request.externalTransactionId())
            .orElseThrow(() -> new DuplicateTransactionException(request.externalTransactionId()));
    if (!entity.getCustomerId().equals(request.customerId())
        || entity.getCategory() != request.category()
        || entity.getAmount().compareTo(request.amount()) != 0
        || !entity.getCurrency().equals(request.currency())
        || !java.util.Objects.equals(entity.getMerchantName(), request.merchantName())
        || !entity.getCountryCode().equals(request.countryCode())
        || !entity
            .getOccurredAt()
            .equals(request.occurredAt().truncatedTo(java.time.temporal.ChronoUnit.MICROS))
        || !entity
            .getAttributes()
            .equals(request.attributes() == null ? java.util.Map.of() : request.attributes())) {
      throw new DuplicateTransactionException(request.externalTransactionId());
    }
    if (entity.getAssessment().getOriginalAssessment() == null) {
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT,
          "Original assessment is unavailable for this transaction");
    }
    try {
      return objectMapper.readValue(
          entity.getAssessment().getOriginalAssessment(), TransactionResponse.class);
    } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
      throw new IllegalStateException("Could not read original assessment", ex);
    }
  }

  /** Reads the current assessment, including any completed review. */
  @Transactional(readOnly = true)
  public TransactionResponse get(UUID id) {
    return repository
        .findDetailedById(id)
        .map(TransactionResponse::from)
        .orElseThrow(() -> new TransactionNotFoundException(id));
  }

  /** Returns a page of pending assessments, oldest first, using the ID to break timestamp ties. */
  @Transactional(readOnly = true)
  public List<TransactionResponse> pendingReviews(int page) {
    return repository
        .findByAssessmentReviewStatusOrderByAssessmentAssessedAtAscIdAsc(
            ReviewStatus.PENDING, PageRequest.of(page, 50))
        .stream()
        .map(TransactionResponse::from)
        .toList();
  }

  /** Resolves a pending review under a row lock and records the decision in its audit trail. */
  @Transactional
  public TransactionResponse review(UUID id, ReviewRequest request) {
    // Lock the row so simultaneous reviewers cannot overwrite each other's decision.
    TransactionEntity entity =
        repository.findForReviewById(id).orElseThrow(() -> new TransactionNotFoundException(id));
    if (entity.getAssessment().getReviewStatus() != ReviewStatus.PENDING) {
      throw new ReviewConflictException("Transaction is not awaiting review");
    }
    PaymentDecision decision =
        request.outcome() == ReviewRequest.Outcome.APPROVE
            ? PaymentDecision.ALLOW
            : PaymentDecision.DECLINE;
    entity
        .getAssessment()
        .completeReview(decision, request.reviewer(), request.reason(), clock.instant());
    return TransactionResponse.from(repository.saveAndFlush(entity));
  }
}
