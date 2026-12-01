# System diagrams

These diagrams describe the current implementation and Liquibase schema. They use Mermaid and can be viewed in a Markdown renderer that supports Mermaid.

## Deployment architecture

```mermaid
flowchart LR
    client["API client"]
    browser["Browser"]
    subgraph compose["Docker Compose host"]
        subgraph app["Spring Boot application container"]
            ui["Static browser UI"]
            api["REST API and OpenAPI"]
            auth["Rule and review access filters"]
            service["Transaction and rule services"]
            engine["Fraud rule evaluator"]
            migration["Liquibase migrations"]
        end
        postgres[("PostgreSQL container")]
        volume[("PostgreSQL named volume")]
    end
    browser -->|"Load UI"| ui
    browser -->|"HTTP requests"| api
    client -->|"HTTP requests"| api
    api --> auth
    auth --> service
    service --> engine
    service -->|"Read and write"| postgres
    engine -->|"Read active rules"| postgres
    migration -->|"Apply schema changes"| postgres
    postgres -->|"Persist data"| volume
```

Read the diagram from left to right. Arrows show the direction in which a component initiates communication; they do not imply that each arrow is a separate network connection.

| Component | Responsibility |
| --- | --- |
| API client | An external application, such as a payment system, that submits transactions and consumes decisions. The payment system itself is not included in this repository. |
| Browser and static UI | The browser downloads the UI from the application and sends HTTP requests back to its API. |
| REST API and OpenAPI | The API accepts requests and returns responses. OpenAPI describes the endpoints. |
| Access filters | A demo rule administrator key protects rule writes. A separate demo review key protects the review queue and review actions. Environment variables can override the demo values. |
| Application services | The transaction service coordinates assessment and persistence; the rule service manages rule definitions and their history. |
| Fraud rule evaluator | Loads active rules, evaluates their conditions against a transaction and returns the results to the transaction service. |
| Liquibase | Applies the ordered database migrations at application startup. |
| PostgreSQL and volume | PostgreSQL stores rules, transactions, decisions and audit data. The named volume retains database files when the containers are stopped using the supplied scripts. |

The filters run on requests before controllers; the API box groups those entry points for readability. Transaction submission and retrieval, and rule listing, are accessible to clients that can reach the application. Both keys are shared credentials and do not establish individual identity. The diagram describes the supplied Compose deployment, not a production network, TLS termination or ingress.

## Transaction assessment sequence

```mermaid
sequenceDiagram
    actor Client
    participant API as Transaction API
    participant Service as Transaction service
    participant Engine as Fraud rule evaluator
    participant DB as PostgreSQL

    Client->>API: Submit transaction
    API->>API: Validate request
    API->>Service: Process transaction
    Service->>DB: Check external transaction ID
    Service->>DB: Count earlier customer transactions
    Service->>Engine: Assess transaction with history count
    Engine->>DB: Load active rules and conditions
    DB-->>Engine: Rule definitions
    Engine->>Engine: Evaluate conditions and snapshot rules
    Engine-->>Service: Fraud assessment
    Service->>DB: Save transaction, evaluations and audit records
    DB-->>Service: Persisted assessment
    Service-->>API: Assessment response
    API-->>Client: 201 Created and Location
```

The sequence shows one successful transaction assessment. Read it from top to bottom:

1. The client submits the transaction to `POST /api/v1/transactions`. The API validates the request before passing it to the service.
2. The service checks the external transaction ID. It then asks the evaluator to assess the transaction.
3. The evaluator loads active rules and their conditions. Conditions within a rule are combined with AND; a rule matches only if all its conditions match. The overall fraud flag is true if any rule matches.
4. The evaluator returns each rule result and its definition snapshot. The service stores the transaction, results and `RECEIVED`, `HISTORY_CHECKED` and `EVALUATED` audit entries in one database transaction. The history count uses stored transactions with the same customer ID and an occurrence time strictly before the new event.
5. After the write succeeds, the API returns `201 Created`, a `Location` header and the assessment. The response includes `ALLOW` when no rule matched or `REVIEW` when at least one matched.

The arrows from the service to the database summarize multiple persistence operations, not one SQL statement. The database also enforces external transaction ID uniqueness, including when requests arrive concurrently. A matching retry returns the original assessment, while reuse with different details returns `409`; a failed assessment rolls back its writes. The `RECEIVED` entry therefore records a successfully persisted assessment, not every request that was attempted. The diagram omits error paths and does not represent payment authorization or capture. The calling payment system must enforce any `REVIEW` decision.

## Review flow

```mermaid
flowchart LR
    assessment["New assessment"] --> match{"Any rule matched?"}
    match -->|"No"| allow["ALLOW"]
    match -->|"Yes"| review["REVIEW: pending"]
    review -->|"Reviewer approves"| approved["ALLOW: review completed"]
    review -->|"Reviewer rejects"| rejected["DECLINE: review completed"]
    approved --> caller["Payment system enforces decision"]
    rejected --> caller
    allow --> caller
```

Each box describes a decision held by the fraud service. The final box represents work required of a separate payment system:

