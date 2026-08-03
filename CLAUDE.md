# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository. It is also the canonical agent context for other tools — `AGENTS.md`, `.cursor/rules/`, and `.github/copilot-instructions.md` delegate here.

## Binding rules

**`CONTRIBUTING.md` is binding for agents.** Read it before doing any work in this repo and follow it as if it were written here. It covers branch naming, ADO work-item requirements, PR scoping, commit conventions, engineering principles, sensitive-data rules, and the Definition of Done checklist.

**Rule precedence** is defined in `CONTRIBUTING.md` under `Rule precedence`. Summary, highest to lowest: security/compliance → repo policy → maintainer PR-thread instruction → user/session instruction → defaults. Surface conflicts to the user — never silently break a higher rule to satisfy a lower one.

## Build and test

- **Build:** `mvn clean package`
- **Run locally:** `mvn spring-boot:run` (default profile `dev`, needs env vars below)
- **Run all tests:** `mvn test`
- **Run a single test class:** `mvn test -Dtest=OpaAuthorizationServiceTest`
- **Run a single test method:** `mvn test -Dtest=OpaAuthorizationServiceTest#methodName`
- **Generate OpenAPI spec at build time:** `mvn verify` (writes `target/openapi.json` via springdoc plugin, integration-test phase)

Surefire already passes `-Dnet.bytebuddy.experimental=true` in `pom.xml`. No extra flag needed for Java 21+ Mockito.

Required env vars for local run come from `application-local.yml.example` — use it as the source of truth. Broadly: Azure SQL connection (`AZURE_SQL_*`), Azure AD tenant/client/issuer (`AZURE_AD_*`), and OBO service credentials (`OBO_SERVICE1_*`, `OBO_SERVICE2_SCOPE`).

## Stack

Java 21, Spring Boot 3.x, Spring Security OAuth2 Resource Server, Spring Data JPA, Flyway, Microsoft Fabric SQL (mssql-jdbc) as the primary database, HikariCP, Caffeine cache, Azure Identity SDK, Microsoft Graph SDK (via wrapper), Lombok, springdoc-openapi. See `pom.xml` for current versions.

H2 and PostgreSQL drivers are also on the runtime classpath (legacy — used by older tests). Do not use them for new code.

## Architectural role

Tokens are issued by Entra ID directly, not by this service. IAM's job is the Azure AD **facade**: it is the only Helios service that calls Microsoft Graph or makes administrative Azure AD calls (directory reads, user/group/role management, OBO exchanges). Other services validate Entra-issued JWTs themselves and call IAM for authorization decisions and directory data.

Treat the facade rule as hard: never add direct Graph or Azure AD admin calls in other services, and don't relax it here without an architectural reason.

Two Azure AD tenants are wired in:
- **Workforce tenant** (`qcellsces.onmicrosoft.com`) for employees and service principals
- **External tenant** (`heliosexternaldev.onmicrosoft.com`) for customer users via CIAM

JWT validation for both issuers is configured through `iam-security-starter` — don't duplicate that wiring in this service.

## Code layout

