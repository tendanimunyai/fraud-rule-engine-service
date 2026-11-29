package com.example.fraud.persistence.transaction;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<TransactionEntity, UUID> {
  boolean existsByExternalTransactionId(String externalTransactionId);

  @EntityGraph(attributePaths = {"evaluations", "audits"})
  Optional<TransactionEntity> findDetailedById(UUID id);
}
