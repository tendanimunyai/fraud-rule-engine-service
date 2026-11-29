package com.example.fraud.application.rule.evaluation;

import com.example.fraud.domain.assessment.FraudAssessment;
import com.example.fraud.domain.transaction.TransactionEvent;

/** Port used by transaction processing to obtain a fraud assessment. */
public interface RuleEvaluator {
  FraudAssessment assess(TransactionEvent event);
}
