# Operations guide

## Start and stop

Docker Engine or Docker Desktop with Compose v2 is required for the supplied container workflow. Demo credentials are supplied in the configuration, so the service can be started directly:

```bash
./scripts/setup.sh
```

The setup script builds and starts the application and PostgreSQL. Open `http://localhost:8080/` for the UI. Set `APP_PORT` before startup to change the host port. PostgreSQL is not published to the host by Compose. The Compose credentials are development defaults; configure appropriate credentials and access controls for a real deployment.

```bash
./scripts/start.sh  # Start containers using the current Compose configuration
./scripts/logs.sh   # Follow application logs
./scripts/stop.sh   # Stop and remove containers; retain the named PostgreSQL volume
./scripts/test.sh   # Run tests in the tools container
```

Changing environment variables requires recreating the application container; running the setup or start script invokes Compose with the current configuration. The bundled keys are public demo values. Production should replace the shared-key mechanism with authenticated users and role-based authorization.

## Configuration

| Variable | Default | Purpose |
| --- | --- | --- |
| `FRAUD_RULE_ADMIN_KEY` | `demo-rule-admin-key` | Demo bearer credential for rule writes. |
| `FRAUD_REVIEW_KEY` | `demo-review-key` | Demo bearer credential for listing and resolving reviews. |
| `DB_URL` | `jdbc:postgresql://localhost:5432/fraud` | JDBC URL outside the supplied Compose app configuration. |
| `DB_USERNAME` | `fraud` | Database username. |
| `DB_PASSWORD` | `fraud` | Database password. |
| `APP_PORT` | `8080` | Host port used by Compose. |

Compose sets the application database URL and credentials explicitly in `docker-compose.yml`; setting those shell variables alone does not override those Compose entries. The administrator key is passed into the application container from the shell environment.

The review key is also passed into the application container. Rule administration and review access use separate shared keys; neither establishes an individual identity. The supplied service has no automatic reviewer notification, expiry policy, or payment-provider integration. A payment system must enforce review decisions and arrange how pending cases are monitored and resolved.

## Application logs

The service uses Spring Boot's default logging and writes to the console. Each HTTP request receives a server-generated `X-Request-Id` response header; the same ID appears in the log context for that request. Client-supplied request IDs are not reused. Application logs record completed assessments, matching retries, rule changes, completed reviews and conflict types. Validation failures are logged at debug level with an error count. Assessment and review logs use the generated transaction ID, not the external transaction ID, customer ID, request body or reviewer-provided reason. The database audit trail remains the source of assessment and review history.

For local diagnostics, set `LOGGING_LEVEL_COM_FRAUDENGINE=DEBUG`; use your deployment's log collection, access controls and retention settings for operational logs.

## Database and migrations

Liquibase runs the ordered changelog on startup, followed by Hibernate schema validation. Migration 002 seeds `HIGH_VALUE`, `HIGH_RISK_COUNTRY` and `LARGE_CASH_WITHDRAWAL`; their current definitions can subsequently be edited. The changelog also creates rule history and assessment snapshots.

Back up the PostgreSQL data and test restoration before applying changes in an environment with valuable data. The supplied Compose configuration uses the `postgres-data-baseline` named volume for the current schema. Earlier local data remains in `postgres-data`; stopping the stack with `scripts/stop.sh` retains that volume. Schema migrations are managed in `src/main/resources/db/changelog`; add a new changeset for future changes rather than changing one already applied to a database.

## Checks and troubleshooting

- **Rule write returns 401:** check that the console or request uses the same key as the application. The console defaults to the bundled demo key.
- **Review returns 401:** supply the configured review key as a bearer token. The shared key does not verify the caller-supplied reviewer name.
- **Review returns 409:** the assessment is not pending or has already been resolved. Retrieve the current assessment before taking further action.
- **Transaction returns 409:** the external transaction ID belongs to different transaction details, or the transaction is seeded synthetic history without an original response snapshot. Use the stored generated ID to retrieve the current assessment if your client retained it.
- **Application fails at startup:** inspect `./scripts/logs.sh`; check PostgreSQL availability, credentials, Liquibase migration errors and schema validation messages.
- **Unexpected rule decision:** retrieve the assessment and inspect each evaluation and its snapshot. Check that the rule was active, all conditions matched, attribute names were correct and numeric attribute values were valid decimals.
- **Concurrent rule edits:** the version column detects overlapping updates. Reload the current rule before retrying a failed edit.

The test suite defaults to H2 in PostgreSQL compatibility mode. To exercise migrations and database behavior on PostgreSQL, set `TEST_DB_URL`, `TEST_DB_USERNAME` and `TEST_DB_PASSWORD` to a dedicated empty test database, then run `./gradlew test --rerun-tasks`. The tests write data to that database. For local Java development, use Java 21 and run `./gradlew test`; run `./gradlew spotlessCheck` to check Java formatting and `./gradlew jacocoTestReport` to generate a coverage report.

## Concurrent transaction stress test

Run `./gradlew stressTest` to start a separate application on a random local port and submit 200 synthetic transactions with 10 concurrent workers. Override the workload with, for example, `./gradlew stressTest -Dstress.requests=1000 -Dstress.concurrency=20`. Both values must be positive and concurrency cannot exceed the request count. The task is opt-in and is excluded from the normal `test` task.

The test reports failures, throughput, and p50, p95 and p99 HTTP latency; it fails if a request fails or does not return 201. No latency threshold is imposed. The default H2 database is useful for a repeatable smoke test, not production capacity estimates. For representative measurements, configure a dedicated PostgreSQL test database through `TEST_DB_URL`, `TEST_DB_USERNAME` and `TEST_DB_PASSWORD`, and use production-like hardware, data and rules. The test writes transactions and audit records to that database. Results include initial warm-up and are not a substitute for a sustained, independently generated load test.
