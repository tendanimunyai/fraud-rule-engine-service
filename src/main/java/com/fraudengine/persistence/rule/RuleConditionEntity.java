package com.fraudengine.persistence.rule;

import com.fraudengine.domain.rule.ComparisonOperator;
import com.fraudengine.domain.rule.RuleField;
import jakarta.persistence.*;
import java.util.UUID;
import lombok.Getter;

/** Stores one field comparison within a rule, including its order and optional attribute key. */
@Entity
@Table(name = "fraud_rule_condition")
@Getter
public class RuleConditionEntity {
  @Id private UUID id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "rule_id", nullable = false)
  private RuleDefinitionEntity rule;

  @Column(nullable = false)
  private int position;

  @Enumerated(EnumType.STRING)
  @Column(name = "field_name", nullable = false, length = 40)
  private RuleField field;

  @Column(name = "attribute_key", length = 100)
  private String attributeKey;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private ComparisonOperator operator;

  @Column(name = "comparison_value", nullable = false, length = 500)
  private String comparisonValue;

  protected RuleConditionEntity() {}

  public RuleConditionEntity(
      UUID id, int position, RuleField field, ComparisonOperator operator, String comparisonValue) {
    this(id, position, field, null, operator, comparisonValue);
  }

  public RuleConditionEntity(
      UUID id,
      int position,
      RuleField field,
      String attributeKey,
      ComparisonOperator operator,
      String comparisonValue) {
    this.id = id;
    this.position = position;
    this.field = field;
    this.attributeKey = attributeKey;
    this.operator = operator;
    this.comparisonValue = comparisonValue;
  }

  void setRule(RuleDefinitionEntity rule) {
    this.rule = rule;
  }
}
