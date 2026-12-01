package com.fraudengine.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraudengine.api.rule.FraudRuleRequest;
import com.fraudengine.api.rule.FraudRuleResponse;
import com.fraudengine.application.exception.*;
import com.fraudengine.persistence.rule.RuleAuditEntity;
import com.fraudengine.persistence.rule.RuleAuditRepository;
import com.fraudengine.persistence.rule.RuleConditionEntity;
import com.fraudengine.persistence.rule.RuleDefinitionEntity;
import com.fraudengine.persistence.rule.RuleDefinitionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Application use case for managing fraud rules. */
@Service
@RequiredArgsConstructor
public class FraudRuleService {
  private final RuleDefinitionRepository repository;
  private final Clock clock;
  private final RuleDefinitionValidator validator;
  private final RuleAuditRepository auditRepository;
  private final ObjectMapper objectMapper;

  @Transactional
  public FraudRuleResponse create(FraudRuleRequest request) {
    validator.validate(request);
    if (repository.existsByCode(request.code())) throw new DuplicateRuleException(request.code());
    Instant now = clock.instant();
    RuleDefinitionEntity rule =
        new RuleDefinitionEntity(
            UUID.randomUUID(), request.code(), request.name(), request.active(), now);
    conditions(request).forEach(rule::addCondition);
    try {
      // existsByCode is only a fast path. The database's unique code constraint resolves a race
      // between pods; flushing here lets this service return the domain conflict consistently.
      FraudRuleResponse response = FraudRuleResponse.from(repository.saveAndFlush(rule));
      audit(response, "CREATED", now);
      return response;
    } catch (DataIntegrityViolationException ex) {
      if (ConstraintViolations.isUniqueConstraint(ex, "fraud_rule_code_key")) {
        throw new DuplicateRuleException(request.code());
      }
      throw ex;
    }
  }

  @Transactional
  public FraudRuleResponse update(UUID id, FraudRuleRequest request) {
    validator.validate(request);
    RuleDefinitionEntity rule =
        repository.findById(id).orElseThrow(() -> new RuleNotFoundException(id));
    if (!rule.getCode().equals(request.code()))
      throw new InvalidRuleException("Rule code cannot be changed");
    rule.replace(request.name(), request.active(), conditions(request), clock.instant());
    FraudRuleResponse response = FraudRuleResponse.from(rule);
    audit(response, "UPDATED", clock.instant());
    return response;
  }

  @Transactional(readOnly = true)
  public List<FraudRuleResponse> list() {
    return repository.findAll().stream().map(FraudRuleResponse::from).toList();
  }

  private List<RuleConditionEntity> conditions(FraudRuleRequest request) {
    return request.conditions().stream()
        .map(
            condition ->
                new RuleConditionEntity(
                    UUID.randomUUID(),
                    condition.position(),
                    condition.field(),
                    condition.attributeKey(),
                    condition.operator(),
                    condition.comparisonValue()))
        .toList();
  }

  private void audit(FraudRuleResponse rule, String action, Instant now) {
    // The audit entry joins the surrounding transaction: a failed rule change leaves no entry.
    try {
      auditRepository.save(
          new RuleAuditEntity(
              UUID.randomUUID(), rule.id(), action, now, objectMapper.writeValueAsString(rule)));
    } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
      throw new IllegalStateException("Could not record rule change", ex);
    }
  }
}
