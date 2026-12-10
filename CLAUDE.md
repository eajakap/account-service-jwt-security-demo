# Spring Account Service JWT Demo Project

## Project overview

This is a Java 17 Spring Boot REST application secured with Spring Security
and RSA-signed JWT bearer tokens in the `rsa` profile. A separate `local`
profile supports HMAC-signed demo tokens.

Main capabilities:

- Authenticate users through `POST /auth/login` in RSA mode
- Generate RSA-signed JWT access tokens
- Generate HMAC demo tokens through `POST /api/auth/token` in local mode
- Validate JWT bearer tokens
- Protect REST endpoints
- Enforce authority-based access control and account ownership
- Test authentication and authorization behavior

This is a local interview/demo application, not a production identity platform.
It authenticates locally and does not use Spring Authorization Server or an
external identity provider.

## Technology stack

- Java 17
- Maven
- Spring Boot
- Spring Security
- Spring OAuth2 Resource Server
- Jakarta Bean Validation
- JUnit 5
- Mockito
- Spring MockMvc
- JaCoCo for coverage when explicitly configured; do not assume coverage
  reports or thresholds exist without checking `pom.xml`

## Architecture

Follow this dependency direction:

```text
Controller -> Service -> Repository
```

The current application stores accounts in memory in `AccountService` and has
no repository layer. Do not introduce one solely to conform to this diagram;
use the repository boundary when a persistence requirement warrants it.

Security configuration and authentication infrastructure belong under the
security or config package. Existing token issuance services remain in the
service package.

DTOs must not contain business logic. Request and response records currently
live under the model package.

Preserve the base package `com.ajay.accountservice`. Docker assets belong in
`docker`, and design documentation belongs in `docs`.

Read `README.md` for setup and HTTP Client examples, and `docs/DESIGN.md` for
architecture and Mermaid sequence diagrams.

## Development rules

1. Preserve the existing package structure.
2. Make the smallest complete change necessary to satisfy the requirement.
3. Do not rewrite working code unless the requested change requires it.
4. Use constructor injection.
5. Do not use field injection in production code.
6. Prefer immutable records for request and response DTOs.
7. Validate external input with Jakarta Bean Validation.
8. Do not expose persistence entities directly from controllers. The existing
   immutable `Account` record is the current API model.
9. Do not log passwords, tokens, private keys, or credentials.
10. Do not commit generated RSA private keys, secrets, or access tokens.
11. Never disable security simply to make a test pass.
12. Use meaningful class, method, and variable names.
13. Remove unused imports and dead code introduced by the change.
14. Avoid adding dependencies when the existing stack can provide the feature.
15. Preserve existing user changes and update directly affected documentation.
16. Keep the Docker build context rooted at the project directory.

## Sensitive information

Never commit, log, or include real sensitive values in AI prompts, shared
examples, documentation, agent/skill files, or test output:

- JWT access tokens
- Passwords
- API keys
- RSA private keys
- Database credentials
- Production URLs containing credentials

Use clearly marked placeholders in examples and synthetic credentials in
tests. Existing fixed local-demo credentials are not production credentials;
never replace them with real credentials. Return access tokens only through
the intended authentication response and handle them as secrets on the client.
Use environment variables or an approved secret manager for runtime secrets,
not committed configuration. Redact sensitive values before sharing diagnostics.
If a real secret is exposed, revoke or rotate it; deleting it from the latest
file alone does not remove it from history.

## Spring Security rules

- Use `SecurityFilterChain` configuration.
- Keep RSA API security stateless. The existing HMAC configuration retains
  default session behavior; do not change it incidentally.
- Accept JWTs through the Authorization header using the Bearer scheme.
- Return 401 when authentication is missing or invalid on protected endpoints.
- Return 403 when authentication succeeds but authority is insufficient.
- Validate token signature and expiration.
- Validate issuer and audience where configured. RSA currently validates its
  expected issuer; neither mode currently validates audience.
- Never trust claims from an unverified token.
- Never place sensitive information inside JWT claims.
- RSA private keys must only be used for signing.
- RSA public keys must be used for verification.
- Use Spring Security encoders/decoders instead of implementing JWT cryptography.
- Preserve `SCOPE_accounts.read` and subject-to-customer ownership checks on
  account endpoints. `ADMIN` must not bypass either check.
