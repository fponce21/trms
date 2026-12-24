# trms

Tuition Reimbursement Management System: a REST API where employees submit reimbursement
requests for courses and certifications, and managers review them.

Front end: [trms-front](https://github.com/fponce21/trms-front) (React).

## Stack

| | |
|---|---|
| Language | Java 25 (LTS) |
| Framework | Spring Boot 4.2 (Web MVC, Data JPA, Security, Validation) |
| Database | PostgreSQL 18, schema managed by Flyway |
| Secrets | AWS Secrets Manager (AWS SDK for Java v2) |
| Local dev | Docker Compose: Postgres + [Moto](https://github.com/getmoto/moto) as a local AWS emulator |
| Tests | JUnit 5, Mockito, MockMvc, `@DataJpaTest` against the real Postgres |

## How it is put together

```
client ──HTTP Basic──> Spring Security ──> Controller ──> Service ──> Repository ──> PostgreSQL
                            │                  │            │
                     @PreAuthorize roles   DTOs (records)  visibility rule + paging
                                               │
                           GlobalExceptionHandler: every error as Problem Details
startup:  SecretsManagerEnvironmentPostProcessor ──> AWS Secrets Manager (trms/db)
          Flyway ──> runs new db/migration/V*.sql files, then Hibernate validates the entities
```

- **No credentials in the repo.** At startup, before any bean is created, an
  `EnvironmentPostProcessor` reads the database username and password from the
  Secrets Manager secret `trms/db`. It retries 3 times with exponential backoff
  (1s, 2s) and then fails fast: the app refuses to start without its secret.
- **Same code in every environment, only config changes.** Locally,
  `TRMS_SECRETS_ENDPOINT` points the SDK at the emulator. In AWS it is left unset,
  so the SDK talks to the real service and takes credentials from the workload's
  IAM role through the default credential chain. No long-lived keys anywhere.
- **The client can't set what the server should decide.**
  - Register takes `username`, `password`, `email`. The role is always `EMPLOYEE`.
  - The response is a `UserResponse` DTO with no password field, so the hash can't leak.
  - A reimbursement request takes only `amount` and `description`. The owner comes from
    the authenticated principal and the status always starts as `PENDING`.
- **Who sees what is decided in the query.** Employees get only their own requests,
  managers get everyone's. Pages are sorted newest first on the server, and `size` is
  capped at 100 so no client can ask for the whole table.
- **Money is exact.** `BigDecimal` in Java, `NUMERIC(12,2)` in Postgres. Never `double`,
  where `0.1 + 0.2 != 0.3`.
- **The database protects itself.** CHECK constraints allow only known statuses and roles,
  even if a bug or a manual SQL update tries otherwise.
- **No N+1 queries.** The repository loads each request's user in the same SQL with
  `@EntityGraph`. A repository test checks that one page is at most 2 statements.
- **One error format, nothing leaked.** Every error is RFC 9457 Problem Details
  (`application/problem+json`). Exception messages are logged, never sent. A 500 returns
  an `errorId` that matches the log line.

## Run it locally

Prerequisites: JDK 25, Docker Desktop. Maven is not needed (`mvnw` wrapper).

```powershell
# 1. one-time: create your local env file and set a database password in it
Copy-Item .env.example .env
notepad .env

# 2. start Postgres and the local AWS emulator
docker compose up -d

# 3. store the DB credentials as the trms/db secret (re-run after every emulator restart)
.\scripts\create-local-secret.ps1

# 4. point the app at the emulator (fake keys; the emulator accepts any)
$env:TRMS_SECRETS_ENDPOINT="http://localhost:4566"; $env:AWS_REGION="us-west-2"; $env:AWS_ACCESS_KEY_ID="test"; $env:AWS_SECRET_ACCESS_KEY="test"

# 5. test and run
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run

# when done
docker compose stop
```

The schema comes from Flyway migrations in `src/main/resources/db/migration/`. On startup
Flyway runs any `V<n>__*.sql` file it hasn't run yet and records it in
`flyway_schema_history`. Never edit a migration that has run: add a new one. A database
created before Flyway is baselined at V1 automatically.

Self-registration only creates employees. To try the manager view locally, promote a
user in the database (what an admin would do):

```powershell
docker compose exec postgres psql -U postgres -d trms -c "update users set role='MANAGER' where username='<name>'"
```

### Configuration

| Property | Env var | Default | Notes |
|---|---|---|---|
| `spring.datasource.url` | `DB_URL` | `jdbc:postgresql://localhost:5432/trms` | |
| `trms.secrets.db-secret-id` | `TRMS_DB_SECRET_ID` | `trms/db` | JSON with `username` and `password` |
| `trms.secrets.region` | `AWS_REGION` | `us-west-2` | |
| `trms.secrets.endpoint` | `TRMS_SECRETS_ENDPOINT` | empty | Set only for a local emulator |
| `trms.secrets.enabled` | `TRMS_SECRETS_ENABLED` | `true` | `false` skips the loader |

## API

All endpoints except `/login/register` use HTTP Basic authentication.

| Method | Path | Who | Body / params | Returns |
|---|---|---|---|---|
| `POST` | `/login/register` | anyone | `{"username","password","email"}` | `201` user |
| `GET` | `/login` | logged in | | `200` user: `{"id","username","email","role"}` |
| `POST` | `/reimbursements` | `EMPLOYEE` | `{"amount","description"}` | `201` request |
| `GET` | `/reimbursements` | `EMPLOYEE`, `MANAGER` | `?page=0&size=20` (size 1 to 100) | `200` page of requests |

A request: `{"id","userId","username","amount","description","status","createdAt"}`.
A page: `{"content":[...],"page","size","totalElements","totalPages"}`.

Errors are Problem Details:

| Status | When | Extra fields |
|---|---|---|
| `400` | invalid body or parameter | `errors`: field to message |
| `401` | missing or wrong credentials | |
| `403` | logged in, wrong role | |
| `404` | something asked for doesn't exist | |
| `409` | duplicate username or email | |
| `500` | anything unexpected (message hidden) | `errorId`, matches the server log |

```json
{"title":"Validation failed","status":400,
 "detail":"One or more fields are invalid.","errors":{"amount":"must be greater than 0"}}
```

## Roadmap

1. ~~Safety: secrets out of the repo, response DTOs, owner from principal, forced `PENDING`.~~
2. ~~API and data: `BigDecimal` for money, status enum, `createdAt`, indexes, paging,
   fetch join for the N+1 query, a single `@RestControllerAdvice`, Flyway migrations,
   repository tests.~~
3. Reliability: manager decision endpoint with allowed status transitions,
   optimistic locking (`@Version`), `Idempotency-Key`, audit table, outbox events.
4. Operability: Actuator health checks, profiles, Dockerfile.
