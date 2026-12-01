package com.fraudengine.persistence.rule;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persists rule change snapshots and counts the entries associated with a rule. */
public interface RuleAuditRepository extends JpaRepository<RuleAuditEntity, UUID> {
  long countByRuleId(UUID ruleId);
}
