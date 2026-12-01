package com.fraudengine.api.transaction;

import com.fraudengine.domain.transaction.TransactionCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/**
 * Caller-supplied transaction details. The external ID identifies retries of the same submission.
 */
@Schema(description = "Categorized transaction submitted for fraud assessment")
public record TransactionRequest(
    @NotBlank @Size(max = 100) @Schema(example = "550e8400-e29b-41d4-a716-446655440000")
        String externalTransactionId,
    @NotBlank @Size(max = 100) @Schema(example = "a1b2c3d4-1111-4abc-8def-123456789001")
        String customerId,
    @NotNull TransactionCategory category,
    @NotNull
        @DecimalMin(value = "0.01")
        @Digits(integer = 17, fraction = 2)
        @Schema(example = "15000.00")
        BigDecimal amount,
    // Currency for assessment and storage: ISO 4217 alphabetic-code format, without registry
    // validation.
    @NotBlank(message = "Currency is required")
        @Pattern(
            regexp = "[A-Z]{3}",
            message = "Currency must be three uppercase letters, for example ZAR")
        @Schema(example = "ZAR")
        String currency,
    @Size(max = 200) @Schema(example = "Example Merchant") String merchantName,
    // Caller-supplied transaction origin: ISO 3166-1 alpha-2 format, without registry validation.
    @NotBlank(message = "Country code is required")
        @Pattern(
            regexp = "[A-Z]{2}",
            message = "Country code must be two uppercase letters, for example ZA")
        @Schema(
            description =
                "Country where the transaction originated, supplied by the caller; format is validated but the country is not independently verified",
            example = "ZA")
        String countryCode,
    @NotNull @PastOrPresent @Schema(example = "2026-11-29T10:15:30Z") Instant occurredAt,
    @Schema(example = "{\"deviceRiskScore\":\"82\",\"channel\":\"MOBILE_APP\"}")
        Map<@NotBlank @Size(max = 100) String, @NotNull @Size(max = 1000) String> attributes) {}
