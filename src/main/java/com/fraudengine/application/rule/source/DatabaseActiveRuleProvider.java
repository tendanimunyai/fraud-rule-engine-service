package com.fraudengine.application.rule.source;

import com.fraudengine.persistence.rule.RuleDefinitionEntity;
import com.fraudengine.persistence.rule.RuleDefinitionRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Database adapter that retrieves active rules in deterministic code order. */
@Component
@RequiredArgsConstructor
public class DatabaseActiveRuleProvider implements ActiveRuleProvider {
  private final RuleDefinitionRepository repository;

  @Override
  public List<RuleDefinitionEntity> activeRules() {
    return repository.findByActiveTrueOrderByCode();
  }
}
