package com.fraudengine.persistence.rule;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.Getter;

/**
 * Stores the current rule configuration and its ordered conditions. Versioning detects concurrent
 * edits.
 */
@Entity
@Table(name = "fraud_rule")
@Getter
public class RuleDefinitionEntity {
  @Id private UUID id;

  @Version private long version;

  @Column(nullable = false, unique = true, length = 80)
  private String code;

  @Column(nullable = false, length = 200)
  private String name;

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

  public RuleDefinitionEntity(UUID id, String code, String name, boolean active, Instant now) {
    this.id = id;
    this.code = code;
    this.name = name;
    this.active = active;
    this.createdAt = now;
    this.updatedAt = now;
  }

  public void replace(
      String name, boolean active, List<RuleConditionEntity> replacement, Instant now) {
    this.name = name;
    this.active = active;
    this.updatedAt = now;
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
