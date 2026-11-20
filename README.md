# Store Management REST API

A Spring Boot REST API for managing a store's **products**, **categories** and **inventory**.
It is packaged as a Docker image and designed to run on **AWS EC2** with **Amazon RDS for PostgreSQL**.

---

## 1. Project Overview

| Module | What it does |
|---|---|
| Product management | CRUD for products, partial name search, category filter, unique SKUs |
| Category management | CRUD for categories with unique (case-insensitive) names |
| Inventory | Increase/decrease stock, availability check, never allows negative stock |
| Health monitoring | `/actuator/health` (includes database status) and `/actuator/info` |
| API docs | OpenAPI 3 spec + Swagger UI |

## 2. Technology Stack

| Area | Technology |
|---|---|
| Language | Java 17 bytecode (builds and runs on JDK 17 or 21) |
| Framework | Spring Boot 3.5 (Web, Data JPA, Validation, Actuator) |
| Database | PostgreSQL 16 (Amazon RDS in AWS), Flyway migrations |
| Build | Maven (wrapper included: `mvnw` / `mvnw.cmd`) |
| Docs | springdoc-openapi (Swagger UI) |
| Tests | JUnit 5, Mockito, Spring MockMvc, H2 (PostgreSQL mode), JaCoCo |
| Container | Docker multi-stage build, Docker Compose |
| CI / DevSecOps | GitHub Actions, CodeQL, Gitleaks, Trivy |

> **Java version:** the brief lists Java 21 in the stack but also asks for Java 17 builds and Java 17-compatible dependencies. The project compiles to Java 17 bytecode, which runs on both Java 17 and Java 21. To target 21 only, set `<java.version>21</java.version>` in `pom.xml` and change the two `17` image tags in the `Dockerfile` (and `java-version` in the workflow).

## 3. Architecture

```
            HTTP (JSON)
                │
┌───────────────▼───────────────┐
│ controller   REST endpoints,   │  @RestController, @Valid, OpenAPI annotations
│              request validation│
├───────────────────────────────┤
│ service      business rules    │  @Service, @Transactional (SKU uniqueness,
│                                │  stock rules, not-found handling)
├───────────────────────────────┤
│ repository   data access       │  Spring Data JPA interfaces
├───────────────────────────────┤
│ entity       JPA entities      │  Product, Category
└───────────────▲───────────────┘
                │ JDBC (HikariCP)
          PostgreSQL / RDS   ◄── schema managed by Flyway (db/migration)

dto/        request/response records + mappers (entities never leave the service layer)
exception/  domain exceptions + @RestControllerAdvice → consistent JSON errors
config/     OpenAPI configuration
```

Design notes:
- **Constructor injection** everywhere, with no field injection.
- **DTOs are separate from entities.** Java records are used for requests and responses.
- **Schema ownership:** Flyway creates and evolves the schema (`src/main/resources/db/migration`), and Hibernate runs with `ddl-auto: validate`, so it never changes the production schema.
- **Data integrity is enforced twice:** in the service layer, which gives friendly errors, and in the database, through UNIQUE constraints on SKU and category name and CHECK constraints `price > 0` and `quantity >= 0`.
- **Concurrency:** `Product` has an `@Version` column, so two simultaneous stock updates cannot silently overwrite each other. The loser gets `409 Conflict`.

### Project structure

```
store-management-api/
├── src/main/java/com/store/management/
│   ├── controller/   ProductController, CategoryController
│   ├── service/      ProductService, CategoryService
│   ├── repository/   ProductRepository, CategoryRepository
│   ├── entity/       Product, Category
│   ├── dto/          *Request, *Response, ApiErrorResponse, mappers
│   ├── exception/    GlobalExceptionHandler + domain exceptions
│   ├── config/       OpenApiConfig
│   └── StoreManagementApplication.java
├── src/main/resources/
│   ├── application.yml                 (prod defaults + "local" profile)
│   └── db/migration/V1__create_categories_and_products.sql
├── src/test/...                        unit, controller, repository, integration tests
├── .github/workflows/devsecops.yml
├── Dockerfile, .dockerignore, docker-compose.yml
├── .env.example, .trivyignore, .gitignore
├── mvnw, mvnw.cmd, .mvn/wrapper/
└── pom.xml
```

