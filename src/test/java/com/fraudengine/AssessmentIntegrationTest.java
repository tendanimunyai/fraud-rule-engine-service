package com.fraudengine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fraudengine.api.rule.FraudRuleRequest;
import com.fraudengine.api.transaction.TransactionRequest;
import com.fraudengine.application.service.FraudRuleService;
import com.fraudengine.application.service.TransactionService;
import com.fraudengine.domain.rule.ComparisonOperator;
import com.fraudengine.domain.rule.RuleField;
import com.fraudengine.domain.transaction.TransactionCategory;
import com.fraudengine.persistence.rule.RuleAuditRepository;
import com.fraudengine.persistence.transaction.TransactionRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Exercises the HTTP, service and persistence layers together for assessment, replay and review
 * workflows.
 */
@SpringBootTest(
    properties = {"fraud.rule-admin-key=test-admin-key", "fraud.review-key=test-review-key"})
@AutoConfigureMockMvc
class AssessmentIntegrationTest {
  @Autowired TransactionService transactions;
  @Autowired FraudRuleService rules;
  @Autowired RuleAuditRepository ruleAudits;
  @Autowired TransactionRepository transactionRepository;
  @Autowired MockMvc mvc;
  @Autowired com.fasterxml.jackson.databind.ObjectMapper objectMapper;

