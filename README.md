# AMM Assessment API

A REST API for assessing organizational maturity in agentic AI tooling adoption, based on the [Agentic Maturity Model (AMM)](https://github.com/agentic-tooling/maturity-model).

Teams answer scored questions across structured dimensions, receive per-dimension and overall maturity scores, and track progression over time. Think CMMI or DORA metrics -- but for agentic AI adoption.

## Tech Stack

- **Language:** Kotlin 2.x
- **Framework:** Spring Boot 3.x (Spring Data JDBC, Spring Security)
- **Database:** PostgreSQL 16+
- **Migrations:** Flyway
- **Auth:** JWT (jjwt)
- **API Docs:** Springdoc OpenAPI (Swagger UI)
- **Rate Limiting:** Bucket4j
- **Build:** Gradle (Kotlin DSL)
- **Runtime:** Java 21

## Getting Started

### Prerequisites

- **PostgreSQL** -- you need an existing PostgreSQL instance (the database is not included in docker-compose)
- **Java 21** -- required for local development without Docker
- **Docker** -- optional, for running the app in a container

### Configuration

Copy the example environment file and fill in your values:

```bash
cp ./.env.example ./.env
```

Edit `./.env` with your database connection and a JWT secret:

```env
POSTGRES_USER=amm
POSTGRES_PASSWORD=changeme
SPRING_DATASOURCE_URL=jdbc:postgresql://your-db-host:5432/amm
JWT_SECRET=your-secret-key-must-be-at-least-256-bits-long-for-hmac-sha
```

Make sure the target database exists before starting the app. Flyway will run all migrations automatically on startup, including seed data that creates a default admin user and the AMM dimensions with questions.

## Running

### With Docker

```bash
docker compose up --build
```

### Locally

```bash
./gradlew bootRun
```

The app starts on the port defined by `SERVER_PORT` (default `8080`).

## API Overview

All endpoints are prefixed with `/api/v1`. Full documentation is available via Swagger UI at:

```
http://localhost:8080/swagger-ui.html
```

| Area            | Endpoints                                          |
|-----------------|-----------------------------------------------------|
| Auth            | `POST /auth/register`, `POST /auth/login`, `POST /auth/refresh` |
| Organizations   | CRUD at `/organizations`                            |
| Assessments     | Create, submit responses, complete, view scores     |
| Dimensions      | List/manage AMM dimensions and questions            |
| Progress        | Score trends across assessments per organization    |
| Health          | `GET /health`                                       |

## Authentication

The API uses stateless JWT authentication.

1. **Register** -- `POST /api/v1/auth/register` with email and password (public)
2. **Login** -- `POST /api/v1/auth/login` to receive an access token (public)
3. **Use token** -- include `Authorization: Bearer <token>` on subsequent requests

Roles:
- **ADMIN** -- manage dimensions, questions, and organizations
- **USER** -- create assessments, submit responses, view scores for their organizations

Access tokens expire after 1 hour. Use the refresh endpoint to obtain a new one.

## Maturity Levels

Scores use a 0-4 scale matching the AMM levels:

| Score | Level          |
|-------|----------------|
| 0     | Unaware        |
| 1     | Exploring       |
| 2     | Experimenting   |
| 3     | Adopting        |
| 4     | Optimizing      |

Dimension scores are calculated as weighted averages of question responses. The overall score is the average across all dimensions.

## Development

### Running Tests

```bash
./gradlew test
```

Integration tests use [Testcontainers](https://www.testcontainers.org/) to spin up a PostgreSQL instance automatically -- no manual database setup needed for tests.

### Project Structure

```
src/main/kotlin/com/agentictooling/amm/
  auth/           -- JWT authentication and user management
  organization/   -- Organization CRUD
  dimension/      -- AMM dimensions and questions
  assessment/     -- Assessments, responses, and scores
  scoring/        -- Scoring engine
  progress/       -- Score trend queries
  config/         -- Security, OpenAPI, rate limiting
  common/         -- Error handling
src/main/resources/
  db/migration/   -- Flyway SQL migrations
```