| Path | Fraud service behavior | Payment system responsibility |
| --- | --- | --- |
| No rule matches | Stores `ALLOW` with review status `NOT_REQUIRED`. | Decide how to proceed with payment processing. |
| A rule matches | Stores `REVIEW` with status `PENDING` and includes the assessment in the review queue. | Pause the appropriate payment step according to its integration and payment method. |
| Reviewer approves | Changes the decision to `ALLOW` and status to `COMPLETED`; records a review audit entry. | Retrieve the outcome and decide how to continue the payment. |
| Reviewer rejects | Changes the decision to `DECLINE` and status to `COMPLETED`; records a review audit entry. | Retrieve the outcome and carry out the appropriate rejection or cancellation. |

A match is a risk indicator, not proof of fraud. Approval or rejection does not change the original `fraudFlag` or historical rule evaluations. Only pending items can be reviewed; a row lock prevents concurrent reviewers from both completing the same case. The reviewer name is caller-supplied and is not verified by the shared key.

This service records instructions and outcomes; it does not hold, capture, cancel or refund funds, notify the payment system, or automatically expire pending reviews. The integration must arrange how it learns about and enforces a decision. Seeded synthetic history has `LEGACY` review status and no decision, so it is not added to the queue.

## Entity relationship diagram

```mermaid
erDiagram
    transaction_event ||--o{ transaction_attribute : has
    transaction_event ||--|| fraud_assessment : has
    fraud_assessment ||--o{ rule_evaluation : contains
    fraud_assessment ||--o{ assessment_audit : records
    fraud_rule ||--o{ fraud_rule_condition : contains

    transaction_event {
        UUID id PK
        VARCHAR external_transaction_id UK
        VARCHAR customer_id
        VARCHAR category
        DECIMAL amount
        VARCHAR currency
        VARCHAR merchant_name
        VARCHAR country_code
        TIMESTAMP occurred_at
    }
    fraud_assessment {
        UUID id PK,FK
        BOOLEAN fraud_flag
        VARCHAR payment_decision
        VARCHAR review_status
        TIMESTAMP assessed_at
    }
    transaction_attribute {
        UUID transaction_id PK,FK
        VARCHAR attribute_key PK
        VARCHAR attribute_value
    }
    rule_evaluation {
        UUID id PK
        UUID assessment_id FK
        VARCHAR rule_code
        BOOLEAN triggered
        VARCHAR reason
        TIMESTAMP evaluated_at
        VARCHAR rule_snapshot
    }
    assessment_audit {
        UUID id PK
        UUID assessment_id FK
        VARCHAR action
        VARCHAR details
        TIMESTAMP created_at
    }
    fraud_rule {
        UUID id PK
        VARCHAR code UK
        VARCHAR name
        BOOLEAN active
        TIMESTAMP created_at
        TIMESTAMP updated_at
        BIGINT version
    }
    fraud_rule_condition {
        UUID id PK
        UUID rule_id FK
        INT position
        VARCHAR field_name
        VARCHAR attribute_key
        VARCHAR operator
        VARCHAR comparison_value
    }
    fraud_rule_audit {
        UUID id PK
        UUID rule_id
        VARCHAR action
        TIMESTAMP changed_at
        TEXT rule_snapshot
    }
    demo_customer {
        VARCHAR id PK
        VARCHAR display_name
    }
```

Read `||--o{` as “one to zero or many”: for example, one transaction can have zero or many attributes, and each attribute row belongs to exactly one transaction. The lines represent foreign keys in the migrations. `PK` marks a primary key, `FK` a foreign key and `UK` a unique value; `transaction_attribute` uses a composite primary key of transaction ID and attribute key. Types are simplified in the diagram; the Liquibase changelogs specify lengths, nullability and constraints. Timestamp columns include a time zone.

| Entity | What it stores and how to read its relationships |
| --- | --- |
| `transaction_event` | The submitted event. Its external transaction ID is unique. |
| `fraud_assessment` | The original fraud flag, current decision, review status, assessment time and original response snapshot. Its shared primary key links to one transaction. |
| `transaction_attribute` | Optional key/value data supplied with an event. Each row belongs to one transaction. |
| `rule_evaluation` | A result for one evaluated rule on one assessment, including whether it triggered, the reason and the rule snapshot. A transaction can have no results when no rules are active. |
| `assessment_audit` | Events for one assessment: `RECEIVED`, `HISTORY_CHECKED` and `EVALUATED`, plus `REVIEWED` if a review is completed. Seeded history uses `SYNTHETIC_DEMO`. |
| `fraud_rule` | The current definition and its activation state. The version supports detection of overlapping rule updates. |
| `fraud_rule_condition` | Conditions belonging to a rule. Each condition describes a field, operator and value; `attribute_key` selects a dynamic attribute when applicable. |
| `fraud_rule_audit` | A snapshot after a rule is created or updated through the service. Seeded rules do not receive a creation entry from the migration. |
| `demo_customer` | Synthetic customer identifiers and display names for the demo console. Transactions may reference these IDs, but there is no foreign key or customer-existence check. |

Two references are deliberately shown without relationship lines because the migrations do not define foreign keys for them. `fraud_rule_audit.rule_id` refers to a rule in application use, and `rule_evaluation.rule_code` identifies the evaluated rule by code. An evaluation's snapshot preserves the definition used even when the current rule changes; synthetic history has no evaluation snapshots. The application writes audit records but the database schema does not itself make them immutable.
