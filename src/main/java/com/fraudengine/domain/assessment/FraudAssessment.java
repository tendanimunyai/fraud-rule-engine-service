package com.fraudengine.domain.assessment;

import com.fraudengine.domain.rule.RuleEvaluation;
import java.util.List;

/** The complete, immutable decision produced for one transaction event. */
public record FraudAssessment(boolean flagged, List<RuleEvaluation> evaluations) {}
