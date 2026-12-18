# AGENTS.md

This file guides future Codex and AI coding agents working on `react-bff-gateway`.

## Project Purpose

`react-bff-gateway` is a Java 21 Spring Boot Backend for Frontend for a React dashboard. It exposes one stable `/api/dashboard` endpoint, validates JWTs, aggregates user and product downstream services with `WebClient`, applies Resilience4j circuit-breaker fallbacks, documents the API contract with OpenAPI 3, and publishes generated documentation through GitHub Pages.

The repository is a portfolio project. Keep it credible, small, production-minded, and honest.

## Architecture

The BFF is one deployable Spring Boot WebFlux application.

Package boundaries:

- `api`: HTTP controllers only.
- `config`: Spring configuration, typed configuration properties, security, and WebClient beans.
- `dto`: immutable request/response and downstream mapping records.
- `error`: structured API errors and exception handling.
- `gateway`: downstream HTTP clients and resilience boundary.
- `service`: application orchestration for dashboard aggregation.

Do not split the project into fake microservices. The downstream user and product services are mocked only for local Docker runtime and HTTP-boundary tests.

## Coding Standards

- Use Java 21 language features where they make the code simpler.
- Prefer Java records for DTOs.
- Keep public classes and important public methods documented with useful English Javadoc.
- Keep comments sparse and useful. Do not write comments that repeat method names.
- Keep configuration externalized through `application.yml`.
- Preserve the deny-by-default security posture.
- Do not add Lombok.
- Do not add MapStruct unless mapping complexity clearly justifies generated mapper code.
- Do not add frameworks or abstractions just to make the project look larger.
- Remove dead code, unused methods, unused imports, and obsolete configuration when found.

## Security Expectations

- `/api/**` must require authentication.
- `/actuator/health` and `/actuator/health/**` must remain public.
- All other routes must be denied by default.
- OpenAPI JSON/YAML and Swagger UI must stay disabled by default and enabled intentionally for local/docs generation.
- Authentication and authorization failures must return structured JSON `ApiError` bodies.
- Register JSON security handlers on both exception handling and the OAuth2 resource server. Preserve Bearer challenges and test real malformed, expired, incorrectly signed, wrong-issuer, and wrong-audience tokens through the filter chain.
- JWT decoder precedence is JWK set URI, issuer URI, then local HMAC secret.
- The base profile must not embed a signing secret; development defaults belong only in the `local` profile.
- Tests must not require a real identity provider.
- Do not weaken security defaults without a clear reason and updated tests.

## Resilience Expectations

- Dashboard downstream calls must remain behind Resilience4j circuit breakers.
- User service failures should return a safe placeholder profile.
- Product service failures should return an empty recommendation list.
- The frontend response shape must remain stable when downstreams fail.

## Testing Expectations

Use meaningful tests only. Current test tools include JUnit Jupiter, Spring Boot Test, WebTestClient, Reactor Test, MockWebServer, Spring Security Test, ArchUnit, and Enterprise Architecture Rules. Tests using `mockJwt()` must use a context-bound WebTestClient (`MOCK` web environment); live-server tests use real HTTP and signed tokens instead.

Tests should cover:

- authenticated dashboard access
- unauthenticated dashboard rejection
- public health endpoint access
- denied-by-default behavior
- dashboard aggregation
- user and product client success
- downstream failure and fallback behavior
- circuit breaker open-state behavior
- DTO serialization/deserialization
- structured error responses
- package boundaries
- OpenAPI JSON/YAML generation and Bearer JWT security metadata
- local Swagger UI availability when documentation is enabled

Do not add superficial tests just to raise coverage. Do not add Arquillian. Do not add Testcontainers unless a real external runtime dependency is introduced.

Run the architecture checks with `./mvnw -B -ntp -Dtest=ArchitectureTest test`. Keep the import scoped to production classes under `com.dani.bff`.

