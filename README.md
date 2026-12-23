# trms

Tuition Reimbursement Management System: a REST API where employees submit reimbursement
requests for courses and certifications, and managers review them.

Front end: [trms-front](https://github.com/fponce21/trms-front) (Angular).

## Stack

| | |
|---|---|
| Language | Java 25 (LTS) |
| Framework | Spring Boot 4.2 (Web MVC, Data JPA, Security, Validation) |
| Database | PostgreSQL 18 |
| Secrets | AWS Secrets Manager (AWS SDK for Java v2) |
| Local dev | Docker Compose: Postgres + [Moto](https://github.com/getmoto/moto) as a local AWS emulator |
| Tests | JUnit 5, Mockito, MockMvc |

## How it is put together

```
client ──HTTP Basic──> Spring Security ──> Controller ──> Service ──> JPA ──> PostgreSQL
                                              │
                                       request/response DTOs
startup:  SecretsManagerEnvironmentPostProcessor ──> AWS Secrets Manager (trms/db)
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

The database schema is created from `src/main/resources/db/migration/schema.sql` the
first time the Postgres volume is created.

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

| Method | Path | Body | Returns |
|---|---|---|---|
| `POST` | `/login/register` | `{"username","password","email"}` | `201` `{"id","username","email","role"}` |
| `GET` | `/login` | | `200` `Logged in as: <username>` |
| `POST` | `/reimbursements` | `{"amount","description"}` | `201` `{"id","userId","amount","description","status":"PENDING"}` |
| `GET` | `/reimbursements` | | `200` list of requests |

Validation errors return `400` with a field-to-message map. A duplicate username or
email returns `409`.

## Roadmap

1. ~~Safety: secrets out of the repo, response DTOs, owner from principal, forced `PENDING`.~~
2. API and data: `BigDecimal` for money, status enum, `createdAt`, indexes, paging,
   fetch join for the N+1 query, a single `@RestControllerAdvice`.
3. Reliability: manager decision endpoint with allowed status transitions,
   optimistic locking (`@Version`), `Idempotency-Key`, audit table, outbox events.
4. Operability: Actuator health checks, profiles, Dockerfile, Flyway migrations,
   repository tests.
