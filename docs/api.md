# API reference

The default base URL is `http://localhost:8080`. Swagger UI is at `/swagger-ui/index.html`; the generated OpenAPI document is at `/v3/api-docs`. All request bodies use JSON. IDs in resource paths are UUIDs.

| Method and path | Purpose | Success |
| --- | --- | --- |
| `POST /api/v1/transactions` | Assess and store a transaction, or replay the original assessment for a matching retry. | `201` for a new transaction; `200` for a matching retry, both with a `Location` header and assessment body. |
| `GET /api/v1/demo/customers` | List synthetic demo customer identities. | `200` with an array. |
| `GET /api/v1/transactions/{id}` | Retrieve a stored assessment by the generated ID. | `200` with assessment body. |
| `GET /api/v1/transactions/reviews?page=0` | List pending reviews, 50 per page. | `200` with an array. |
| `POST /api/v1/transactions/{id}/review` | Approve or reject a pending review. | `200` with updated assessment. |
| `GET /api/v1/fraud-rules` | List rule definitions, active and inactive. | `200` with an array. |
| `POST /api/v1/fraud-rules` | Create a rule. | `201`, with a `Location` header and rule body. |
| `PUT /api/v1/fraud-rules/{id}` | Replace a rule's editable fields and conditions. | `200` with rule body. |

The rule creation response provides a location, but the application currently exposes only the list endpoint for reading rules; there is no individual rule GET endpoint.

## Assess a transaction

```json
{
  "externalTransactionId": "550e8400-e29b-41d4-a716-446655440000",
  "customerId": "a1b2c3d4-1111-4abc-8def-123456789001",
  "category": "CARD_PAYMENT",
  "amount": 15000.00,
  "currency": "ZAR",
  "merchantName": "Example Merchant",
  "countryCode": "ZA",
  "occurredAt": "2026-01-01T10:15:30Z",
  "attributes": {"deviceRiskScore": "82"}
}
```

`externalTransactionId` and `customerId` are required, nonblank and at most 100 characters. The category is `CARD_PAYMENT`, `TRANSFER` or `CASH_WITHDRAWAL`. Amount must be at least 0.01, with at most 17 integer digits and two decimal places. Currency and country code must be three and two uppercase letters respectively. `occurredAt` must be a present or past instant. Merchant name is optional and limited to 200 characters. Attributes are optional string pairs; keys must be nonblank and at most 100 characters, and values must be non-null and at most 1,000 characters.

The IDs above are UUID examples; the API does not require UUIDs. Supply a stable external transaction ID that is unique across callers, and reuse it when retrying the same transaction. A matching retry returns the original assessment, even if a review has since changed the current decision; use the transaction GET endpoint for the current assessment. Reuse with different transaction details returns `409`. Amounts compare numerically, omitted attributes are equivalent to an empty map, and timestamps are compared at microsecond precision. Seeded synthetic history has no original response snapshot and returns `409` on retry.

The currency regex `[A-Z]{3}` follows the three-letter uppercase format of ISO 4217 alphabetic currency codes. Currency is stored with the transaction and can be used in fraud rule conditions. The regex checks the format only: it accepts `ZAR`, `USD` and other three-letter uppercase values, including codes that may not exist. `ZAR` is an example, not a restriction. The amount's two-decimal limit applies to every currency.

`countryCode` is the country where the transaction originated, supplied by the caller. It is stored with the transaction and used by `COUNTRY_CODE` fraud rule conditions. It does not necessarily represent the customer's residence or the merchant's country. The service does not derive or independently verify the origin. The regex `[A-Z]{2}` follows the two-letter uppercase format of ISO 3166-1 alpha-2 country codes; it checks the format only, not whether the code exists.

The response includes `id`, submitted fields, `fraudFlag`, `assessedAt`, `ruleEvaluations` and `auditTrail`. Each evaluation includes `ruleCode`, `triggered`, `reason`, `evaluatedAt` and `ruleSnapshot`. A snapshot is a JSON-encoded string, not a nested JSON object. `reason` is null for a rule that did not trigger.

The response also includes `paymentDecision` and `reviewStatus`. A new assessment is `ALLOW`/`NOT_REQUIRED` when no rule matches, or `REVIEW`/`PENDING` when one or more rules match. These are instructions to the caller: this service does not control a payment or hold funds. The seeded synthetic history has no decision and uses status `LEGACY`.