- Preserve both scope mapping and unprefixed `USER` / `ADMIN` authority mapping
  in RSA mode.
- Preserve profile isolation: `rsa` takes precedence over `local`, and the
  passwordless local token issuer must never be enabled alongside RSA.
- Without either profile, HMAC validation remains available, but no
  token-issuing controller is registered.
- Generated RSA keys change on restart. Do not describe ephemeral keys or
  fixed demo users as production-ready.
- Consider servlet error dispatch behavior when changing status handling:
  the HMAC configuration can mask request errors as 401.

## Testing rules

For every changed behavior, consider:

- Successful request
- Invalid input
- Missing authentication
- Invalid token
- Expired token
- Insufficient authority
- Exception handling
- Boundary conditions
- Account ownership and profile isolation

Use:

- Unit tests for isolated business logic
- MockMvc tests for controllers and Spring Security behavior
- `SpringBootTest` only when the full context is necessary
- Real signed JWT integration tests for critical authentication flows

Do not mock away signature validation when testing token issuance/verification.
Avoid sleeps for expiration tests and account for validation clock skew.
MockMvc does not always reproduce servlet-container error redispatch.

## Required verification

Before reporting implementation completion, run from `account-service` using
JDK 17:

```shell
mvn clean verify
```

Use focused tests during development:

```powershell
mvn "-Dtest=TokenControllerTest,TokenControllerMvcTests" test
mvn "-Dtest=RsaAuthenticationTests,RsaProfileIsolationTests" test
```

For Docker configuration changes, also run:

```powershell
docker compose -f docker\compose.yaml config --quiet
```

Report verification failures or unavailable tooling explicitly. Do not claim
coverage reports were generated unless a coverage tool actually ran.
Documentation-only changes do not require a Maven build.

## Local execution

Select one application mode:

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
mvn spring-boot:run "-Dspring-boot.run.profiles=rsa"
```

Docker Compose defaults to `local`:

```powershell
docker compose -f docker\compose.yaml up --build
docker compose -f docker\compose.yaml down
```

## Shared AI architecture

Keep responsibilities separated:

| Location                                    | Responsibility |
|---------------------------------------------|---|
| `CLAUDE.md`                                 | Project-wide rules and architecture: shared constraints for all work |
| `docs/agents`                               | Shared role definitions: responsibilities, scope, and reporting |
| `.claude/skills`                            | Reusable procedures and standards: how to perform a task |
| `docs/workflows/AI-DEVELOPMENT-WORKFLOW.md` | Tool-neutral workflow, shared prompts, and human-review gates |
| `.claude/agents`                            | Thin Claude registrations: tools, skill metadata, and shared-file references |
| `.github/agents`                            | Thin Copilot registrations: tools and shared-file references |
| `.github/copilot-instructions.md`           | Copilot entry point to this file |
| `.github/instructions`                      | Path-specific routing to shared rules and procedures, not separate standards |

Agents apply the project-wide rules and use their associated skills for
task-specific procedures. Keep shared rules here rather than duplicating them
across agent and skill files. Both assistants must explicitly read the shared
role and skill files. Do not maintain a second Copilot-specific skill set.

| Agent | Purpose | Skill |
|---|---|---|
| `spring-developer` | Implement Spring Boot changes | `spring-development` |
| `code-reviewer` | Read-only correctness and security review | `secure-code-review` |
| `test-automation-engineer` | Add and run focused tests | `spring-test-automation` |

Each shared role lives in `docs/agents\<agent-name>.md`, and each skill lives
in `.claude/skills\<skill-name>\SKILL.md`. Use only the agent or skill relevant
to the requested work; do not launch all agents for every task.

Assistant-specific discovery notes are in `docs/workflows/CLAUDE-WORKFLOW.md` and
`docs/workflows/COPILOT-WORKFLOW.md`. Copilot files remain inside `account-service`;
automatic discovery can be limited while this is nested in the parent
`Interviews` Git repository.
