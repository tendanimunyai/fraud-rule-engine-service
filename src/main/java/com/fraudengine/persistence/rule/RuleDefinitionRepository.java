package com.fraudengine.persistence.rule;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Loads active definitions in rule-code order and checks code uniqueness during creation. */
public interface RuleDefinitionRepository extends JpaRepository<RuleDefinitionEntity, UUID> {
  List<RuleDefinitionEntity> findByActiveTrueOrderByCode();

  boolean existsByCode(String code);
}
