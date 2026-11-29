package com.example.fraud.application.service;

import com.example.fraud.api.rule.FraudRuleRequest;
import com.example.fraud.api.rule.FraudRuleResponse;
import com.example.fraud.application.exception.*;
import com.example.fraud.persistence.rule.RuleConditionEntity;
import com.example.fraud.persistence.rule.RuleDefinitionEntity;
import com.example.fraud.persistence.rule.RuleDefinitionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Application use case for managing database-driven fraud rules. */
@Service
@RequiredArgsConstructor
public class FraudRuleService {
  private final RuleDefinitionRepository repository;
  private final Clock clock;
  private final RuleDefinitionValidator validator;

  @Transactional
  public FraudRuleResponse create(FraudRuleRequest request) {
    validator.validate(request);
    if (repository.existsByCode(request.code())) throw new DuplicateRuleException(request.code());
    Instant now = clock.instant();
    RuleDefinitionEntity rule =
        new RuleDefinitionEntity(
            UUID.randomUUID(),
            request.code(),
            request.name(),
            request.reasonTemplate(),
            request.active(),
            now);
    request
        .conditions()
        .forEach(
            condition ->
                rule.addCondition(
                    new RuleConditionEntity(
                        UUID.randomUUID(),
                        condition.position(),
                        condition.field(),
                        condition.attributeKey(),
                        condition.operator(),
                        condition.comparisonValue())));
    try {
      // existsByCode is only a fast path. The database's unique code constraint resolves a race
      // between pods; flushing here lets this service return the domain conflict consistently.
      return FraudRuleResponse.from(repository.saveAndFlush(rule));
    } catch (DataIntegrityViolationException ex) {
      throw new DuplicateRuleException(request.code());
    }
  }

  @Transactional
  public FraudRuleResponse update(UUID id, FraudRuleRequest request) {
    validator.validate(request);
    RuleDefinitionEntity rule =
        repository.findById(id).orElseThrow(() -> new RuleNotFoundException(id));
    if (!rule.getCode().equals(request.code()))
      throw new InvalidRuleException("Rule code cannot be changed");
    rule.replace(
        request.name(),
        request.reasonTemplate(),
        request.active(),
        conditions(request),
        clock.instant());
    return FraudRuleResponse.from(rule);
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
}