  @Test
  void lists_synthetic_customers_for_the_demo() throws Exception {
    mvc.perform(get("/api/v1/demo/customers"))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$[?(@.id == 'demo-customer-42')].displayName")
                .value(org.hamcrest.Matchers.hasItem("Alex Demo")));
  }

  @Test
  void seeded_history_triggers_demo_rule_only_for_the_demo_customer() {
    var historyCustomer =
        transactions.process(
            new TransactionRequest(
                UUID.randomUUID().toString(),
                "demo-customer-42",
                TransactionCategory.CARD_PAYMENT,
                new BigDecimal("1.00"),
                "ZAR",
                null,
                "ZA",
                Instant.now().minusSeconds(1),
                Map.of()));
    assertThat(historyCustomer.ruleEvaluations())
        .filteredOn(e -> e.ruleCode().equals("DEMO_CUSTOMER_HISTORY"))
        .singleElement()
        .satisfies(e -> assertThat(e.triggered()).isTrue());
    assertThat(historyCustomer.auditTrail())
        .anyMatch(a -> a.action().equals("HISTORY_CHECKED") && a.details().contains("count="));

    var otherCustomer =
        transactions.process(
            new TransactionRequest(
                UUID.randomUUID().toString(),
                "other-" + UUID.randomUUID(),
                TransactionCategory.CARD_PAYMENT,
                new BigDecimal("1.00"),
                "ZAR",
                null,
                "ZA",
                Instant.now().minusSeconds(1),
                Map.of()));
    assertThat(otherCustomer.ruleEvaluations())
        .filteredOn(e -> e.ruleCode().equals("DEMO_CUSTOMER_HISTORY"))
        .singleElement()
        .satisfies(e -> assertThat(e.triggered()).isFalse());
  }

  @Test
  void retrieves_assessment_and_preserves_rule_snapshot_after_update() {
    String code = "TEST_" + UUID.randomUUID().toString().replace("-", "").toUpperCase();
    var original = rule(code, "10");
    var created = rules.create(original);
    var result =
        transactions.process(
            new TransactionRequest(
                UUID.randomUUID().toString(),
                "customer",
                TransactionCategory.CARD_PAYMENT,
                new BigDecimal("20.00"),
                "ZAR",
                null,
                "ZA",
                Instant.now().minusSeconds(5),
                Map.of()));
    rules.update(created.id(), rule(code, "100"));
    var retrieved = transactions.get(result.id());
    assertThat(retrieved.auditTrail()).hasSize(3);
    assertThat(retrieved.ruleEvaluations())
        .filteredOn(e -> e.ruleCode().equals(code))
        .singleElement()
        .satisfies(
            e -> {
              assertThat(e.triggered()).isTrue();
              assertThat(e.ruleSnapshot()).contains("\"comparisonValue\":\"10\"");
            });
    assertThat(ruleAudits.countByRuleId(created.id())).isEqualTo(2);
  }

  @Test
  void rejects_unauthorized_rule_changes_and_invalid_attributes() throws Exception {
    mvc.perform(post("/api/v1/fraud-rules").contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/v1/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
            {"externalTransactionId":"bad-attribute","customerId":"c","category":"CARD_PAYMENT","amount":1,"currency":"ZAR","countryCode":"ZA","occurredAt":"2020-01-01T00:00:00Z","attributes":{"device":null}}
            """))
        .andExpect(status().isBadRequest());
  }

  @Test
  void nonnumeric_dynamic_attribute_does_not_match_numeric_rule() {
    String code = "TEST_" + UUID.randomUUID().toString().replace("-", "").toUpperCase();
    rules.create(
        new FraudRuleRequest(
            code,
            "Test",
            true,
            List.of(
                new FraudRuleRequest.RuleConditionRequest(
                    0, RuleField.ATTRIBUTE, "score", ComparisonOperator.GREATER_THAN, "10"))));
    var result =
        transactions.process(
            new TransactionRequest(
                UUID.randomUUID().toString(),
                "customer",
                TransactionCategory.CARD_PAYMENT,
                new BigDecimal("20.00"),
                "ZAR",
                null,
                "ZA",
                Instant.now().minusSeconds(5),
                Map.of("score", "unknown")));
    assertThat(result.ruleEvaluations())
        .filteredOn(e -> e.ruleCode().equals(code))
        .singleElement()
        .satisfies(e -> assertThat(e.triggered()).isFalse());
  }

  @Test
  void review_requires_authentication_and_records_a_final_decision_once() throws Exception {
    var result =
        transactions.process(
            new TransactionRequest(
                UUID.randomUUID().toString(),
                "customer",
                TransactionCategory.CARD_PAYMENT,
                new BigDecimal("15000.00"),
                "ZAR",
                null,
                "ZA",
                Instant.now().minusSeconds(5),
                Map.of()));
    assertThat(result.paymentDecision())
        .isEqualTo(com.fraudengine.domain.assessment.PaymentDecision.REVIEW);
    String review =
        "{\"outcome\":\"APPROVE\",\"reviewer\":\"analyst\",\"reason\":\"Verified customer\"}";
    mvc.perform(
            post("/api/v1/transactions/{id}/review", result.id())
                .contentType(MediaType.APPLICATION_JSON)
                .content(review))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/v1/transactions/{id}/review", result.id())
                .header("Authorization", "Bearer test-review-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(review))
        .andExpect(status().isOk());
    var updated = transactions.get(result.id());
    assertThat(updated.paymentDecision())
        .isEqualTo(com.fraudengine.domain.assessment.PaymentDecision.ALLOW);
    assertThat(updated.reviewStatus())
        .isEqualTo(com.fraudengine.domain.assessment.ReviewStatus.COMPLETED);
    assertThat(updated.fraudFlag()).isTrue();
    assertThat(updated.auditTrail())
        .anyMatch(a -> a.action().equals("REVIEWED") && a.details().contains("Verified customer"));
    mvc.perform(
            post("/api/v1/transactions/{id}/review", result.id())
                .header("Authorization", "Bearer test-review-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(review))
        .andExpect(status().isConflict());
  }

  @Test
  void pending_review_can_be_rejected_and_queue_is_protected() throws Exception {
    var result =
        transactions.process(
            new TransactionRequest(
                UUID.randomUUID().toString(),
                "customer",
                TransactionCategory.CARD_PAYMENT,
                new BigDecimal("20000.00"),
                "ZAR",
                null,
                "ZA",
                Instant.now().minusSeconds(5),
                Map.of()));
    mvc.perform(get("/api/v1/transactions/reviews")).andExpect(status().isUnauthorized());
    mvc.perform(
            get("/api/v1/transactions/reviews").header("Authorization", "Bearer test-review-key"))
        .andExpect(status().isOk());
    mvc.perform(
            post("/api/v1/transactions/{id}/review", result.id())
                .header("Authorization", "Bearer test-review-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"outcome\":\"REJECT\",\"reviewer\":\"analyst\",\"reason\":\"Unable to verify\"}"))
        .andExpect(status().isOk());
    assertThat(transactions.get(result.id()).paymentDecision())
        .isEqualTo(com.fraudengine.domain.assessment.PaymentDecision.DECLINE);
  }

  @Test
  void rule_api_creates_updates_lists_and_rejects_invalid_requests() throws Exception {
    String code = "TEST_" + UUID.randomUUID().toString().replace("-", "").toUpperCase();
    String body = objectMapper.writeValueAsString(rule(code, "20"));
    var created =
        mvc.perform(
                post("/api/v1/fraud-rules")
                    .header("Authorization", "Bearer test-admin-key")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.reasonTemplate").doesNotExist())
            .andReturn();
    String id =
        objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();
    mvc.perform(
            post("/api/v1/fraud-rules")
                .header("Authorization", "Bearer test-admin-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isConflict());
    mvc.perform(
            put("/api/v1/fraud-rules/{id}", id)
                .header("Authorization", "Bearer test-admin-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(rule(code, "30"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.conditions[0].comparisonValue").value("30"));
    mvc.perform(
            put("/api/v1/fraud-rules/{id}", id)
                .header("Authorization", "Bearer test-admin-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(rule("CHANGED_CODE", "30"))))
        .andExpect(status().isBadRequest());
    String invalid =
        objectMapper.writeValueAsString(
            new FraudRuleRequest(
                "INVALID_RULE",
                "Rule",
                true,
                List.of(
                    new FraudRuleRequest.RuleConditionRequest(
                        0, RuleField.CURRENCY, null, ComparisonOperator.GREATER_THAN, "10"))));
    mvc.perform(
            post("/api/v1/fraud-rules")
                .header("Authorization", "Bearer test-admin-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalid))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/api/v1/fraud-rules")).andExpect(status().isOk());
    mvc.perform(
            put("/api/v1/fraud-rules/{id}", UUID.randomUUID())
                .header("Authorization", "Bearer test-admin-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isNotFound());
    mvc.perform(
            post("/api/v1/fraud-rules")
                .header("Authorization", "Bearer test-admin-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void transaction_api_returns_conflict_for_duplicate_and_not_found_for_unknown_id()
      throws Exception {
    String externalId = UUID.randomUUID().toString();
    String body =
        "{\"externalTransactionId\":\""
            + externalId
            + "\",\"customerId\":\"c\",\"category\":\"CARD_PAYMENT\",\"amount\":1,\"currency\":\"ZAR\",\"countryCode\":\"ZA\",\"occurredAt\":\"2020-01-01T00:00:00Z\"}";
    var created =
        mvc.perform(
                post("/api/v1/transactions").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andReturn();
    String id =
        objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();
    mvc.perform(get("/api/v1/transactions/{id}", id)).andExpect(status().isOk());
    mvc.perform(post("/api/v1/transactions").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(id));
    mvc.perform(
            post("/api/v1/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body.replace("\"amount\":1", "\"amount\":2")))
        .andExpect(status().isConflict());
    mvc.perform(get("/api/v1/transactions/{id}", UUID.randomUUID()))
        .andExpect(status().isNotFound());
    mvc.perform(
            post("/api/v1/transactions/{id}/review", UUID.randomUUID())
                .header("Authorization", "Bearer test-review-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"outcome\":\"REJECT\",\"reviewer\":\"a\",\"reason\":\"reason\"}"))
        .andExpect(status().isNotFound());
  }

  @Test
  void matching_retry_returns_original_assessment_after_review() throws Exception {
    String externalId = UUID.randomUUID().toString();
    String body =
        """
        {"externalTransactionId":"%s","customerId":"customer","category":"CARD_PAYMENT","amount":15000,"currency":"ZAR","countryCode":"ZA","occurredAt":"2020-01-01T00:00:00Z"}
        """
            .formatted(externalId);
    var created =
        mvc.perform(
                post("/api/v1/transactions").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andReturn();
    String id =
        objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();
    mvc.perform(
            post("/api/v1/transactions/{id}/review", id)
                .header("Authorization", "Bearer test-review-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"outcome\":\"APPROVE\",\"reviewer\":\"analyst\",\"reason\":\"Verified\"}"))
        .andExpect(status().isOk());
    var replay =
        mvc.perform(
                post("/api/v1/transactions").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.paymentDecision").value("REVIEW"))
            .andExpect(jsonPath("$.reviewStatus").value("PENDING"))
            .andReturn();
    assertThat(objectMapper.readTree(replay.getResponse().getContentAsString()))
        .isEqualTo(objectMapper.readTree(created.getResponse().getContentAsString()));
  }

  @Test
  void concurrent_matching_submissions_return_the_same_assessment() throws Exception {
    String externalId = UUID.randomUUID().toString();
    String body =
        """
        {"externalTransactionId":"%s","customerId":"customer","category":"CARD_PAYMENT","amount":1,"currency":"ZAR","countryCode":"ZA","occurredAt":"2020-01-01T00:00:00Z"}
        """
            .formatted(externalId);
    var ready = new java.util.concurrent.CountDownLatch(2);
    var start = new java.util.concurrent.CountDownLatch(1);
    var executor = java.util.concurrent.Executors.newFixedThreadPool(2);
    try {
      java.util.concurrent.Callable<org.springframework.test.web.servlet.MvcResult> submit =
          () -> {
            ready.countDown();
            if (!start.await(5, java.util.concurrent.TimeUnit.SECONDS))
              throw new IllegalStateException("start timed out");
            return mvc.perform(
                    post("/api/v1/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
          };
      var first = executor.submit(submit);
      var second = executor.submit(submit);
      assertThat(ready.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
      start.countDown();
      var a = first.get(15, java.util.concurrent.TimeUnit.SECONDS).getResponse();
      var b = second.get(15, java.util.concurrent.TimeUnit.SECONDS).getResponse();
      assertThat(List.of(a.getStatus(), b.getStatus())).containsExactlyInAnyOrder(200, 201);
      assertThat(objectMapper.readTree(a.getContentAsString()).get("id"))
          .isEqualTo(objectMapper.readTree(b.getContentAsString()).get("id"));
      assertThat(transactionRepository.findByExternalTransactionId(externalId)).isPresent();
    } finally {
      start.countDown();
      executor.shutdownNow();
    }
  }

  @Test
  void only_one_concurrent_reviewer_can_complete_a_case() throws Exception {
    var transaction =
        transactions.process(
            new TransactionRequest(
                UUID.randomUUID().toString(),
                "customer",
                TransactionCategory.CARD_PAYMENT,
                new BigDecimal("20000.00"),
                "ZAR",
                null,
                "ZA",
                Instant.now().minusSeconds(5),
                Map.of()));
    var ready = new java.util.concurrent.CountDownLatch(2);
    var start = new java.util.concurrent.CountDownLatch(1);
    var executor = java.util.concurrent.Executors.newFixedThreadPool(2);
    try {
      java.util.concurrent.Callable<String> review =
          () -> {
            ready.countDown();
            if (!start.await(5, java.util.concurrent.TimeUnit.SECONDS))
              throw new IllegalStateException("start timed out");
            try {
              transactions.review(
                  transaction.id(),
                  new com.fraudengine.api.transaction.ReviewRequest(
                      com.fraudengine.api.transaction.ReviewRequest.Outcome.APPROVE,
                      "reviewer",
                      "checked"));
              return "completed";
            } catch (com.fraudengine.application.exception.ReviewConflictException ex) {
              return "conflict";
            }
          };
      var first = executor.submit(review);
      var second = executor.submit(review);
      assertThat(ready.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
      start.countDown();
      assertThat(
              List.of(
                  first.get(10, java.util.concurrent.TimeUnit.SECONDS),
                  second.get(10, java.util.concurrent.TimeUnit.SECONDS)))
          .containsExactlyInAnyOrder("completed", "conflict");
      assertThat(
              transactions.get(transaction.id()).auditTrail().stream()
                  .filter(a -> a.action().equals("REVIEWED")))
          .hasSize(1);
    } finally {
      start.countDown();
      executor.shutdownNow();
    }
  }

  private FraudRuleRequest rule(String code, String threshold) {
    return new FraudRuleRequest(
        code,
        "Test",
        true,
        List.of(
            new FraudRuleRequest.RuleConditionRequest(
                0, RuleField.AMOUNT, null, ComparisonOperator.GREATER_THAN, threshold)));
  }
}
