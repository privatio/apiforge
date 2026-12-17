# APIForge

A web platform for testing APIs, inspired by Postman: organise requests in collections, run them one by one or as a group, watch the results arrive live, and archive execution reports with a partner "audit" service.

Cloud-native microservices with **Spring Boot 3** (Java 17), using three communication styles, each where it fits best: **REST**, **gRPC** and **SOAP**. The whole stack starts with Docker Compose.

![Architecture](docs/architecture.png)

## Services

| Service | Tech | Protocol | Port(s) | Database | Role |
|---|---|---|---|---|---|
| `frontend-service` | React + Vite, served by Nginx | HTTP | 3000 | none | Web UI. Talks to the gateway only |
| `api-gateway` | Spring Cloud Gateway | REST | 8080 | none | Single entry point, routing, CORS |
| `workspace-service` | Spring Web, JPA, Flyway | REST (server), gRPC + SOAP (clients) | 8081 | PostgreSQL | Collections, requests, environments, runs, report submission |
| `runner-service` | Spring Boot + grpc-java | gRPC (server) | 9090 (gRPC), 8082 (Actuator) | PostgreSQL | Executes REST/SOAP requests against target APIs |
| `report-service` | Spring Web Services, JAXB | SOAP (server) | 8083 | PostgreSQL | Archives and serves execution reports |
| `sandbox` | Node.js | REST + SOAP | 8084 | none | Local target API for demos, no Internet needed |

Each business service owns its database and never reads another service's data: they only talk through their contracts.

### Why these protocols
- **REST (browser, Gateway, Workspace)**: simple, cacheable, documented with OpenAPI; the natural fit for a web UI.
- **gRPC (Workspace, Runner)**: internal, typed contract (`.proto`), and **server streaming** lets the Runner push each result as soon as it exists, which feeds the live results view.
- **SOAP (Workspace, Report)**: stands for a partner (audit / quality) system that imposes a formal contract. It is **contract-first**: the XSD comes first and the Java classes and the WSDL are generated from it. Faults are typed.
- **SSE (Workspace, browser)**: one-way, simple, automatic reconnection. Enough to relay results, no need for WebSockets.

