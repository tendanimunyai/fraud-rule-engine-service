package com.example.fraud.application.rule.source;

import com.example.fraud.persistence.rule.RuleDefinitionEntity;
import java.util.List;

/** Supplies active rule definitions to the evaluation use case. */
public interface ActiveRuleProvider {
  List<RuleDefinitionEntity> activeRules();
}