## 4. Prerequisites

- JDK 17 or 21 (`java -version`)
- Docker Desktop / Docker Engine with Compose v2 (`docker compose version`)
- Maven is **not** required. Use the included wrapper (`./mvnw` on Linux/macOS, `mvnw.cmd` on Windows).

## 5. Environment Variables

| Variable | Required | Default | Description |
|---|---|---|---|
| `DB_HOST` | yes | — (`localhost` in `local` profile) | PostgreSQL host / RDS endpoint |
| `DB_PORT` | no | `5432` | PostgreSQL port |
| `DB_NAME` | yes | — (`storedb` in `local` profile) | Database name |
| `DB_USERNAME` | yes | — | Database user |
| `DB_PASSWORD` | yes | — | Database password |
| `DB_SSL_MODE` | no | `prefer` (`disable` in `local`) | pgjdbc `sslmode`; use `require` (or `verify-full`) for RDS |
| `DB_POOL_SIZE` | no | `10` | HikariCP max pool size |
| `SERVER_PORT` | no | `8080` | HTTP port |
| `SWAGGER_ENABLED` | no | `true` | Set `false` to disable Swagger UI and `/v3/api-docs` |
| `SPRING_PROFILES_ACTIVE` | no | none | `local` for local development defaults |
| `JAVA_TOOL_OPTIONS` | no | set in image | JVM flags (memory, etc.) |

No credentials are stored in the code or config. For Docker Compose, copy `.env.example` to `.env` (git-ignored) and adjust it.

## 6. Local Setup

### Option A: everything in Docker (recommended)

```bash
cp .env.example .env            # Windows PowerShell: Copy-Item .env.example .env
docker compose up -d --build    # builds the API image, starts PostgreSQL + API
docker compose ps               # both should become "healthy"/"running"
docker compose logs -f app      # follow API logs
```

Then open:
- API: http://localhost:8080/api/products
- Swagger UI: http://localhost:8080/swagger-ui/index.html
- Health: http://localhost:8080/actuator/health

Stop it:
```bash
docker compose down        # keeps the database volume (data persists)
docker compose down -v     # also deletes the database volume
```

### Option B: run the API with Maven against a local PostgreSQL

```bash
docker compose up -d db                       # just the database

# Linux/macOS
export SPRING_PROFILES_ACTIVE=local DB_USERNAME=store_user DB_PASSWORD=local_dev_password
./mvnw spring-boot:run

# Windows PowerShell
$env:SPRING_PROFILES_ACTIVE="local"; $env:DB_USERNAME="store_user"; $env:DB_PASSWORD="local_dev_password"
.\mvnw.cmd spring-boot:run
```

(The username and password must match the ones the `db` container was created with. Those are the values in `.env`, or the Compose fallbacks shown above.)

## 7. Maven Commands

```bash
./mvnw clean verify          # compile + all tests + coverage report + jar
./mvnw test                  # tests only
./mvnw -DskipTests package   # jar only -> target/store-management-api.jar
java -jar target/store-management-api.jar   # run the jar (env vars required)
```

- Test reports: `target/surefire-reports/`
- Coverage report: `target/site/jacoco/index.html`

Tests need **no** database or Docker. They use H2 in PostgreSQL mode, run the real Flyway migrations, and use Hibernate schema validation.

| Test class | Type |
|---|---|
| `ProductServiceTest`, `CategoryServiceTest` | Service unit tests (Mockito) |
| `ProductControllerTest`, `CategoryControllerTest` | Controller tests (`@WebMvcTest` + MockMvc) |
| `ProductRepositoryTest`, `CategoryRepositoryTest` | Repository tests (`@DataJpaTest`) |
| `StoreApiIntegrationTest` | Full application integration test (`@SpringBootTest`) |

## 8. Docker Commands

