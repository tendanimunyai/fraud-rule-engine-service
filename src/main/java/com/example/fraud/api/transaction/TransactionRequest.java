package com.example.fraud.api.transaction;

import com.example.fraud.domain.transaction.TransactionCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Schema(description = "Categorized transaction submitted for fraud assessment")
public record TransactionRequest(
    @NotBlank @Size(max = 100) @Schema(example = "pay_20261129_001") String externalTransactionId,
    @NotBlank @Size(max = 100) @Schema(example = "customer-42") String customerId,
    @NotNull TransactionCategory category,
    @NotNull
        @DecimalMin(value = "0.01")
        @Digits(integer = 17, fraction = 2)
        @Schema(example = "15000.00")
        BigDecimal amount,
    @NotBlank @Pattern(regexp = "[A-Z]{3}") @Schema(example = "ZAR") String currency,
    @Size(max = 200) @Schema(example = "Example Merchant") String merchantName,
    @NotBlank @Pattern(regexp = "[A-Z]{2}") @Schema(example = "ZA") String countryCode,
    @NotNull @PastOrPresent @Schema(example = "2026-11-29T10:15:30Z") Instant occurredAt,
    @Schema(example = "{\"deviceRiskScore\":\"82\",\"channel\":\"MOBILE_APP\"}")
        Map<String, String> attributes) {}
