package com.fraudengine.api.rule.controller;

import com.fraudengine.api.rule.FraudRuleRequest;
import com.fraudengine.api.rule.FraudRuleResponse;
import com.fraudengine.application.service.FraudRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Exposes rule listing and the administrative endpoints for creating and updating definitions. */
@RestController
@RequestMapping("/api/v1/fraud-rules")
@Tag(name = "Fraud rules", description = "Manage fraud rules without a service release")
@RequiredArgsConstructor
@Slf4j
public class FraudRuleController {
  private final FraudRuleService service;

  @PostMapping
  @Operation(summary = "Add a fraud rule")
  public ResponseEntity<FraudRuleResponse> create(@Valid @RequestBody FraudRuleRequest request) {
    FraudRuleResponse response = service.create(request);
    log.info("Rule created: ruleId={} active={}", response.id(), response.active());
    return ResponseEntity.created(URI.create("/api/v1/fraud-rules/" + response.id()))
        .body(response);
  }

  @PutMapping("/{id}")
  @Operation(summary = "Update or activate/deactivate a fraud rule")
  public FraudRuleResponse update(
      @PathVariable UUID id, @Valid @RequestBody FraudRuleRequest request) {
    FraudRuleResponse response = service.update(id, request);
    log.info("Rule updated: ruleId={} active={}", response.id(), response.active());
    return response;
  }

  @GetMapping
  @Operation(summary = "List all fraud rules")
  public List<FraudRuleResponse> list() {
    return service.list();
  }
}
