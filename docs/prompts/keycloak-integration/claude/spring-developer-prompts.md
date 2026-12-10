# Claude - Spring Developer Prompt Archive

## Platform
Claude Code

## Agent
`spring-developer`

## Enhancement
Docker-hosted Keycloak resource-server integration for Account Service.

## Prompt 1 - Initial read-only investigation

```text
Use the spring-developer agent to investigate adding Keycloak authorization-server support to Account Service.

Do not modify, create, move, or delete files yet.
Do not start containers.
Do not run builds or tests.
Do not commit.

Objective:
Add a separate `keycloak` application profile that turns Account Service into an OAuth2 resource server accepting JWT access tokens issued by a locally running Keycloak server.

Keycloak is responsible for authentication, users/roles, JWT issuance, metadata and verification keys. Account Service remains responsible for JWT validation, scope/role conversion, `SCOPE_accounts.read`, account ownership, ADMIN authorization, and correct 401/403 behavior.

Preserve existing no-profile, local, rsa, and local+rsa behavior. Define deterministic profile precedence and prevent conflicting SecurityFilterChain, JwtDecoder, JwtEncoder, token issuer, or authentication beans.

Investigate the existing security architecture, Keycloak realm/client/user/role/scope design, issuer/audience validation, host-versus-Docker networking, Docker setup, profile isolation, test strategy, exact files/dependencies, documentation changes, security risks, assumptions, and the smallest ordered implementation plan.

Do not implement anything until I approve the investigation and plan.
```

## Prompt 2 - Design refinement

```text
Before implementation, revise the proposed Keycloak design with these decisions.

Do not modify files, start containers, run builds/tests, or commit.

- Separate `keycloak` profile is mandatory.
- Precedence: keycloak > rsa > local.
- Use a business claim `customer_id`; do not force Keycloak `sub` to ajay/john and do not fall back to `preferred_username`.
- ajay -> customer_id=ajay; john -> customer_id=john; admin -> customer_id=admin.
- Prefer a Keycloak-managed user attribute plus protocol mapper.
- Use Authorization Code + PKCE; do not enable password/direct-access grant for convenience.
- Map only USER and ADMIN from `realm_access.roles`.
- Map `accounts.read` to `SCOPE_accounts.read`.
- Require audience `account-service`; keep audience independent from the optional accounts.read scope.
- Keep one stable issuer while allowing an environment-specific JWKS location for host and Docker execution.
- Use Docker-hosted Keycloak with a pinned official image, realm import, synthetic users, and reproducible configuration.
- Keep normal Maven tests independent of Docker; use signed local JWTs/JWKS for automated validation and a separate live-Keycloak smoke procedure.

Return the revised profile design, customer_id design, PKCE design, realm/token design, issuer/JWKS/audience design for host and Docker, files, tests, smoke plan, and remaining decisions. Do not implement yet.
```

## Prompt 3 - Live Keycloak verification only

```text
Approve starting Keycloak 26.8.2 in Docker for verification only, using host port 8180.

Do not implement Account Service changes yet and do not commit.

Verify with a real Keycloak container:
- image/startup and bootstrap admin variables
- discovery issuer and real-token issuer both exactly http://localhost:8180/realms/account-demo
- host and Docker-network JWKS access
- Authorization Code + PKCE S256 with no password, implicit, or service-account grant
- customer_id mapper and admin-only edit protection
- audience `account-service` with and without `accounts.read`
- USER/ADMIN realm roles and built-in roles
- sanitized realm export/import shape and sensitive fields
- cleanup of all temporary containers/resources

Never report complete token values or real secrets. Return the exact verified results and revised implementation plan. Stop before implementation.
```

## Prompt 4 - Approved implementation

```text
Proceed with the spring-developer agent using the verified design.

Key decisions:
- Keycloak 26.8.2 on port 8180.
- Separate `keycloak` profile; precedence keycloak > rsa > local.
- Keycloak mode has no local/RSA issuer, encoder, signing keys, login service, or token-issuing controller.
- Use Authorization Code + PKCE S256.
- Use verified `customer_id` as business-owner identity in Keycloak mode; local/rsa retain `sub` through Authentication.getName().
- customer_id must be a single nonblank string matching ^[A-Za-z0-9_-]{1,64}$; invalid/missing -> 401.
- Require RS256 signature, present exp, exp/nbf timestamp validation, exact issuer, audience account-service, and valid customer_id.
- accounts.read -> SCOPE_accounts.read.
- Map only USER and ADMIN from realm_access.roles.
- ADMIN bypasses neither account scope nor ownership.
- Stable external issuer; JWKS location may differ between host and Docker.
- No fallback if Keycloak/JWKS is unavailable.
- Normal Maven verification must not require Docker.
- Add Docker/realm assets, tests, README/DESIGN/CLAUDE documentation, and verify host/Docker smoke flows.

Do not commit. Stop and ask before material deviation.
```

## Prompt 5 - Fix independent review findings K-1 and K-2

```text
Use the spring-developer agent to fix two confirmed GitHub Copilot findings. Do not commit.

K-1 MEDIUM: KeycloakSecurityConfig currently allows a correctly signed token with no `exp` to authenticate. Add a regression test through the real Keycloak decoder/security chain, first show failure if practical, then explicitly require `exp`. Preserve existing 60-second clock skew, optional nbf, issuer, audience, customer_id, local, and RSA behavior.

K-2 MEDIUM: `docker/.env` is Git-ignored but not excluded from Docker build context. Add it to `docker/Dockerfile.dockerignore` as defense in depth. Preserve `.gitignore` and the committed environment template.

Run focused tests, `mvn clean verify`, JaCoCo, both Compose config checks, a real Docker image build, ignore/build-context checks, secret scan, and cleanup. Do not repeat the full live Keycloak smoke test unless needed. Report results and do not commit.
```

## Prompt 6 - Environment template rename

```text
Rename `docker/keycloak.env.example` to `docker/keycloak.env.template`.

Document that the template is committed with placeholders only; developers copy it to `docker/.env`; docker/.env contains actual local values and must never be committed; docker/.env remains excluded by .gitignore and Dockerfile.dockerignore; the template remains tracked but is not needed in the Docker build context.

Update README.md, CLAUDE.md, DESIGN.md, Docker comments/config references, and all other references. Do not modify production Java/tests, rerun Maven solely for this rename, or commit. Confirm no stale `keycloak.env.example` references remain.
```
