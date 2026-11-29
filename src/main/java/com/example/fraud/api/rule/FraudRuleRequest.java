package com.example.fraud.api.rule;

import com.example.fraud.domain.rule.ComparisonOperator;
import com.example.fraud.domain.rule.RuleField;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record FraudRuleRequest(
    @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{2,79}") String code,
    @NotBlank @Size(max = 200) String name,
    @NotBlank @Size(max = 500) String reasonTemplate,
    boolean active,
    // Conditions are combined with AND; ATTRIBUTE fields must provide attributeKey.
    @NotEmpty List<@Valid RuleConditionRequest> conditions) {
  public record RuleConditionRequest(
      @Min(0) int position,
      @NotNull RuleField field,
      @Size(max = 100) String attributeKey,
      @NotNull ComparisonOperator operator,
      @NotBlank @Size(max = 500) String comparisonValue) {}
}