```bash
docker build -t store-management-api:1.0.0 .

docker run -d --name store-api -p 8080:8080 \
  -e DB_HOST=<host> -e DB_PORT=5432 -e DB_NAME=storedb \
  -e DB_USERNAME=<user> -e DB_PASSWORD=<password> -e DB_SSL_MODE=require \
  store-management-api:1.0.0

docker ps                                   # STATUS shows (healthy) once DB is reachable
docker inspect --format '{{.State.Health.Status}}' store-api
docker logs -f store-api
```

Image details: a multi-stage build (Maven + JDK 17, then `eclipse-temurin:17-jre-alpine`). It runs as the non-root user `spring`, exposes port 8080, and has a `HEALTHCHECK` that calls `/actuator/health`.

## 9. API Endpoints

Base URL: `http://<host>:8080`. Full interactive docs: **`/swagger-ui/index.html`** (OpenAPI JSON at `/v3/api-docs`).

### Products

| Method | Path | Description | Success |
|---|---|---|---|
| GET | `/api/products` | List all products | 200 |
| GET | `/api/products?name=mouse` | Search by name (partial, case-insensitive) | 200 |
| GET | `/api/products?category=Electronics` | Filter by category (case-insensitive) | 200 |
| GET | `/api/products/{id}` | Get by ID | 200 |
| POST | `/api/products` | Create | 201 + `Location` |
| PUT | `/api/products/{id}` | Update | 200 |
| DELETE | `/api/products/{id}` | Delete | 204 |
| GET | `/api/products/{id}/stock?quantity=5` | Check available stock (`quantity` optional) | 200 |
| POST | `/api/products/{id}/stock/increase` | Increase stock | 200 |
| POST | `/api/products/{id}/stock/decrease` | Decrease stock (no negatives) | 200 |

### Categories

| Method | Path | Description | Success |
|---|---|---|---|
| GET | `/api/categories` | List all | 200 |
| GET | `/api/categories/{id}` | Get by ID | 200 |
| POST | `/api/categories` | Create | 201 + `Location` |
| PUT | `/api/categories/{id}` | Update | 200 |
| DELETE | `/api/categories/{id}` | Delete | 204 |

### Monitoring

| Method | Path | Description |
|---|---|---|
| GET | `/actuator/health` | Overall status + `db` component status |
| GET | `/actuator/info` | App name/version, build info, Java runtime |

All other actuator endpoints (`env`, `beans`, `configprops`, …) are **not** exposed.

### Examples

Create a product:
```bash
curl -X POST http://localhost:8080/api/products \
  -H "Content-Type: application/json" \
  -d '{"name":"Wireless Mouse","description":"2.4 GHz ergonomic mouse","sku":"MOUSE-WL-001",
       "category":"Electronics","price":24.99,"quantity":50}'
```
```json
{
  "id": 1, "name": "Wireless Mouse", "description": "2.4 GHz ergonomic mouse",
  "sku": "MOUSE-WL-001", "category": "Electronics", "price": 24.99, "quantity": 50,
  "createdAt": "2026-01-15T10:15:30Z", "updatedAt": "2026-01-15T10:15:30Z"
}
```

Decrease stock:
```bash
curl -X POST http://localhost:8080/api/products/1/stock/decrease \
  -H "Content-Type: application/json" -d '{"quantity":5}'
```

Check stock:
```bash
curl "http://localhost:8080/api/products/1/stock?quantity=100"
```
```json
{ "productId": 1, "name": "Wireless Mouse", "sku": "MOUSE-WL-001",
  "availableQuantity": 45, "requestedQuantity": 100, "inStock": true, "sufficient": false }
```

Create a category:
```bash
curl -X POST http://localhost:8080/api/categories \
  -H "Content-Type: application/json" -d '{"name":"Electronics","description":"Gadgets"}'
```

Health:
```bash
curl http://localhost:8080/actuator/health
```
```json
{ "status": "UP", "components": { "db": { "status": "UP" }, "ping": { "status": "UP" } } }
```

### Error format

Every error uses the same structure:
```json
{
  "timestamp": "2026-01-15T10:15:30Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/products",
  "fieldErrors": { "price": "Price must be greater than 0", "name": "Name is required" }
}
```

| Status | When |
|---|---|
| 400 | Validation failure, malformed JSON, wrong parameter type |
| 404 | Product/category/route not found |
| 405 / 415 | Wrong HTTP method / content type |
| 409 | Duplicate SKU or category name, insufficient stock, concurrent modification |
| 500 | Unexpected error (details are logged, never returned) |

