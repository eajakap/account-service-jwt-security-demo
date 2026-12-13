# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project overview

Spring Account Service JWT demo project.


This is a Java 17 Spring Boot REST application secured with Spring Security
and JWT bearer tokens. The `rsa` profile issues RSA-signed tokens, the `local`
profile issues HMAC-signed demo tokens, and the `keycloak` profile validates
RS256 access tokens issued by a locally run Keycloak server. The `keycloak`
profile also provides OpenID Connect browser login (Spring Security
`oauth2Login`) through the same Keycloak realm.

Main capabilities:

- Authenticate users through `POST /auth/login` in RSA mode
- Generate RSA-signed JWT access tokens
- Generate HMAC demo tokens through `POST /api/auth/token` in local mode
- Validate JWT bearer tokens
- Validate Keycloak-issued access tokens (Authorization Code + PKCE) in
  `keycloak` mode
- Sign users in through OIDC (Authorization Code + PKCE, confidential client
  `account-service-web`) and expose their identity at `GET /profile` in
  `keycloak` mode
- Protect REST endpoints
- Enforce authority-based access control and account ownership
- Test authentication and authorization behavior

This is a local interview/demo application, not a production identity platform.
In the `local` and `rsa` profiles it authenticates users and issues tokens
itself. In the `keycloak` profile, Keycloak is the external token issuer and
Account Service issues no tokens. It does not use Spring Authorization Server.

## Technology stack

- Java 17
- Maven
- Spring Boot 3.2.9 (`spring-boot-starter-parent`)
- Spring Security
- Spring OAuth2 Resource Server
- Spring OAuth2 Client (OIDC browser login, `keycloak` profile only)
- Jakarta Bean Validation
- JUnit 5
- Mockito
- Spring MockMvc
- JaCoCo 0.8.12 (`prepare-agent` plus `report` in the `verify` phase, no
  coverage thresholds): `mvn clean verify` writes `target/site/jacoco/`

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

### Profile-to-bean map

Profile isolation is implemented with `@Profile` expressions on each class:

| Profile expression | Beans |
|---|---|
| `keycloak` | `KeycloakOidcLoginConfig` (`@Order(1)`), `KeycloakSecurityConfig` (`@Order(2)`), `OidcProfileController` |
| `rsa & !keycloak` | `RsaSecurityConfig`, `RsaAuthController`, `RsaTokenService` |
| `!rsa & !keycloak` | `SecurityConfig` (HMAC validation) |
| `local & !rsa & !keycloak` | `TokenController`, `TokenService`; within `SecurityConfig`, the `local`-only `JwtEncoder` bean |
| `rsa \| keycloak` | `RsaDemoController` |

New profile-specific beans must use expressions that keep the precedence
`keycloak` > `rsa` > `local`.

### Docker build notes

- `docker/Dockerfile` copies the hardcoded `target/account-service-0.0.1-SNAPSHOT.jar`;
  changing `<version>` in `pom.xml` requires updating the Dockerfile too.
- The image build runs `mvn -q clean package`, so the full test suite runs
  inside `docker compose ... up --build`.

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
9. Never disable security simply to make a test pass.
10. Use meaningful class, method, and variable names.
11. Remove unused imports and dead code introduced by the change.
12. Avoid adding dependencies when the existing stack can provide the feature.
13. Preserve existing user changes and update directly affected documentation.
14. Keep the Docker build context rooted at the project directory.

## Sensitive information

Never commit, log, or include real sensitive values in AI prompts, shared
examples, documentation, agent/skill files, or test output:

- JWT access tokens
- Passwords
- API keys
- RSA private keys, including generated ones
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

The Keycloak realm file (`docker/keycloak/account-demo-realm.json`) may contain
only clearly marked synthetic local-demo passwords. Keycloak admin credentials
belong in `docker/.env`. The committed `docker/keycloak.env.template` contains
placeholders only; developers copy it to `docker/.env` before starting the
Keycloak environment. The OIDC client secret `KEYCLOAK_WEB_CLIENT_SECRET` also
belongs only in `docker/.env` (or the local run environment); the realm file
holds only the `${KEYCLOAK_WEB_CLIENT_SECRET}` import placeholder.
`docker/.env` holds the actual local bootstrap values,
must never be committed, and must stay excluded by `.gitignore` and from the
Docker build context by `docker/Dockerfile.dockerignore`. The template stays in
the repository but is not needed in the Account Service build context, so the
same ignore file excludes it too. Never commit realm exports containing
generated IDs, signing keys, client secrets, or password hashes. The realm file
must explicitly list the built-in client scopes `basic`, `roles`, `profile`,
`email`, `web-origins`, and `acr`; live verification showed that omitting them
removes `sub`, `preferred_username`, and `realm_access` from tokens.

## Spring Security rules

- Use `SecurityFilterChain` configuration.
- In `keycloak` mode, keep the OIDC browser-login chain
  (`KeycloakOidcLoginConfig`: `/oauth2/**`, `/login/**`, `/profile`, `/logout`,
  ordered first, session-based, CSRF enabled) separate from the stateless
  Bearer-token chain that handles `/api/**` and all other paths. A browser
  session must never authenticate `/api/**`, and `/profile` must never return
  ID, access, or refresh tokens. Do not use issuer discovery at startup; the
  OIDC issuer is the same fixed Keycloak issuer, and only back-channel
  endpoints (JWKS, token, userinfo) are environment-specific.
