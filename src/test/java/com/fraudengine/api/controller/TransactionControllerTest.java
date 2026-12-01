package com.fraudengine.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fraudengine.api.transaction.TransactionResponse;
import com.fraudengine.application.service.TransactionService;
import com.fraudengine.domain.transaction.TransactionCategory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Checks transaction HTTP responses, validation errors and operational logging. */
@WebMvcTest(TransactionController.class)
@ExtendWith(OutputCaptureExtension.class)
class TransactionControllerTest {
  @Autowired MockMvc mockMvc;
  @MockitoBean TransactionService service;

  @Test
  void returns_field_errors_for_blank_and_malformed_currency() throws Exception {
    String request =
        """
        {"externalTransactionId":"payment-1","customerId":"customer-1","category":"CARD_PAYMENT","amount":1,"currency":"%s","countryCode":"ZA","occurredAt":"2020-01-01T00:00:00Z"}
        """;
    mockMvc
        .perform(
            post("/api/v1/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request.formatted("  ")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("Request validation failed"))
        .andExpect(jsonPath("$.errors.length()").value(1))
        .andExpect(jsonPath("$.errors[0].field").value("currency"))
        .andExpect(jsonPath("$.errors[0].message").value("Currency is required"));
    mockMvc
        .perform(
            post("/api/v1/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request.formatted("zar")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("currency"))
        .andExpect(
            jsonPath("$.errors[0].message")
                .value("Currency must be three uppercase letters, for example ZAR"));
  }

  @Test
  void creates_transaction_and_returns_assessment(CapturedOutput output) throws Exception {
    UUID id = UUID.randomUUID();
    when(service.process(any()))
        .thenReturn(
            new TransactionResponse(
                id,
                "payment-1",
                "customer-1",
                TransactionCategory.CARD_PAYMENT,
                new BigDecimal("15000.00"),
                "ZAR",
                "Merchant",
                "ZA",
                Instant.parse("2026-11-29T10:00:00Z"),
                Map.of(),
                true,
                com.fraudengine.domain.assessment.PaymentDecision.REVIEW,
                com.fraudengine.domain.assessment.ReviewStatus.PENDING,
                Instant.parse("2026-11-29T10:01:00Z"),
                List.of(),
                List.of()));

    mockMvc
        .perform(
            post("/api/v1/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                {"externalTransactionId":"payment-1","customerId":"customer-1","category":"CARD_PAYMENT","amount":15000.00,"currency":"ZAR","merchantName":"Merchant","countryCode":"ZA","occurredAt":"2026-11-29T10:00:00Z"}
                """))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/transactions/" + id))
        .andExpect(
            header().string("X-Request-Id", org.hamcrest.Matchers.matchesPattern("[0-9a-f-]{36}")))
        .andExpect(jsonPath("$.fraudFlag").value(true));
    org.assertj.core.api.Assertions.assertThat(output.getOut())
        .contains("Assessment created", id.toString())
        .doesNotContain("payment-1", "customer-1", "Merchant");
  }
}