## 10. CI / DevSecOps Pipeline

`.github/workflows/devsecops.yml` runs on pushes to `main`/`develop`, on pull requests to `main`, and on manual dispatch.

| Job | Purpose |
|---|---|
| Build & Test | `mvn verify` on JDK 17, uploads test/coverage reports and the jar |
| Secret Scan | Gitleaks over the full git history |
| SAST | CodeQL (`security-and-quality` queries) |
| Dependency Scan | Trivy filesystem scan (dependencies, secrets, misconfigurations). Fails on fixable HIGH/CRITICAL findings |
| Docker Build & Image Scan | Builds the image and scans it with Trivy. Fails on fixable HIGH/CRITICAL findings |
| Publish Image (optional) | On `main`, pushes to Docker Hub if the repo variable `DOCKERHUB_USERNAME` and secret `DOCKERHUB_TOKEN` exist |

Notes:
- Push this `store-management-api` folder as the **root** of the GitHub repository so that the workflow is found.
- CodeQL is free for public repositories. Private repositories need GitHub Advanced Security.
- `.trivyignore` lists accepted risks, each with a reason. Two `spring-webmvc` CVEs are fixed only in Spring Framework 7 / Spring Boot 4, and the vulnerable features (`XsltView`, view-based SSE) are not used. Dependency patch versions are pinned in `pom.xml` (`tomcat.version`, `postgresql.version`, `jackson-bom.version`). Revisit both when upgrading Spring Boot.

## 11. AWS Deployment Considerations

**Target architecture:** Internet → (optional ALB) → EC2 (Docker, port 8080) → RDS PostgreSQL in private subnets.

1. **RDS PostgreSQL**
   - Engine PostgreSQL 16, in a **private** DB subnet group, with *Public access = No*.
   - Create the database (e.g. `storedb`) and a dedicated application user.
   - The schema is created automatically by Flyway on the first application start.
2. **Security groups (least privilege)**
   - EC2 SG: inbound `8080` (or `80`/`443` behind an ALB) from your IP / the ALB SG, and `22` only from your IP (or use SSM Session Manager instead of SSH).
   - RDS SG: inbound `5432` **only from the EC2 security group**, not from `0.0.0.0/0`.
3. **EC2 host** (Amazon Linux 2023 example)
   ```bash
   sudo dnf install -y docker git
   sudo systemctl enable --now docker
   sudo usermod -aG docker ec2-user   # re-login afterwards
   ```
   Then either build on the instance (`git clone … && docker build -t store-management-api .`) or `docker pull` the image published by the pipeline.
4. **Run the container**
   ```bash
   docker run -d --name store-api --restart unless-stopped -p 8080:8080 \
     -e DB_HOST=<rds-endpoint>.rds.amazonaws.com -e DB_PORT=5432 -e DB_NAME=storedb \
     -e DB_USERNAME=<app_user> -e DB_PASSWORD='<password>' -e DB_SSL_MODE=require \
     store-management-api:latest
   curl http://localhost:8080/actuator/health
   ```
5. **Secrets**: never commit credentials or put them in the image. Prefer **AWS Secrets Manager** or **SSM Parameter Store (SecureString)**, read by an **EC2 IAM instance role**, and inject them as environment variables at start-up. Never store AWS access keys on the instance.
6. **TLS to the database**: use `DB_SSL_MODE=require` with RDS. For full verification, use `verify-full` with the RDS CA bundle.
7. **Health checks**: point an ALB target group health check at `/actuator/health` (expects HTTP 200). The container's own `HEALTHCHECK` also reports `unhealthy` if the database is unreachable.
8. **Hardening**: set `SWAGGER_ENABLED=false` in production if the docs should not be public, keep the instance patched, and use CloudWatch for logs and metrics (for example with the `awslogs` Docker log driver).
9. **Cost**: `t3.micro`/`t4g.micro` EC2 and `db.t3.micro`/`db.t4g.micro` RDS are enough for this assignment. Stop or delete the resources when finished.

