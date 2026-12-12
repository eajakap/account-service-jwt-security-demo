---
name: application-documentation
description: Use when writing, updating, or auditing Account Service user, developer, operator, or security documentation (README, DESIGN, Keycloak user guide, workflows) so it matches the implemented and verified application.
---

# Application documentation

## Rules

Read the root `CLAUDE.md` first. Edit documentation only; never change
`src/**`, `pom.xml`, Docker or Compose files, `application*.yml`, the Keycloak
realm, or `.env` files. Document what the repository implements and what was
verified, never what is assumed. Never copy real secrets or `docker/.env`
values; document variables by name. Documentation-only changes do not require
a Maven build (see `CLAUDE.md`).

## Workflow

### 1. Identify the documentation request

State what must be documented or corrected and why (new behavior, drift,
audience gap, assessment result).

### 2. Identify the audience

New user, developer, operator, security reviewer, or interviewer/portfolio
reviewer. Write for that audience and place the material where it looks.

### 3. Inspect canonical implementation sources

| Topic | Authoritative sources |
|---|---|
| Endpoints, status codes | Controllers, `SecurityFilterChain` rules in `config/`, MockMvc tests |
| Profiles, precedence, isolation | `@Profile` annotations, `application*.yml`, profile-isolation tests |
| Authentication, token validation | Security configuration classes, decoders/validators, signed-token tests |
| Authorization, ownership | Security rules, `AccountService`, controller and authentication tests |
| OIDC login, `/profile`, logout | `KeycloakOidcLoginConfig`, `OidcProfileController`, `application-keycloak.yml`, `KeycloakOidcLoginTests` |
| Keycloak | `docker/keycloak/account-demo-realm.json`, `docker/compose.keycloak.yaml` |
| Docker, ports, networking | `docker/Dockerfile`, `docker/compose.yaml`, `docker/compose.keycloak.yaml`, ignore files |
| Environment variables | `application*.yml` placeholders, Compose `environment`, `docker/keycloak.env.template` |
| Build and tests | `pom.xml`, `src/test/**`, `CLAUDE.md` verification commands |

### 4. Inspect relevant tests

Use tests to confirm behavior, especially 401/403 outcomes, ownership, and
negative paths. A behavior without a test or code path backing it is not
documented as fact.

### 5. Inspect current documentation

Read the canonical document and every other document that covers the topic.

### 6. Identify the authoritative source for each fact

Be able to point to the file (and line where useful) behind every endpoint,
variable, default, status code, command, and limitation you write.

### 7. Detect documentation drift

Compare documentation with the sources. Record each mismatch: documented but
not implemented, implemented but not documented, or documented differently.

### 8. Choose and update the canonical document

`README.md` is the concise entry point; architecture belongs in
`docs/DESIGN.md`; Keycloak procedures in `docs/Keycloak-User-Guide.md`;
workflow in `docs/workflows/`. Do not rewrite archived prompts in
`docs/prompts/`.

### 9. Avoid duplication

Keep each procedure in one place and link to it. Summaries may repeat a fact
only when they link to the canonical section.

### 10. Write accurate procedures

Use numbered steps, state the shell when it matters (PowerShell versus
Bash/WSL; for example `docker\compose.yaml` versus `docker/compose.yaml`,
`$env:NAME` versus `export NAME`), and give the expected result of each
verification step.

### 11. Validate commands and paths against repository evidence

Confirm every path exists, every endpoint and port matches configuration, and
every command matches the build and Compose files. Distinguish host URLs
(`http://localhost:8080`, `http://localhost:8180`) from Docker-network URLs
(`http://keycloak:8080`). Safe checks such as `docker compose ... config
--quiet` are allowed; do not start or stop containers the user is running.

### 12. Protect secrets

Variables by name only, classified as `REQUIRED`, `OPTIONAL`, `DEFAULTED`, or
`SENSITIVE`. Use placeholders such as `<local-web-client-secret>`. Synthetic
demo credentials only when intentionally committed and labeled local-demo only.
Never include tokens, generated keys, or `docker/.env` values.

### 13. Distinguish LOCAL-DEMO from production

Label production material as a production requirement, a hardening
recommendation, or not implemented. Never describe the local demo setup as
production-ready or the application as universally secure.

### 14. Cross-check terminology and links

Use the repository's terms consistently (profile names, client IDs, endpoint
paths, agent names). Check relative links and anchors.

### 15. Review changed documentation

Re-read the diff for accuracy, secrets, duplication, and broken formatting;
run `git diff --check`.

### 16. Report implementation discrepancies

For each discrepancy, report evidence and the responsible agent:
`spring-developer` (implementation), `test-automation-engineer` (tests),
`security-engineer` (security), `deployment-engineer` (deployment),
`code-reviewer` (code quality). Do not fix them.

### 17. Issue the documentation-completeness result

```text
DOCUMENTATION RESULT

Overall: COMPLETE | COMPLETE WITH GAPS | INCOMPLETE

Request and audience:
Documents changed:
Facts verified against sources:
Drift found and corrected:
Discrepancies handed off:
Commands/paths validated:
Secrets check:
Remaining gaps:
```

Use `COMPLETE` only when the requested scope is documented accurately with no
open discrepancies.

## Coverage checklist

For a full documentation review, cover where applicable: application overview
and demo scope; getting started (prerequisites, startup, shutdown, health,
first request); profiles `local`, `rsa`, `keycloak` (issuer, validator,
endpoints, precedence, isolation); authentication (HMAC, RSA, Keycloak access
tokens, OIDC browser login, Authorization Code + PKCE, session versus Bearer);
authorization (roles, scopes, ownership, 401/403, `ADMIN` not bypassing
ownership); OIDC (`account-service-web`, `/oauth2/authorization/keycloak`,
callback, `/profile` claims and the tokens it never returns, logout, session,
separation from `/api/**`); Keycloak (realm, clients, import and recreation,
redirect URIs, scopes, demo users); API endpoints (method, authentication,
authorization, success, 401/403); Docker (base mode, Keycloak override,
loopback-only ports, networking, rebuild); configuration variables; security
behavior and limitations; testing (commands, categories, verified behaviors;
avoid hardcoding test counts); troubleshooting; LOCAL-DEMO operations versus
production requirements; architecture and trust boundaries; and the AI agent
workflow.
