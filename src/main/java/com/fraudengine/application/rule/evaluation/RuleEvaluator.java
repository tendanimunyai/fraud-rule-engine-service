package com.fraudengine.application.rule.evaluation;

import com.fraudengine.domain.assessment.FraudAssessment;
import com.fraudengine.domain.transaction.TransactionEvent;

/** Port used by transaction processing to obtain a fraud assessment. */
public interface RuleEvaluator {
  FraudAssessment assess(TransactionEvent event);
}
