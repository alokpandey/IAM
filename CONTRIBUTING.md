# Contributing

Guidelines for everyone contributing to `helios-iam-service`. These apply to humans and AI agents alike. Agents: this file is binding — see `CLAUDE.md`.

## Rule precedence

When guidance conflicts, resolve in this order, highest to lowest:

1. **Security and compliance constraints** — IAM-as-Azure-AD-facade, audit logging, sensitive-data rules, no-direct-Graph-calls. Never bypass these. No exception, no session override.
2. **This document and `CLAUDE.md`.** The written repo policy.
3. **Maintainer instruction in a PR or work-item thread.** Can relax a non-security rule for a specific PR, except where this document marks a rule as non-waivable. Must be explicit and in writing on the PR. Verbal / Slack agreements don't count unless mirrored in a PR comment.
4. **User or session instruction.** A request in a single Claude session or a personal preference. Yields to all of the above.
5. **Defaults.** Agent or contributor defaults when nothing above applies.

If a higher rule conflicts with a lower one, follow the higher and surface the conflict — don't silently break either.

## Engineering principles

These are non-negotiable defaults. Deviate only with explicit reviewer agreement in the PR.

- **One purpose per PR.** A PR fixes one bug, adds one feature, or refactors one thing. If the description needs "and," split it.
- **Small PRs.** Aim for under 400 lines of human-written diff. Exclude auto-generated artifacts (for example regenerated OpenAPI output). Reviewers' attention drops sharply past that. Split big work into a stack of small PRs.
- **No drive-by changes.** Don't reformat, rename, or "clean up" unrelated code in a feature PR. Open a separate `refactor/` or `chore/` PR.
- **No dead code.** Don't merge commented-out blocks, unused imports, `TODO` without a ticket, or stubbed scaffolding for hypothetical future work.
- **Tests cover behavior, not implementation.** If the behavior changes, tests change. If only internals change, tests should still pass untouched.
- **Fix the root cause.** Don't paper over a failure with a try/catch, a retry, or a feature flag. Understand why it broke, then decide.
- **Backward compatibility matters at boundaries.** API contracts, DB schema, and shared-library signatures are public surface. Internal code can change freely.
- **Local Flyway migrations are forward-only.** Never edit an applied Flyway migration. Add a new versioned file. Flyway files in this repo are for local development/bootstrap only; shared and deployed schema is owned outside this repo (see `CLAUDE.md`). Treat applied local migrations as immutable.
- **Security-relevant code goes through the audit log.** See `CLAUDE.md` for the IAM-as-facade rule.
- **Leave the codebase better than you found it** — within the scope of your PR. Not as a license to scope-creep.

## Work items

All work ties back to an Azure DevOps (ADO) work item.