## Review an assessment

Send `Authorization: Bearer <review key>` to list or resolve reviews. The demo key is `demo-review-key`; `FRAUD_REVIEW_KEY` overrides it. The key is separate from the rule administrator key and is not an individual identity.

```json
{"outcome":"APPROVE","reviewer":"analyst","reason":"Customer verified"}
```

Submit the body above to `POST /api/v1/transactions/{id}/review`; use `REJECT` to resolve to `DECLINE`. Reviewer and reason are required, with maximum lengths of 100 and 500 characters respectively. Approval changes the decision to `ALLOW`; rejection changes it to `DECLINE`. Both mark review `COMPLETED`, preserve the original fraud flag, and add an audit record. The reviewer name is supplied by the caller and is not verified identity. Only pending reviews can be resolved; a repeated or competing resolution returns `409`. The payment system must consume and enforce the result; no payment-provider integration or notification is implemented. Queue pagination is zero-based and ordered by assessment time and ID.

## Manage rules

Rule writes require a bearer key. The demo key is `demo-rule-admin-key`; `FRAUD_RULE_ADMIN_KEY` overrides it. Rule listing and transaction endpoints are not protected by this filter. These source-visible shared keys are for demonstration; production should use authenticated users and role-based authorization.

```json
{
  "code": "ONLINE_HIGH_VALUE",
  "name": "Large online payment",
  "active": true,
  "conditions": [
    {"position": 0, "field": "CATEGORY", "operator": "EQUALS", "comparisonValue": "CARD_PAYMENT"},
    {"position": 1, "field": "AMOUNT", "operator": "GREATER_THAN_OR_EQUAL", "comparisonValue": "5000"}
  ]
}
```

Codes must start with an uppercase letter and contain 3–80 uppercase letters, digits or underscores. A rule needs 1–100 conditions with unique, nonnegative positions. The code cannot change on update. Set `active` to false to deactivate a rule. Updates replace the condition list rather than patching individual conditions.

The rule-code regex `[A-Z][A-Z0-9_]{2,79}` validates the identifier used to distinguish a rule in assessments and management. It enforces this application-specific format in both the API and the rule editor; it is not based on an external standard.

Fields are `AMOUNT`, `COUNTRY_CODE`, `CATEGORY`, `CURRENCY`, `MERCHANT_NAME`, `CUSTOMER_ID`, `CUSTOMER_PREVIOUS_TRANSACTION_COUNT` and `ATTRIBUTE`. An `ATTRIBUTE` condition requires `attributeKey`; other fields must not specify a nonblank key. Operators are `EQUALS`, `IN`, `CONTAINS`, `GREATER_THAN`, `GREATER_THAN_OR_EQUAL`, `LESS_THAN` and `LESS_THAN_OR_EQUAL`. Numeric operators apply only to `AMOUNT`, `CUSTOMER_PREVIOUS_TRANSACTION_COUNT` or `ATTRIBUTE` and require a numeric comparison value. `CONTAINS` is not allowed on amount or the transaction count.

The previous-transaction count is computed by the server from stored transactions with the same customer ID and an `occurredAt` strictly before the incoming event. It includes all outcomes, has no time window, and excludes the incoming event. The count is recorded in the `HISTORY_CHECKED` audit entry. Concurrent transactions may not observe each other; this is a demonstration, not a reliable real-time velocity control.

Conditions are combined with AND. String operations ignore case; `IN` splits the comparison value on commas and trims each candidate. Numeric comparisons use decimal values. Missing fields or attributes do not match, and a nonnumeric attribute does not match a numeric condition. Amount `EQUALS` and `IN` use string comparison, so formatting matters. For a matched rule, the assessment generates a reason listing up to five matched field/operator pairs and the number of remaining conditions. It omits transaction values and comparison values from the reason. The rule snapshot retains the configured condition details; unmatched rules have a null reason.

## Errors

Invalid request bodies and invalid rules return `400`; missing transaction or rule IDs return `404`; external transaction IDs reused with different details and duplicate rule codes return `409`. Missing or invalid rule administrator credentials return `401`. Domain errors handled by the API exception handler include `timestamp`, `status` and `message`. Bean validation errors on request bodies also include an `errors` array of objects with `field` and `message`, for example `{"field":"currency","message":"Currency is required"}`. Malformed JSON and other framework errors may have a different body. Other database and unexpected errors are not translated into duplicate conflicts.
