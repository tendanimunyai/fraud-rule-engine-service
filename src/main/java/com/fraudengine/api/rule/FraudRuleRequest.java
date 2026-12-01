package com.fraudengine.api.rule;

import com.fraudengine.domain.rule.ComparisonOperator;
import com.fraudengine.domain.rule.RuleField;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/**
 * Defines the rule configuration accepted on creation or replacement, including its ordered
 * conditions.
 */
public record FraudRuleRequest(
    // Identifies a rule: 3–80 characters, starting with an uppercase letter; then uppercase
    // letters, digits or underscores.
    @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{2,79}") String code,
    @NotBlank @Size(max = 200) String name,
    boolean active,
    @NotEmpty @Size(max = 100) List<@NotNull @Valid RuleConditionRequest> conditions) {
  /** One requested comparison and its position within the rule. */
  public record RuleConditionRequest(
      @Min(0) int position,
      @NotNull RuleField field,
      @Size(max = 100) String attributeKey,
      @NotNull ComparisonOperator operator,
      @NotBlank @Size(max = 500) String comparisonValue) {}
}
