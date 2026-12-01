package com.fraudengine.application.rule.condition;

import com.fraudengine.domain.transaction.TransactionEvent;
import com.fraudengine.persistence.rule.RuleConditionEntity;

/** Determines whether one stored condition matches an event. */
public interface RuleConditionMatcher {
  boolean matches(RuleConditionEntity condition, TransactionEvent event);
}