## Prerequisites
- Docker with Docker Compose v2. Nothing else is needed to run the application.
- To run the tests outside Docker: JDK 17 and Maven 3.9+.
- Optional for manual tests: `curl`, `jq`, [`grpcurl`](https://github.com/fullstorydev/grpcurl), Postman.

## Quick start
```bash
cp .env.example .env          # local development values; .env is git-ignored
docker compose up --build
```
Wait until the services are healthy (about a minute the first time), then open:

| What | URL |
|---|---|
| Web application | http://localhost:3000 |
| API Gateway | http://localhost:8080 |
| Swagger UI (via the gateway) | http://localhost:8080/swagger-ui.html |
| Report Service WSDL | http://localhost:8083/ws/reports.wsdl |
| Health of any Java service | `http://localhost:<port>/actuator/health` |

Stop with `docker compose down` (add `-v` to also delete the databases).

### Using the application
1. **Environments** tab: create an environment with a variable `target` = `http://sandbox:8084`, and select it in the top bar.
2. **Collections** tab: create a collection and add requests. Use `{{target}}/health`, `{{target}}/api/users`, `{{target}}/status/404`, and so on.
3. Click **Run** on a request, or **Run collection**: results appear one by one.
4. **Reports** tab: each run produces a report with its submission status (`PENDING`, `SUBMITTED`).

Sandbox endpoints: `/health`, `/api/users`, `/api/users/{id}`, `POST /api/users`, `/status/{code}`, `/delay/{ms}`, `/bytes/{n}`, `/echo`, `/redirect`, and `POST /soap` (SOAP).

## Execution flow
1. The frontend asks the Gateway to run a collection; the Gateway forwards to Workspace.
2. Workspace loads the requests, **resolves the `{{variables}}`** of the selected environment, saves a run and answers **202** immediately.
3. In the background, Workspace calls `RunCollection` (gRPC server streaming) on Runner. Runner executes the requests, stores each result in its own database and streams it back.
4. Workspace relays every result to the browser through **SSE** (`result` events), then sends `completed`.
5. Workspace prepares a summary report, stores it as `PENDING` in its own database, and submits it to Report Service (`SubmitReport`, SOAP). On success it becomes `SUBMITTED`.
6. When a user opens an archived report, Workspace reads it from Report Service (`GetReport`). Reports are never fetched automatically after a submission.

Results reach the user **before and independently of** the report submission.

## Resilience
| Mechanism | Where | Detail |
|---|---|---|
| gRPC deadline | Workspace → Runner | Explicit, `GRPC_DEADLINE_MS` (default 30 s), set on every call |
| HTTP timeouts | Runner → targets | Default `RUNNER_HTTP_TIMEOUT_MS` (10 s), per-request `timeoutMs`, capped at 60 s |
| SOAP timeouts | Workspace → Report | Connect `SOAP_CONNECT_TIMEOUT_MS` (2 s), read `SOAP_TIMEOUT_MS` (5 s) |
| Retry with backoff | SOAP call (Resilience4j) | 3 attempts, 500 ms then doubling |
| Circuit breaker | SOAP call (Resilience4j) | Opens at 50% failures over 5 calls; stays open 20 s, then half-open |
| Fallback | SOAP call | Keeps the report `PENDING` instead of failing the run |
| Periodic resubmission | Workspace | A scheduled job (`REPORT_RETRY_INTERVAL_MS`, 10 s in `.env.example`) retries every `PENDING` report |

Business refusals (`InvalidReportPayload`) are **not** retried and do not trip the circuit breaker; the report is marked `REJECTED`. A `DuplicateReport` fault counts as success (already archived, for example when a response was lost). Circuit breaker state is visible at `http://localhost:8081/actuator/circuitbreakers`.

### Demonstration scenario
```bash
./scripts/resilience-demo.sh
```
It automates: stop `report-service`, run a collection, check that the results are still available, check that the report is `PENDING`, restart `report-service`, and wait for the report to become `SUBMITTED`. To do it by hand: `docker compose stop report-service`, run a collection from the UI, look at the **Reports** tab (the list refreshes every 4 s), then `docker compose start report-service`.

## Security
- **SSRF protection in Runner.** Only `http`/`https` are allowed. Hosts that resolve to loopback, private (10/8, 172.16/12, 192.168/16), link-local (including the cloud metadata address 169.254.169.254), CGNAT, multicast or IPv6 unique-local addresses are refused with status `BLOCKED`. Redirects are never followed. The hosts in `RUNNER_ALLOWED_HOSTS` (the `sandbox`) are the only exception.
- **Input validation** with Jakarta Validation on the REST API, strict validation in the gRPC and SOAP services, one uniform error body (`@RestControllerAdvice`).
- **No secret in Git**: configuration comes from environment variables and an untracked `.env`. The services run as non-root users.
- **CORS** is handled by the Gateway only.

## Contracts
| File | Description |
|---|---|
| `contracts/openapi.yaml` | REST API of Workspace |
| `contracts/runner.proto` | gRPC API of Runner, package `runner.v1` (RunRequest unary, RunCollection server streaming) |
| `contracts/report.xsd` | SOAP data contract (source of truth) |
| `contracts/report.wsdl` | Reference copy of the WSDL (the live one is generated from the XSD at `/ws/reports.wsdl`) |

The `.proto` and `.xsd` are copied into the services that use them (`runner-service`, `workspace-service`, `report-service`); `contracts/` is the reference copy and all copies must stay identical.

gRPC errors: `INVALID_ARGUMENT` for a malformed request. Problems on the target side (timeout, connection refused, blocked destination) are returned as **results** (`TIMEOUT`, `FAILED`, `BLOCKED`) rather than as gRPC errors, because a failing target is a normal outcome of a test. SOAP faults: `ExecutionNotFound`, `InvalidReportPayload`, `DuplicateReport`.

## Tests
```bash
./scripts/test-all.sh              # all Java services
cd workspace-service && mvn test   # a single service
```
| Style | Approach | Where |
|---|---|---|
| REST | Spring Boot Test + MockMvc | `CollectionApiIT`, `RunFlowIT` (Workspace) |
| gRPC | In-process gRPC server | `RunnerGrpcServiceTest` (Runner) |
| SOAP | `MockWebServiceClient` | `ReportEndpointIT` (Report) |
| Gateway | WebTestClient + fake Workspace | `GatewayRoutingIT` |
| Resilience | Retry, circuit breaker, fallback, PENDING resubmission | `ResilientReportGatewayIT`, `ReportSubmissionServiceIT` |
| Unit | Variable resolution, statistics, report status, SSRF guard, request executor, report validation | `VariableResolverTest`, `RunStatisticsTest`, `SsrfGuardTest`, `RequestExecutorTest`, `ReportArchiveServiceTest` |

The integration tests use H2 in PostgreSQL mode, so they need no Docker. Running them against real PostgreSQL with Testcontainers is a possible improvement.

### Manual tests
| Tool | File | Covers |
|---|---|---|
| Postman | `postman/APIForge-collection.json` | Collections, requests (REST, SOAP, errors, timeout, SSRF), environments, runs, reports, with assertions. Run the folders in order |
| curl | `scripts/demo.sh` | Full flow through the gateway, with live SSE results |
| grpcurl | `scripts/grpc.sh` | Runner gRPC API directly: unary, streaming, timeout, `BLOCKED`, `INVALID_ARGUMENT` |
| curl (SOAP) | `scripts/soap.sh` | Report Service operations and the three SOAP faults |
| docker compose | `scripts/resilience-demo.sh` | Report Service down, `PENDING`, then `SUBMITTED` |

## Configuration
Everything is externalised; see `.env.example` for the full list and comments. Main variables:

| Variable | Default | Purpose |
|---|---|---|
| `*_DB_NAME`, `*_DB_USER`, `*_DB_PASSWORD` | see `.env.example` | One PostgreSQL per service |
| `GRPC_DEADLINE_MS` | 30000 | gRPC deadline, Workspace → Runner |
| `RUNNER_HTTP_TIMEOUT_MS` | 10000 | Default timeout of calls to target APIs |
| `SOAP_CONNECT_TIMEOUT_MS`, `SOAP_TIMEOUT_MS` | 2000, 5000 | SOAP timeouts |
| `REPORT_RETRY_INTERVAL_MS` | 10000 | Resubmission period for `PENDING` reports |
| `RUNNER_ALLOWED_HOSTS` | sandbox | Hosts exempt from the SSRF check |
| `CORS_ALLOWED_ORIGINS` | http://localhost:3000 | Origins accepted by the Gateway |
| `VITE_API_BASE_URL` | http://localhost:8080 | Gateway URL as seen by the **browser**, baked into the frontend at build time |

Logs go to standard output (`docker compose logs -f <service>`).

## Repository layout
```
apiforge/
├── docker-compose.yml  .env.example  .gitignore  README.md
├── frontend-service/   React + Vite + Nginx
├── api-gateway/        Spring Cloud Gateway
├── workspace-service/  REST API, gRPC client, SOAP client, Resilience4j, SSE
├── runner-service/     gRPC server, request executor, SSRF guard
├── report-service/     SOAP server (contract-first)
├── sandbox/            demo target API
├── contracts/          openapi.yaml, runner.proto, report.xsd, report.wsdl
├── postman/            APIForge-collection.json
├── scripts/            curl, grpcurl, SOAP and resilience scripts, test runner
└── docs/               architecture diagram
```

## Known limits and possible improvements
- **No authentication.** JWT on the Gateway is the natural next step (the Gateway is already the single entry point).
- **Live results are held in memory** by Workspace (history kept 30 minutes after a run, so late or reconnecting clients still see everything). Workspace therefore runs as a single instance, and a run interrupted by a Workspace restart stays `RUNNING`. Reading past results back through the API is not implemented: they are stored in the Runner database but only streamed live.
- **Runs execute requests sequentially**; there is no parallel mode and no cancel button.
- **Runner keeps a bounded body preview** (2000 characters, 1 MB read limit), not full responses.
- **SSRF residual risk**: the host name is resolved by the guard and again by the HTTP client, so DNS rebinding is theoretically possible; pinning the resolved address would close it.
- **Report resubmission** has no maximum number of attempts; `REJECTED` reports are never retried.
- Possible extensions from the specification's bonus list: JWT, Testcontainers, GitHub Actions, event-based messaging, distributed tracing, contract tests, Kubernetes.