- Enterprise Architecture Rules (`io.github.danielemasone:enterprise-architecture-rules:1.0.0`) is a test dependency. It limits internal API destinations to `api`, `config`, `dto`, `error`, and `service` under `com.dani.bff`, and forbids direct dependencies from `..service..` or `..gateway..` to `..api..`. The latter selector includes referenced types outside the application. Each required selector must independently match an explicitly imported production class.
- Native ArchUnit keeps the external API allowlist, limits same-package API dependencies to the approved internal destinations, and requires DTO classes to be records. Preserve the generic `..api..`, `..service..`, `..gateway..`, and `..dto..` selectors when changing the rules.
- Review updates manually against Java 21 and the effective ArchUnit version (currently 1.5.1). Static bytecode checks cover direct references and cannot establish runtime wiring or reflective lookups by name. See the [versioned library guide](https://github.com/DanieleMasone/enterprise-architecture-rules/blob/v1.0.0/docs/user-guide.md#internal-allowlists-and-the-bff).

## Coverage and Javadoc

JaCoCo runs during `mvn verify` and writes HTML under `target/site/jacoco`.

Javadoc is generated with:

```bash
./mvnw javadoc:javadoc
```

It writes HTML under `target/site/apidocs`.

Never commit generated coverage or Javadoc output.

## OpenAPI and API Documentation

Springdoc OpenAPI support is provided by `springdoc-openapi-starter-webflux-ui`.

Expectations:

- Keep the documented API surface limited to real BFF endpoints.
- Do not invent endpoints to make the API reference look larger.
- Keep `GET /api/dashboard` documented with summary, description, response examples, structured error examples, and Bearer JWT security.
- Keep `ApiError` and public response DTO schemas useful and aligned with serialization reality.
- Use `springdoc.api-docs.enabled` for OpenAPI JSON/YAML generation.
- Use `springdoc.swagger-ui.enabled` for the standard Springdoc Swagger UI.
- Do not enable docs publicly by default in production-oriented configuration.
- Generated `openapi.json` and `openapi.yaml` belong under `target/openapi` or the CI Pages artifact, not in source control.

Swagger UI is a local development aid at `/swagger-ui.html` when documentation is enabled. It must be provided by Springdoc dependency/configuration, not by a custom committed HTML page. CI may publish generated static Swagger UI output under `target/pages/swagger-ui`, but that output must be assembled from the running Springdoc UI assets and generated OpenAPI spec, not committed as source. Keep the Pages-hosted UI read-only because GitHub Pages cannot host the BFF runtime; interactive requests belong in the local UI.

## Mapping Strategy

MapStruct is intentionally not part of the current project. The existing downstream-to-frontend mappings are small Java record methods with simple defaulting rules. Do not add MapStruct to replace one-line constructors or make the repository look more enterprise-oriented. If mapping complexity becomes real, add it with tests, Maven annotation processing, generated sources under `target/generated-sources`, and updated README/AGENTS guidance.

## CI/CD Expectations

GitHub Actions workflow: `.github/workflows/ci.yml`.

The workflow must:

- run on pushes to `main`
- run on pull requests
- set up Java 21
- cache Maven dependencies
- run `mvn verify` as the main Maven lifecycle check for validation, tests, packaging, JaCoCo reports, and coverage gates
- generate Javadoc after `verify`
- export OpenAPI JSON/YAML from the running BFF
- assemble GitHub Pages content with `scripts/build-pages.ps1`
- validate Pages links with `scripts/validate-pages-links.ps1`
- upload test reports on failure
- upload JaCoCo, Javadoc, and OpenAPI artifacts
- deploy GitHub Pages only from successful pushes to `main`
- use current official GitHub Pages actions

Keep the workflow simple: one build job for Maven checks and artifact preparation, plus one deploy job for GitHub Pages. Prefer Maven lifecycle behavior over duplicated shell steps, avoid matrix builds unless a real compatibility requirement appears, and do not add Docker image publishing or Compose runtime tests to CI without a clear reason. Keep the build job at repository read access and scope `contents: read`, `pages: write`, and `id-token: write` to the Pages deploy job.

When updating CI, re-check the official action documentation and keep major versions current instead of copying old examples.

Keep checkout credentials ephemeral (`persist-credentials: false`). The build uses the working tree and does not run authenticated Git commands after checkout. Review workflow runs in the repository's Actions tab. Repository-level security settings and rulesets are owner-managed. Read-only dependency vulnerability alerts are compatible with manual dependency maintenance. Automatic security-update and version-update pull requests must stay disabled.

Before changing Pages or Actions behavior, check current official GitHub documentation and avoid deprecated actions or warning-prone syntax.

Keep CodeQL advanced setup in `.github/workflows/codeql.yml` independent of Maven and Pages. Use the standard queries and separate Java and Actions analyses. Java uses `build-mode: none` because the application has no complex generated implementations to extract from a build. Revisit this choice if generation is introduced or extraction diagnostics show missing coverage. Keep checkout credentials non-persistent and scope `contents: read` and `security-events: write` to the analysis job. Use pushes and pull requests targeting `main` plus manual dispatch. Do not add scheduled scans or enable default setup alongside this workflow.

Before initializing Java CodeQL on Linux, make `mvnw` executable. The no-build extractor invokes the wrapper to resolve the Maven dependency classpath without compiling the application.

## GitHub Pages Flow

The only manually maintained landing page is `.github/pages/index.html`.

CI runs `scripts/build-pages.ps1` to assemble generated Javadoc under `target/pages/javadoc`, generated JaCoCo coverage under `target/pages/coverage`, generated OpenAPI specs under `target/pages/api`, generated Swagger UI output under `target/pages/swagger-ui`, shared assets under `target/pages/assets`, and the HTML User Guide under `target/pages/user-guide`. CI then runs `scripts/validate-pages-links.ps1`, uploads the Pages artifact, and deploys with GitHub Pages.

Keep the Pages source accessible, responsive, lightweight, and useful as portfolio documentation. Avoid frontend build chains and duplicated manually maintained documentation pages.

## Documentation Policy

Keep the documentation set intentionally small:

- `README.md` is the GitHub entry point and portfolio overview.
- `.github/pages/user-guide/` contains direct HTML source for the Pages-published User Guide.
- `.github/pages/assets/` contains shared CSS and JavaScript used by the landing page and User Guide.
- `AGENTS.md` guides future AI and human contributors.
- `.github/pages/index.html` is the only manually maintained GitHub Pages landing page.

The User Guide is maintained as HTML source rather than Markdown plus conversion. The guide is small, and direct HTML keeps responsive layout, accessibility, navigation state, and dark mode predictable without adding a documentation generator.

Operational details belong in the User Guide, not the README. Keep README concise, keep the User Guide practical, and keep the landing page focused on portfolio navigation and generated documentation links.

Avoid documentation sprawl. Do not add MkDocs, Docusaurus, Hugo, Jekyll, Node-based documentation pipelines, duplicate guides, or additional documentation frameworks without a clear technical reason. Keep README, User Guide, landing page, and implementation aligned.

## Docker Expectations

`Dockerfile` builds a production-style runtime image with Java 21.

`docker-compose.yml` starts:

- the BFF on port `8080`
- WireMock user service on port `8081`
- WireMock product service on port `8082`

The Docker setup must not require paid or external services.

## Dependency Rules

Keep dependencies minimal and justified by actual behavior.

The framework baseline is Spring Boot 4 with Jackson 3, Springdoc 3, and `resilience4j-spring-boot4`. Use the dedicated WebClient, WebFlux test, and Security test starters for their respective auto-configuration. Let the Boot BOM manage Spring, Security, Reactor, Jackson, Netty, and Micrometer; do not override them independently without a documented reason. Keep Java 21 aligned across Maven, CI, and Docker. Maven 3.9 and MockWebServer 4 are deliberate stability choices. Version audits are manual and one-time: do not add Dependabot, Renovate, scheduled version checks, or automatic update mechanisms.

Allowed dependency areas:

- Spring Boot WebFlux
- Spring Security OAuth2 Resource Server
- Resilience4j
- Spring Boot Actuator
- Springdoc OpenAPI for WebFlux
- test libraries that validate real behavior
- JaCoCo and Javadoc plugins

Remove unused or duplicated dependencies when found. Do not keep dependencies for resume padding.

## Generated Artifacts

Do not commit:

- `target/`
- `.maven-wrapper-cache/`
- JaCoCo reports
- Javadoc output
- generated OpenAPI specs
- generated Swagger UI output
- generated Pages staging output
- generated mapper implementations
- logs
- IDE files
- Docker local data

The `.gitignore` should continue to protect these paths.

## Validation Before Finishing

Run the relevant commands before handing work back:

```bash
./mvnw clean verify
./mvnw javadoc:javadoc
docker build -t react-bff-gateway:local .
docker compose up --build
```

For Compose validation, confirm the BFF health endpoint and `/api/dashboard` with a local JWT. Stop the stack afterwards with:

```bash
docker compose down
```

Also check:

- GitHub Actions YAML remains valid.
- Pages artifact generation still includes `index.html`, `user-guide/`, `assets/`, `javadoc/`, and `coverage/`.
- Pages artifact generation includes `api/openapi.json`, `api/openapi.yaml`, and `swagger-ui/index.html`.
- Pages link validation passes.
- Swagger UI works locally at `/swagger-ui.html` when documentation is enabled.
- README matches real behavior.
- The landing page matches the implementation and remains the only manually maintained Pages landing page.
- Generated files are ignored.

## Things To Avoid

- Overengineering.
- Fake enterprise complexity.
- Splitting the BFF into unnecessary services.
- Excessive abstraction.
- Dead code.
- Superficial tests.
- Committing generated reports.
- Weakening coverage gates without justification.
- Weakening security defaults without tests and documentation.
