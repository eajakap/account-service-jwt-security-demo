# GitHub Copilot Instructions

## Project

Account Service is a Java 17 Spring Boot REST application demonstrating
Spring Security and JWT-based authentication and authorization, including
Keycloak-issued access tokens and OpenID Connect browser login in the
`keycloak` profile.

Resolve paths and run project commands from `account-service`, not the parent
Git repository. Before making substantial changes, read:

- `CLAUDE.md` for project-wide engineering and security rules.
- `docs/DESIGN.md` for application architecture and security design.
- Relevant existing production and test classes.

This file is a Copilot entry point and summary, not a separate rule set.
`CLAUDE.md` remains the shared source of project-wide rules. Update that source
when conventions change and keep this summary aligned.

## Technology

- Java 17
- Maven
- Spring Boot 3.2
- Spring Security
- OAuth2 Resource Server
- OAuth2 Client (OIDC browser login, `keycloak` profile)
- Keycloak (local Docker demo)
- JWT
- JUnit 5
- Mockito
- MockMvc

Confirm dependency versions and available tooling in `pom.xml` before adopting
APIs from newer examples.

## Development

- Preserve the existing package structure and user changes.
- Make the smallest complete change necessary.
- Use constructor injection and keep controllers thin.
- Keep token generation in services and security configuration in dedicated
  configuration classes.
- Prefer immutable records for request and response DTOs.
- Use Jakarta Bean Validation for API input.
- Do not perform unrelated refactoring or add dependencies unless necessary.
- Update directly affected documentation.

## Security

Preserve the security invariants documented in `CLAUDE.md` and
`docs/DESIGN.md`.

In particular:

- Do not weaken authentication or authorization.
- Do not disable security or weaken assertions to make tests pass.
- Do not log passwords, JWTs, secrets, or private keys.
- Do not commit credentials or RSA private keys, or include real sensitive
  values in AI prompts or shared diagnostics.
- Preserve JWT signature, expiration, and configured issuer/audience validation.
- Preserve account scope and ownership checks.
- Preserve profile isolation (`keycloak` > `rsa` > `local`).
- In `keycloak` mode, keep the OIDC browser-login chain separate from the
  stateless Bearer API: a browser session never authenticates `/api/**`, and
  `/profile` never returns tokens.
- `ADMIN` must not bypass account scope or ownership checks. Treat any requested
  change to that policy as an explicit authorization design change.

## Testing

For changed behavior, consider success, invalid input, missing authentication,
invalid or expired JWTs, insufficient authority, account ownership, profile
isolation, and regression scenarios.

Prefer the smallest appropriate test level. Use real signed JWTs when verifying
cryptographic integration rather than mocking away signature validation.

Before completing implementation work, run targeted tests followed by:

```shell
mvn clean verify
```

Use JDK 17. Apply the documentation-only exemption in `CLAUDE.md`.
Do not claim tests passed unless they were actually executed successfully.
Report failures, unavailable tooling, and unverified behavior explicitly.

## Shared agents and skills

Path-specific entry points in `.github/instructions` route production Java,
tests, and security-sensitive files to the same shared rules and procedures.
When supported by the client, matching instructions supplement this file;
overlapping matches can apply together. They do not define separate standards
or automatically invoke agents.

Read `docs/workflows/AI-DEVELOPMENT-WORKFLOW.md` for shared prompts and coordination.
Role definitions live in `docs/agents`; the single shared procedure set lives
in `.claude/skills`. Copilot agent registrations in `.github/agents` reference
those files. Read the applicable role and skill explicitly before working;
do not create a parallel Copilot architecture.

Do not commit unless explicitly requested.

This project remains nested in a larger Git repository. Discovery depends on
the client; see `docs/workflows/COPILOT-WORKFLOW.md` for setup and fallback instructions.