- **Area path:** `Helios\Platform`
- **No ADO item, no work** except the explicit trivial-work waiver below. Open or claim a work item before you branch for all code, behavior, schema, security, infra, or dependency-impacting work.
- **PRs map to work items N:1.** A single work item may need several PRs (a big feature split into reviewable slices, follow-up fixes, etc.). Each PR still addresses exactly one work item — see [Pull requests](#pull-requests).
- **Break-glass for incidents.** Production incidents, broken `main`, urgent secret rotation, and other time-critical fixes may proceed without an ADO item. Use a `hotfix/incident-<short-description>` branch. File the ADO item and add `AB#<id>` to the PR (via edit or follow-up commit) within 24 hours of merge.
- **Trivial-work waiver (rule-based, no maintainer discretion).** An ADO item is optional only when all of the following are true: change is docs/comments/wording only, no runtime code paths are touched, no dependency/build/pipeline/config changes, and no security/compliance impact. If any condition is not met, use an ADO item.

## Branch naming

Trunk-based releases ship from `main`. Branches are short-lived and follow GitHub-flow prefixes.

Format: `<prefix>/ado-<id>-<short-kebab-description>`

- **Prefixes:**
  - `feature/` — new functionality
  - `fix/` — bug fix
  - `chore/` — tooling, deps, infra, non-functional cleanup
  - `docs/` — documentation only
  - `refactor/` — internal restructure with no behavior change
  - `test/` — test-only changes
- **ADO ID is mandatory.** Example: `feature/ado-1234-add-role-revocation-endpoint`
- **Trivial-work exception.** If the [Work items](#work-items) trivial-work waiver applies, `docs/` and `chore/` branches may use `<prefix>/no-ado-<short-kebab-description>`.
- **Description:** 3–6 kebab-cased words. Imperative mood. No ticket title dumps.
- **Lowercase only.** No spaces, no underscores, no trailing slashes.

Examples:
- `feature/ado-1234-add-role-revocation-endpoint`
- `fix/ado-2087-handle-graph-404-on-purge`
- `chore/ado-3001-bump-spring-boot`

## Pull requests

- **Target:** `main`. We do not maintain long-lived release branches.
- **Title must contain `AB#<id>`** for ADO-backed work. Azure Boards' GitHub integration auto-links the PR to the work item. Example: `Add role revocation endpoint AB#1234`
- **Waived trivial-work PRs** use `NO-ADO` in the title and state which trivial-work waiver conditions are satisfied in the PR description.
- **One work item per PR.** Multiple PRs against the same work item are fine and often correct — split big work into reviewable slices. Don't bundle two work items into one PR.
- **Description** should state what changed, why, and how it was verified. Link any follow-up tickets.
- **Keep PRs small.** Reviewers stop reading after ~400 lines of diff.
- **Generated artifacts are excluded** from the diff-size heuristic (for example regenerated OpenAPI output).
- **CI must be green** before requesting review. Don't ask reviewers to wait on red checks.

## Commits

- **Imperative mood:** `Add X`, not `Added X` or `Adds X`.
- **Subject ≤ 72 chars.** Body wraps at 100.
- **Include `AB#<id>`** in the subject or body of at least one commit on ADO-backed branches so the link survives squash-merge.
- **Waived trivial-work branches** should include `NO-ADO` in at least one commit subject or body.
- **Squash-merge is the default.** Keep the final commit message clean — the PR body becomes the merge commit body.

## Code

- Match existing style. The project uses Lombok, Spring conventions, and the writing style described in `CLAUDE.md`.
- Environment schema is managed by a separate process, not this repo. Coordinate schema changes with the DBA / platform owner before depending on them. Flyway files here are local-development-only and are not the source of truth for shared/deployed schema.
- Security-relevant changes must go through `AuditService` and respect the IAM-as-Azure-AD-facade rule (see `CLAUDE.md`).
- Add or update tests for behavior changes. The REST-Assured tests under `src/test/java/com/iam/integration/` are currently disabled tech debt (see `CLAUDE.md`) — don't rely on them to validate changes.

## Sensitive data

Never commit any of the following, even temporarily, even in tests:

- **Real client secrets, tokens, or passwords.** Use environment variables or Key Vault references. Test fixtures use clearly fake placeholders (`test-secret`, `00000000-0000-0000-0000-000000000000`).
- **Real customer tenant IDs** in committed fixtures or examples. The dev/QA tenant IDs we own are fine; anything belonging to a customer is not.
- **Real user data or PII.** Names, emails, phone numbers, addresses. Use synthetic data.
- **Connection strings with embedded credentials.** Reference env vars only.
- **`application-local.yml`.** It's gitignored. Don't move its contents into a tracked file.

Logs must never include tokens, full JWT payloads, client secrets, or PII beyond the user ID and tenant ID. Audit log entries are the exception — they live in the database, not stdout, and are subject to the project's retention policy.

If a secret lands in a commit, rotate it immediately and notify the security owner. `git rm` and a force-push do not undo the leak; the secret is already compromised.

## Definition of done

Every PR should satisfy this checklist before review is requested. Call out exceptions in the PR description.

- [ ] Branch name follows `<prefix>/ado-<id>-<short-desc>`, or `<prefix>/no-ado-<short-desc>` when the trivial-work waiver applies.
- [ ] PR title contains `AB#<id>` for ADO-backed work, or `NO-ADO` for trivial-work exceptions.
- [ ] PR description names the single work item and single purpose this PR addresses.
- [ ] Tests added or updated for behavior changes. Existing unit tests still pass (`mvn test`).
- [ ] OpenAPI spec regenerated if endpoints, request/response shapes, or auth changed.
- [ ] Audit log entry added for any new security-relevant action.
- [ ] No new direct Azure AD or Graph calls outside `iam-graph-sdk-wrapper`.
- [ ] No secrets, real tenant IDs, or PII in the diff. No tokens or secrets in log statements.
- [ ] CI is green.
- [ ] PR description states what changed, why, and how it was verified (commands run, environment, manual steps).

## Reviews

- **At least one approving reviewer** before merge.
- **Address every comment** with a reply, a fix, or a follow-up ticket. Don't resolve silently.
- **Re-request review** after non-trivial changes.

## Releasing

`main` is always releasable. Deployment is automated from `main` via `.github/workflows/build-deploy-iam.yaml` and `azure-pipelines.yml`. Do not push directly to `main`.

## Related repos

This repo only builds the application. Don't change deployment or infrastructure from here.

- **`helios-gitops`** — Kubernetes manifests and GitOps sync config for every Helios service.
- **`helios-infra`** — managed Azure infrastructure (AKS, APIM, Key Vault, Fabric SQL, networking) as code.
- **Database schema** — owned by a separate process/repo; Flyway files in this repo are local-development-only and not authoritative for shared/deployed environments.