- Keep RSA and Keycloak API security stateless. The existing HMAC
  configuration retains default session behavior; do not change it
  incidentally.
- Accept JWTs through the Authorization header using the Bearer scheme.
- Return 401 when authentication is missing or invalid on protected endpoints.
- Return 403 when authentication succeeds but authority is insufficient.
- Validate token signature and expiration.
- Validate issuer and audience where configured. RSA validates its expected
  issuer. Keycloak mode requires a valid signature; a present `exp` claim,
  validated with the existing 60-second clock skew; `nbf` validated with the
  same 60-second clock skew when present (`nbf` itself remains optional); the
  exact issuer `http://localhost:8180/realms/account-demo`; audience
  `account-service`; and a valid `customer_id`. A missing or invalid `exp`
  makes a Keycloak token invalid (401). HMAC validates neither issuer nor
  audience. Local/HMAC and RSA validation behavior is unchanged by these
  Keycloak rules, and Keycloak validation must never fall back to HMAC or RSA
  validation. Keep the Keycloak issuer and audience fixed; only the JWKS URL is
  environment-specific.
- Never trust claims from an unverified token.
- Never place sensitive information inside JWT claims.
- RSA private keys must only be used for signing.
- RSA public keys must be used for verification.
- Use Spring Security encoders/decoders instead of implementing JWT cryptography.
- Preserve `SCOPE_accounts.read` and ownership checks on account endpoints.
  The owner is the verified authentication name: JWT `sub` in `local`/`rsa`,
  and the `customer_id` claim in `keycloak`. `ADMIN` must not bypass either
  check. In Keycloak mode, never fall back from `customer_id` to `sub`,
  `preferred_username`, request parameters, or headers; a missing, blank,
  non-string, or invalid-format (`^[A-Za-z0-9_-]{1,64}$`) `customer_id` is an
  invalid token (401), never 403 or an empty result.
- Preserve both scope mapping and unprefixed `USER` / `ADMIN` authority mapping
  in RSA mode.
- In Keycloak mode, map `scope` to `SCOPE_*` and only the realm roles `USER`
  and `ADMIN` from `realm_access.roles`. Ignore other realm roles, client
  roles, and the RSA-style `authorities` claim.
- Preserve profile isolation with precedence `keycloak` > `rsa` > `local`. Any
  combination including `keycloak` activates only Keycloak security (the
  resource-server chain plus the OIDC browser-login chain): no HMAC or RSA
  chain, decoder, encoder, user store, or token-issuing controller. The
  passwordless local token issuer must never be enabled alongside RSA or
  Keycloak.
- Without `local`, `rsa`, or `keycloak`, HMAC validation remains available, but
  no token-issuing controller is registered.
- If Keycloak's JWKS is unreachable, tokens must not be accepted; do not add a
  fallback to HMAC or RSA validation.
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

Keycloak-mode tests must not require Docker or a running Keycloak. Use
`TestJwksServer` with real RS256 signatures and the Boot-configured decoder; do
not mock signature, issuer, audience, or `customer_id` validation.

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
mvn "-Dtest=KeycloakSecurityConfigTest,KeycloakAuthenticationTests,KeycloakJwksUnavailableTests,KeycloakOidcLoginTests,*KeycloakProfileIsolationTests" test
```

Run a single test method:

```powershell
mvn "-Dtest=KeycloakAuthenticationTests#customerIdOwnsAccountsSortedByAccountId" test
```

For Docker configuration changes, also run (the Keycloak override requires
`docker\.env`):

```powershell
docker compose -f docker\compose.yaml config --quiet
docker compose -f docker\compose.yaml -f docker\compose.keycloak.yaml config --quiet
```

Report verification failures or unavailable tooling explicitly. Do not claim
coverage reports were generated unless a coverage tool actually ran.
Documentation-only changes do not require a Maven build.

## Local execution

Select one application mode:

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
mvn spring-boot:run "-Dspring-boot.run.profiles=rsa"
mvn spring-boot:run "-Dspring-boot.run.profiles=keycloak"
```

Docker Compose defaults to `local`:

```powershell
docker compose -f docker\compose.yaml up --build
docker compose -f docker\compose.yaml down
```

Keycloak mode (requires `docker\.env`, including `KEYCLOAK_WEB_CLIENT_SECRET`;
copy it from `docker\keycloak.env.template`). A host run with the `keycloak`
profile also needs `KEYCLOAK_WEB_CLIENT_SECRET` in its environment:

```powershell
docker compose -f docker\compose.yaml -f docker\compose.keycloak.yaml up -d keycloak
docker compose -f docker\compose.yaml -f docker\compose.keycloak.yaml up --build
docker compose -f docker\compose.yaml -f docker\compose.keycloak.yaml down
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
| `security-engineer` | Read-only security, threat, and residual-risk assessment | `security-assessment` |
| `deployment-engineer` | Read-only deployment readiness for a named environment | `deployment-readiness` |
| `user-guide-writer` | Synchronize user, developer, and operator documentation; edits documentation only | `application-documentation` |

Each shared role lives in `docs/agents\<agent-name>.md`, and each skill lives
in `.claude/skills\<skill-name>\SKILL.md`. Use only the agent or skill relevant
to the requested work; do not launch all agents for every task.

Assistant-specific discovery notes are in `docs/workflows/CLAUDE-WORKFLOW.md` and
`docs/workflows/COPILOT-WORKFLOW.md`. Copilot files remain inside `account-service`;
automatic discovery can be limited while this is nested in the parent
`Interviews` Git repository.
