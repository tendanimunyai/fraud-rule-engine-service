package com.example.fraud.persistence.rule;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.Getter;

@Entity
@Table(name = "fraud_rule")
@Getter
public class RuleDefinitionEntity {
  @Id private UUID id;

  @Column(nullable = false, unique = true, length = 80)
  private String code;

  @Column(nullable = false, length = 200)
  private String name;

  @Column(name = "reason_template", nullable = false, length = 500)
  private String reasonTemplate;

  @Column(nullable = false)
  private boolean active;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @OneToMany(
      mappedBy = "rule",
      cascade = CascadeType.ALL,
      orphanRemoval = true,
      fetch = FetchType.EAGER)
  @OrderBy("position ASC")
  private List<RuleConditionEntity> conditions = new ArrayList<>();

  protected RuleDefinitionEntity() {}

  public RuleDefinitionEntity(
      UUID id, String code, String name, String reasonTemplate, boolean active, Instant now) {
    this.id = id;
    this.code = code;
    this.name = name;
    this.reasonTemplate = reasonTemplate;
    this.active = active;
    this.createdAt = now;
    this.updatedAt = now;
  }

  public void replace(
      String name,
      String reasonTemplate,
      boolean active,
      List<RuleConditionEntity> replacement,
      Instant now) {
    this.name = name;
    this.reasonTemplate = reasonTemplate;
    this.active = active;
    this.updatedAt = now;
    // Replacing the managed collection also removes obsolete conditions via orphanRemoval.
    conditions.clear();
    replacement.forEach(this::addCondition);
  }

  public void addCondition(RuleConditionEntity condition) {
    condition.setRule(this);
    conditions.add(condition);
  }

  public List<RuleConditionEntity> getConditions() {
    return List.copyOf(conditions);
  }
}
