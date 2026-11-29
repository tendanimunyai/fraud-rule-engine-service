package com.example.fraud.application.rule.condition;

import com.example.fraud.domain.transaction.TransactionEvent;
import com.example.fraud.persistence.rule.RuleConditionEntity;

/** Determines whether one stored condition matches an event. */
public interface RuleConditionMatcher {
  boolean matches(RuleConditionEntity condition, TransactionEvent event);
}
