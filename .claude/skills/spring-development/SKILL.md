---
name: spring-development
description: Use when implementing or modifying Java 17 Spring Boot REST API functionality in this repository.
---

# Spring Boot development

## Procedure

1. Read the root `CLAUDE.md` for project-wide rules and architecture.
2. Inspect `pom.xml` and verify the Java, Spring Boot, and Spring Security APIs supported by the existing dependencies.
3. Inspect the relevant controller, service, model, configuration, and tests. Consult `docs/DESIGN.md` for affected authentication flows.
4. Trace the request through validation, authentication, authorization, service logic, and error handling. Identify applicable profiles and expected success/failure responses.
5. Preserve existing naming, package conventions, and user changes. State a short plan for the smallest safe, complete change.
6. Implement the change and add Jakarta Bean Validation at the API boundary where applicable.
7. Add or update automated tests for changed behavior and relevant failure paths.
8. Update directly affected README/design documentation, including HTTP Client examples when endpoints change.
9. Run targeted tests, then `mvn clean verify` from the project directory using JDK 17. Apply the root documentation-only exemption when applicable.

## Implementation standards

- Use constructor injection and keep controllers thin.
- Put authentication configuration in dedicated configuration classes and token-generation logic in services. Retain the existing controller-level ownership check unless the requested change calls for relocating it without weakening enforcement.
- Use records for simple immutable DTOs; keep business logic out of request/response models.
- Return intentional HTTP status codes. Consider servlet error redispatch when verifying what the client receives.
- Do not leak passwords, private keys, credentials, internal exception details, or bearer tokens through logs or unrelated responses. Return access tokens only through the intended token/login response.
- Reuse existing helpers and Spring Security components rather than implementing custom JWT cryptography.
- Do not add dependencies without explaining why the existing stack is insufficient.
- Avoid unrelated refactoring, abstractions, or persistence layers not required by the task.
- Preserve the local-demo versus production distinction; do not present fixed users or ephemeral signing keys as production-ready.

## Security compatibility checks

Apply the invariants in `CLAUDE.md`. Before completing a security-related change,
check that:

- HMAC configuration is inactive when `rsa` is active, and local passwordless issuance requires `local` without `rsa`.
- RSA authority conversion retains both account scopes and unprefixed user authorities.
- Account access still requires both `SCOPE_accounts.read` and subject ownership; `ADMIN` is not a bypass.
- Signature, timestamp, and configured issuer/audience validation remain intact.
- Session and CSRF behavior remain appropriate to each mode and are not changed incidentally.

## Validation

Start with the relevant existing selection:

```powershell
mvn "-Dtest=TokenControllerTest,TokenControllerMvcTests" test
mvn "-Dtest=RsaAuthenticationTests,RsaProfileIsolationTests" test
```

Then run the required implementation verification:

```shell
mvn clean verify
```

For Docker or Compose configuration changes, validate both the base
configuration and the merged Keycloak configuration:

```powershell
docker compose --env-file docker/.env -f docker/compose.yaml config --quiet
docker compose --env-file docker/.env -f docker/compose.yaml -f docker/compose.keycloak.yaml config --quiet
```

Both require `docker/.env` (copied from `docker/keycloak.env.template`); if it
is missing, report that the validation could not run instead of creating it
with real values. Keep `--quiet`: without it, `config` prints the merged
configuration with `docker/.env` values substituted, including secrets. To
inspect specific settings such as port bindings, extract only those fields.

Do not disable tests or weaken security to make verification pass. Report
failures, unavailable tooling, and unverified behavior explicitly.

## Completion

Report changed files, resulting behavior, tests and commands actually run,
verification results, and material assumptions or remaining blockers. Do not
claim success for checks that did not complete successfully. Do not commit
unless explicitly requested.
