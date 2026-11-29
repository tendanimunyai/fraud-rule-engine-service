package com.example.fraud.persistence.rule;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RuleDefinitionRepository extends JpaRepository<RuleDefinitionEntity, UUID> {
  List<RuleDefinitionEntity> findByActiveTrueOrderByCode();

  boolean existsByCode(String code);
}