`src/main/java/com/iam/`:
- **controller/** — REST endpoints. Each public path is documented in `README.md`.
- **service/** — business logic. Authorization decisions go through `OpaAuthorizationService`. Audit events go through `AuditService`.
- **entity/** — JPA entities. Tables use UUID primary keys and PascalCase columns (see `db/migration/`).
- **repository/** — Spring Data JPA repositories.
- **dto/**, **exception/**, **config/** — standard.

Shared code lives in three sibling modules under `shared-libraries/` (`iam-common-dtos`, `iam-security-starter`, `iam-graph-sdk-wrapper`) and is pulled in via `com.qcell.iam:*:1.0.0-SNAPSHOT`. Build or install those locally if you change them. The Graph SDK wrapper is the only sanctioned path to Microsoft Graph.

## Authorization

Authorization decisions go through `OpaAuthorizationService`. **Despite the name, this service does not call OPA.** There is no OPA dependency, no OPA sidecar, and no Rego. Policy logic is implemented directly in Java, modeled loosely on OPA's evaluation shape — collect the user's role assignments, walk the resource ancestor path, check whether any assignment grants the required permission at any ancestor scope. A real OPA migration is a possible future direction, not the current state.

Don't bypass `OpaAuthorizationService` with ad-hoc permission checks in controllers — use `@RequirePermission` on the handler.

The resource-type strings in this repo (e.g. `ORGANIZATION`, `COUNTRY`, `REGION`, `SITE`, `DEVICE`) are free-form `String` columns, not enums, and the examples currently in `SeedController` and entity Javadoc are sample data, not a fixed product model. Don't treat any specific hierarchy as canonical; the real shape will come from product/customer requirements.

## Configuration profiles

`application.yml` activates `dev` by default. Profile files in the repo: `dev`, `local` (gitignored, see `.example`), `azure-dev`, `azure-qa`, `azure-prod`, `prod`, `openapi`. Additional profiles used by tests: `test`, `integration`, `fabric-test`.

Confirmed against `helios-gitops` (the deployment source of truth): the `dev` cluster runs `SPRING_PROFILES_ACTIVE=azure-dev`, the `qa` cluster runs `SPRING_PROFILES_ACTIVE=azure-qa`. There is no prod overlay yet. In Azure, secrets come from Key Vault via the CSI driver, mounted at `/mnt/secrets-store` and synced into the `iam-service-secrets` Kubernetes secret.

## Tests

Two layers under `src/test/java/com/iam/`:
- **Unit tests** alongside service/controller code — run in CI.
- **integration/** — REST-Assured tests aimed at a deployed APIM/AKS endpoint. **Currently disabled / tech debt.** They depend on a cluster setup that doesn't exist in this repo, and there is no working path to run them. Treat them as out-of-scope until they're either rehomed or rewritten. If you touch this area, the right move is usually to delete or quarantine the offending tests, not to revive them.

## Deployment

Deployed to AKS via the `helios-gitops` repo, fronted by Azure APIM at `/iam/v1`. Cluster name, namespace, replica count, and APIM instance live in `helios-gitops` — treat that as the source of truth. CI/CD entry points are `azure-pipelines.yml` and `.github/workflows/build-deploy-iam.yaml`.

### Sibling repos

This repo builds the application image. Everything around it lives elsewhere — don't try to change deployment or infra from here.

- **`helios-gitops`** — all Kubernetes manifests, Helm/Kustomize overlays, and GitOps sync config for every Helios service, including IAM. The local `k8s/` directory is a legacy stub; treat `helios-gitops` as canonical.
- **`helios-infra`** — all managed Azure infrastructure (AKS, APIM, Key Vault, Fabric SQL, networking) as code. Resource provisioning and policy lives there.

Schema migrations are owned separately too (see `Conventions worth knowing`).

## qcell-admin-cli

Python CLI under `qcell-admin-cli/` for service-principal and org-hierarchy lifecycle management. Separate Poetry project. Independent of the Maven build.

## Conventions worth knowing

- Database schema uses **PascalCase** column names and **UUID** primary keys. Match that when writing entities or queries.
- **Schema in Azure environments is owned and migrated outside this repo.** The `azure-dev`, `azure-qa`, and `azure-prod` profiles disable Flyway (`spring.flyway.enabled: false`); the schema there is managed by the platform/DBA owner, and JPA `ddl-auto: validate` means the app boots only if that schema matches the entities. Coordinate any schema change with that owner.
- Flyway **is enabled** in the default `dev` profile and in the `prod` profile, and the migrations under `src/main/resources/db/migration/` do run locally. If you add a migration, treat it as forward-only — add a new versioned file, never edit an applied one.
- Audit every security-relevant action through `AuditService`. The audit log is part of the compliance posture, not a debugging aid.
- Lowercase, terse log messages (see `IntegrationTestConfig`) are the house style.
