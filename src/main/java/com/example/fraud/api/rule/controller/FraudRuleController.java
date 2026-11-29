package com.example.fraud.api.rule.controller;

import com.example.fraud.api.rule.FraudRuleRequest;
import com.example.fraud.api.rule.FraudRuleResponse;
import com.example.fraud.application.service.FraudRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/fraud-rules")
@Tag(name = "Fraud rules", description = "Manage database-driven rules without a service release")
@RequiredArgsConstructor
public class FraudRuleController {
  private final FraudRuleService service;

  @PostMapping
  @Operation(summary = "Add a fraud rule")
  public ResponseEntity<FraudRuleResponse> create(@Valid @RequestBody FraudRuleRequest request) {
    FraudRuleResponse response = service.create(request);
    return ResponseEntity.created(URI.create("/api/v1/fraud-rules/" + response.id()))
        .body(response);
  }

  @PutMapping("/{id}")
  @Operation(summary = "Update or activate/deactivate a fraud rule")
  public FraudRuleResponse update(
      @PathVariable UUID id, @Valid @RequestBody FraudRuleRequest request) {
    return service.update(id, request);
  }

  @GetMapping
  @Operation(summary = "List all fraud rules")
  public List<FraudRuleResponse> list() {
    return service.list();
  }
}
