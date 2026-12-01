package com.fraudengine.persistence.transaction;

import com.fraudengine.domain.assessment.ReviewStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

/** Provides transaction lookup, customer history counts and locking for review updates. */
public interface TransactionRepository extends JpaRepository<TransactionEntity, UUID> {
  boolean existsByExternalTransactionId(String externalTransactionId);

  Optional<TransactionEntity> findByExternalTransactionId(String externalTransactionId);

  long countByCustomerIdAndOccurredAtBefore(String customerId, Instant occurredAt);

  // Load the two list associations separately inside the service transaction. Fetching both
  // together makes Hibernate attempt to join two unordered bags in the same query.
  Optional<TransactionEntity> findDetailedById(UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<TransactionEntity> findForReviewById(UUID id);

  List<TransactionEntity> findByAssessmentReviewStatusOrderByAssessmentAssessedAtAscIdAsc(
      ReviewStatus status, Pageable pageable);
}
