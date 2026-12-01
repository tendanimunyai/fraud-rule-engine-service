# Fraud Rule Engine Service

Spring Boot / Java 21 service for accepting categorized transaction events, evaluating fraud rules, and retaining an auditable assessment.

System documentation: [architecture and data](docs/architecture.md), [system diagrams](docs/diagrams.md), [API reference](docs/api.md), and [operations guide](docs/operations.md).

## Design

Fraud checks are database-managed definitions. Rules can be added or updated using the fraud-rule API; a release is not required. A rule has one or more conditions, which are combined with `AND`. Supported fields are `AMOUNT`, `COUNTRY_CODE`, `CATEGORY`, `CURRENCY`, `MERCHANT_NAME`, `CUSTOMER_ID`, `CUSTOMER_PREVIOUS_TRANSACTION_COUNT`, and `ATTRIBUTE`; supported operators are `EQUALS`, `IN`, `GREATER_THAN`, `GREATER_THAN_OR_EQUAL`, `LESS_THAN`, `LESS_THAN_OR_EQUAL`, and `CONTAINS`.

`ATTRIBUTE` is the no-release extension point. Submit any new key/value pair in the transaction's `attributes` object, then create a rule with `field: "ATTRIBUTE"` and its `attributeKey`. Attributes are retained with the transaction so its evaluated result remains explainable.

Liquibase seeds these active rules initially:

- `HIGH_VALUE`: amount is at least 10,000.
- `HIGH_RISK_COUNTRY`: country is in the configured risk list.
- `LARGE_CASH_WITHDRAWAL`: cash withdrawal is at least 2,000.
- `DEMO_CUSTOMER_HISTORY`: the synthetic customer `demo-customer-42` has at least two earlier recorded transactions.

Each accepted transaction is stored atomically with every rule outcome and audit records (`RECEIVED`, `HISTORY_CHECKED`, and `EVALUATED`). Matching retries using the unique external transaction ID return the original assessment; reuse with different transaction details returns a conflict. Database permissions and retention controls are needed to protect stored audit records.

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

When a transaction arrives, the controller validates its request, then `TransactionService` checks the external ID and passes the event to the evaluator. The evaluator loads active rules; each rule matches only when all its conditions match. The service saves the transaction, individual decisions, rule snapshots, and audit entries together. A database constraint protects against concurrent requests with the same external ID.

When a rule is created or edited, `RuleDefinitionValidator` checks its field and operator combinations. `FraudRuleService` saves the definition and its audit snapshot in one transaction. A version column detects overlapping updates. Existing transactions keep the snapshot that was used for their assessment.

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
    "externalTransactionId":"550e8400-e29b-41d4-a716-446655440000",
    "customerId":"a1b2c3d4-1111-4abc-8def-123456789001",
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


Use `demo-customer-42` to try the customer history rule; two synthetic 2020 transactions for this customer are seeded by migration. The history rule is limited to that demo customer; the entries are marked `LEGACY` and `SYNTHETIC_DEMO`, not actual assessed payments. The count includes all earlier recorded transactions for the same customer, regardless of outcome, and is recorded in the new assessment's audit. It is a demo heuristic: having two prior transactions is not evidence of fraud. It is not a rolling-window velocity rule and concurrent submissions can miss each other.

## Manage rules without a release

For the demo, rule creation and updates use the shared key `demo-rule-admin-key`, which is prefilled in the browser console. It is intentionally included in the source and is not a real secret. You can override it with `FRAUD_RULE_ADMIN_KEY` and enter the same value in the console. For production, replace this demo mechanism with authenticated users and role-based authorization. Transaction endpoints and rule listing remain accessible to clients that can reach the service.

## Payment decisions and review

New assessments return `paymentDecision`: `ALLOW` when no rules match and `REVIEW` when any rule matches. The calling payment system must enforce the decision; this service does not place a payment or funds on hold, capture, cancel or refund a payment. Reviews can resolve to `ALLOW` or `DECLINE`. The original `fraudFlag` remains unchanged as the historical rule result.

The demo review key is `demo-review-key`, overridable with `FRAUD_REVIEW_KEY`. With `Authorization: Bearer <review key>`, use `GET /api/v1/transactions/reviews?page=0` to list pending assessments (50 per page), and `POST /api/v1/transactions/{id}/review` with `{"outcome":"APPROVE","reviewer":"analyst","reason":"Customer verified"}` to complete a review. Use `REJECT` to decline. A completed review cannot be changed through this endpoint. The reviewer name is caller-supplied, not verified by the shared key. The seeded synthetic history has `reviewStatus: LEGACY` and no payment decision; it is not added to the queue.

Each new assessment stores a snapshot of every evaluated rule. Rule changes are also recorded in `fraud_rule_audit`. Synthetic history entries are seeded without rule snapshots. Numeric conditions on a nonnumeric attribute evaluate as not matched.

Create a new rule with `POST /api/v1/fraud-rules`; it applies to subsequent transactions immediately.

```bash
curl -X POST http://localhost:8080/api/v1/fraud-rules \
  -H 'Content-Type: application/json' \
  -H "Authorization: Bearer ${FRAUD_RULE_ADMIN_KEY:-demo-rule-admin-key}" \
  -d '{
    "code":"ONLINE_HIGH_VALUE",
    "name":"Large online card payment",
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

Run `./gradlew test jacocoTestReport` to execute the unit and integration tests and generate coverage reports at `build/reports/jacoco/test/html/index.html` and `build/reports/jacoco/test/jacocoTestReport.xml`. Integration tests default to H2 in PostgreSQL compatibility mode. To run them against PostgreSQL, set `TEST_DB_URL`, `TEST_DB_USERNAME` and `TEST_DB_PASSWORD` to a dedicated empty test database; the tests create and modify data. Run with `--rerun-tasks` when changing databases so Gradle does not reuse a previous test result.
