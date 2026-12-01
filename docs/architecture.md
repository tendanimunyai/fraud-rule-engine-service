# System architecture and data

See [system diagrams](diagrams.md) for deployment, assessment sequence and entity relationships.

## Purpose and boundaries

The fraud rule engine receives transaction events, evaluates the active fraud rules and stores the result. A flagged transaction is an assessment for the caller to act on; the service does not block payments or contact external fraud systems. Rules are managed through the API and stored in PostgreSQL.

```mermaid
flowchart LR
  Client[Client or browser] --> API[HTTP API]
  API --> Service[Application services]
  Service --> Engine[Fraud rule evaluator]
  Engine --> DB[(PostgreSQL)]
  Service --> DB
```

The Spring Boot application serves the browser UI, REST endpoints and OpenAPI documentation. Liquibase applies schema changes at startup. JPA validates the schema and accesses transactional data. The Compose setup runs the application and PostgreSQL as separate containers.


## Transaction assessment

1. The transaction controller validates the request. The service checks whether the external transaction ID already exists.
2. The evaluator loads active rules in code order. Within a rule, every condition must match. The transaction is flagged if at least one rule matches; with no active rules it is not flagged.
3. The service saves the transaction, a result and definition snapshot for each evaluated rule, and `RECEIVED`, `HISTORY_CHECKED` and `EVALUATED` audit entries in one database transaction. The history entry records the number of stored transactions for the same customer with an earlier occurrence time.
4. The response includes the generated transaction ID, decision, rule results and audit trail. A subsequent GET retrieves the stored assessment.

New transactions with a rule match receive `REVIEW` and enter the pending review queue; other new transactions receive `ALLOW`. A reviewer can approve or reject a pending item, changing its decision to `ALLOW` or `DECLINE`. The original rule result remains intact. A row lock ensures only one concurrent review succeeds. The payment system is responsible for holding and later continuing or rejecting the payment; this service does not execute those actions or send notifications. Seeded synthetic history is marked `LEGACY` and is not queued.

The database has a unique constraint on the external transaction ID to resolve concurrent submissions. Matching retries return the stored original assessment; reuse with different details returns a conflict. Seeded synthetic history has no original response snapshot and cannot be replayed. Failed processing rolls back the transaction and its associated records.

## Rule management and history

Rules consist of a unique, immutable code, a name, an active flag and ordered conditions. When a rule matches, the assessment generates and stores a reason based on those conditions. Creating or updating a rule validates its conditions and stores an audit snapshot with the change in the same transaction. A version column detects overlapping updates. New assessments record the definition used for each evaluation, so a later rule edit does not overwrite that evidence. Snapshots are JSON strings in the API response; synthetic history entries do not have rule snapshots.

An audit entry contains the rule ID, action, time and resulting snapshot. The shared administrator key does not identify an individual actor. Seeded rules originate in the migration and do not have a corresponding creation entry in `fraud_rule_audit`.

## Data model

| Table | Purpose |
| --- | --- |
| `transaction_event` | Submitted transaction; external ID is unique. |
| `fraud_assessment` | Decision, review state, assessment time and original response snapshot; one per transaction. |
| `transaction_attribute` | Optional string key/value pairs belonging to a transaction. |
| `rule_evaluation` | Rule code, match result, reason, evaluation time and rule snapshot for an assessment. |
| `assessment_audit` | Receipt, evaluation and review records for an assessment. |
| `fraud_rule` | Current rule definition, activation state, timestamps and version. |
| `fraud_rule_condition` | Fields, operators and comparison values for the current rule. |
| `fraud_rule_audit` | Snapshot of each rule created or updated through the service. |
| `demo_customer` | Synthetic names and identifiers offered in the demo console; it is not linked by a database foreign key to transactions. |

The application creates audit records but does not enforce database-level immutability. Protect the database and define retention, backup and access policies appropriate to the deployment.

## Code map

- `api`: HTTP controllers, validation contracts and error mapping.
- `application/service`: transaction and rule use cases and rule validation.
- `application/rule`: active-rule loading, field resolution, condition matching and evaluation.
- `domain`: transaction, rule and assessment types.
- `persistence`: JPA entities and repositories.
- `config`: administrator-key filter, clock and OpenAPI setup.
- `src/main/resources/db/changelog`: ordered Liquibase migrations.
- `src/main/resources/static`: browser transaction tester and rule console.
