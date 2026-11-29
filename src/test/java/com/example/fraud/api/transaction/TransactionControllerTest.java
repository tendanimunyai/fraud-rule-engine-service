package com.example.fraud.api.transaction;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.fraud.api.controller.TransactionController;
import com.example.fraud.application.service.TransactionService;
import com.example.fraud.domain.transaction.TransactionCategory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TransactionController.class)
class TransactionControllerTest {
  @Autowired MockMvc mockMvc;
  @MockBean TransactionService service;

  @Test
  void creates_transaction_and_returns_assessment() throws Exception {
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
        .andExpect(jsonPath("$.fraudFlag").value(true));
  }
}
