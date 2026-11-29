package com.example.fraud.domain.assessment;

import com.example.fraud.domain.rule.RuleEvaluation;
import java.util.List;

/** The complete, immutable decision produced for one transaction event. */
public record FraudAssessment(boolean flagged, List<RuleEvaluation> evaluations) {}
