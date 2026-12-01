package com.fraudengine.application.rule.source;

import com.fraudengine.persistence.rule.RuleDefinitionEntity;
import java.util.List;

/** Supplies active rule definitions to the evaluation use case. */
public interface ActiveRuleProvider {
  List<RuleDefinitionEntity> activeRules();
}
