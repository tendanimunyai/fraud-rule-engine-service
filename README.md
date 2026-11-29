# Fraud Rule Engine Service

Spring Boot / Java 21 service for accepting categorized transaction events, evaluating fraud rules, and retaining an auditable assessment.

## Design

Fraud checks are database-managed definitions. Rules can be added or updated using the fraud-rule API; a release is not required. A rule has one or more conditions, which are combined with `AND`. Supported fields are `AMOUNT`, `COUNTRY_CODE`, `CATEGORY`, `CURRENCY`, `MERCHANT_NAME`, `CUSTOMER_ID`, and `ATTRIBUTE`; supported operators are `EQUALS`, `IN`, `GREATER_THAN`, `GREATER_THAN_OR_EQUAL`, `LESS_THAN`, `LESS_THAN_OR_EQUAL`, and `CONTAINS`.

`ATTRIBUTE` is the no-release extension point. Submit any new key/value pair in the transaction's `attributes` object, then create a rule with `field: "ATTRIBUTE"` and its `attributeKey`. Attributes are retained with the transaction so its evaluated result remains explainable.

Liquibase seeds these active rules initially:

- `HIGH_VALUE`: amount is at least 10,000.
- `HIGH_RISK_COUNTRY`: country is in the configured risk list.
- `LARGE_CASH_WITHDRAWAL`: cash withdrawal is at least 2,000.

Each accepted transaction is stored atomically with every rule outcome and two immutable audit records (`RECEIVED` and `EVALUATED`). Replays are rejected using the unique external transaction ID.

The code is intentionally organized by responsibility:

```
api/          HTTP request/response contracts and controller
application/service/   transaction and rule use cases; rule-definition validation
application/rule/source/      active rule retrieval
application/rule/field/       core and dynamic transaction-field resolution
application/rule/condition/   operator matching
application/rule/evaluation/  rule and assessment evaluation
application/exception/ application-specific failures
domain/       transaction model, rule vocabulary, and assessment results
persistence/  JPA entities and repository
config/       infrastructure wiring and OpenAPI metadata
```

`DatabaseBackedRuleEvaluator` reads all active definitions for each transaction in stable code order and returns an explainable `FraudAssessment`; the transaction service owns persistence and audit recording.

## Run with Docker

Docker Desktop (or Docker Engine with the Compose v2 plugin) is the only prerequisite. Java and
Gradle run inside the application container.

```bash
./scripts/setup.sh
```

The setup script builds the image, starts PostgreSQL and the service, and applies Liquibase changes.
The browser UI is available at `http://localhost:8080/`. Use the **Transaction tester** to submit
events and inspect their assessments, or use the **Rule console** to create and maintain fraud
rules. Swagger UI is available at `http://localhost:8080/swagger-ui/index.html`.

Use the lifecycle scripts on any machine:

```bash
./scripts/start.sh  # Start existing containers
./scripts/logs.sh   # Follow application logs
./scripts/test.sh   # Run the test suite inside Docker
./scripts/stop.sh   # Stop containers while retaining PostgreSQL data
```

Set `APP_PORT` to use a different host port, for example `APP_PORT=8081 ./scripts/setup.sh`.
The database is intentionally not exposed to the host; the application accesses it through the
internal Compose network.

## API and documentation

Swagger UI is available at `http://localhost:8080/swagger-ui/index.html` and the OpenAPI document at `/v3/api-docs`.

```bash
curl -X POST http://localhost:8080/api/v1/transactions \
  -H 'Content-Type: application/json' \
  -d '{
    "externalTransactionId":"payment-1001",
    "customerId":"customer-42",
    "category":"CARD_PAYMENT",
    "amount":15000.00,
    "currency":"ZAR",
    "merchantName":"Example Merchant",
    "countryCode":"ZA",
    "occurredAt":"2026-11-29T10:15:30Z",
    "attributes":{"deviceRiskScore":"82","channel":"MOBILE_APP"}
  }'
```

Retrieve the decision, individual rule evaluations, and audit trail with `GET /api/v1/transactions/{id}`.

## Manage rules without a release

Create a new rule with `POST /api/v1/fraud-rules`; it applies to subsequent transactions immediately.

```bash
curl -X POST http://localhost:8080/api/v1/fraud-rules \
  -H 'Content-Type: application/json' \
  -d '{
    "code":"ONLINE_HIGH_VALUE",
    "name":"Large online card payment",
    "reasonTemplate":"Large online card payment",
    "active":true,
    "conditions":[
      {"position":0,"field":"CATEGORY","operator":"EQUALS","comparisonValue":"CARD_PAYMENT"},
      {"position":1,"field":"AMOUNT","operator":"GREATER_THAN_OR_EQUAL","comparisonValue":"5000"}
    ]
  }'
```

For example, this condition flags a dynamically supplied device score with no Java change: `{"position":0,"field":"ATTRIBUTE","attributeKey":"deviceRiskScore","operator":"GREATER_THAN_OR_EQUAL","comparisonValue":"80"}`.

Use `PUT /api/v1/fraud-rules/{id}` to modify a definition or activate/deactivate it, and `GET /api/v1/fraud-rules` to inspect all definitions.

## Test without a local JDK

```bash
./scripts/test.sh
```

The test container uses the Gradle wrapper included in the repository. Java is formatted with Google
Java Format via Spotless; run `docker compose --profile tools run --rm test ./gradlew spotlessCheck`
to verify formatting inside Docker.
