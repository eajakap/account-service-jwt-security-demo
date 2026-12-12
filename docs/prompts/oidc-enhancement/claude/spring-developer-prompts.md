# Spring Developer Prompts

**Environment:** Claude

## Prompt 1 — Implement OIDC browser login
**Status:** RECONSTRUCTED
**Purpose:** Add OIDC browser authentication while preserving the existing Bearer-token API.

### Prompt
Implement OpenID Connect browser login for the `keycloak` profile without weakening the existing OAuth2 Resource Server.

Requirements:
- Add Spring Security OAuth2 Client support.
- Keep `/api/**` as a stateless Bearer-token API.
- Add a separate ordered OIDC browser chain for `/oauth2/**`, `/login/**`, `/profile`, and `/logout`.
- Use Authorization Code flow with PKCE S256.
- Add a confidential Keycloak client named `account-service-web`.
- Keep browser-facing authorization/logout URLs on `localhost:8180`; use environment-specific back-channel token/JWKS/UserInfo URLs.
- Require `KEYCLOAK_WEB_CLIENT_SECRET`; never commit a real value.
- Add `/profile` returning only subject, preferred username, email, given name, and family name. Never return ID/access/refresh tokens.
- Configure OIDC RP-initiated logout with post-logout redirect to `/login`.
- Preserve existing scopes, roles, ownership rules, issuer/audience validation, and profile precedence.
- Update Docker/Keycloak configuration and documentation.
- Do not commit or push.

## Prompt 2 — Create security and deployment agents
**Status:** RECONSTRUCTED
**Purpose:** Extend the repository agent architecture with read-only security and deployment gates.

### Prompt
Add `security-engineer` and `deployment-engineer` using the existing three-layer agent pattern: Claude registration, GitHub Copilot registration, shared role documentation, and supporting skills.

`security-engineer` must perform read-only vulnerability/threat/residual-risk assessment. `deployment-engineer` must perform read-only readiness validation for named environments and distinguish LOCAL-DEMO from PRODUCTION-CANDIDATE.

Document hand-offs: production fixes go to `spring-developer`, test fixes to `test-automation-engineer`; assessment agents report rather than silently fixing production code. Update workflow documentation consistently. Do not modify production behavior or tests.

## Prompt 3 — Remediate SEC-001 sensitive redirect logging
**Status:** RECONSTRUCTED
**Purpose:** Prevent OIDC ID tokens from reaching logs without losing useful troubleshooting diagnostics.

### Prompt
Remediate security finding SEC-001 reported by security-engineer.

Spring Security DEBUG logging causes `DefaultRedirectStrategy` to log the complete OIDC logout redirect URL, including the signed ID token in `id_token_hint`.

Make the smallest production configuration change necessary to prevent OIDC ID tokens from being logged. Prefer the narrowest maintainable remediation. Preserve OIDC login/logout behavior, PKCE, filter-chain ordering, API authorization, and JWT validation. Do not disable useful security controls.

Run focused OIDC tests and `mvn clean verify`. Verify relevant logs no longer contain ID/access/refresh tokens, authorization codes, client secrets, or PKCE verifiers. Do not print sensitive values. Do not commit or push.

## Prompt 4 — Remediate DEP-001 loopback exposure
**Status:** RECONSTRUCTED
**Purpose:** Restrict LOCAL-DEMO host port publication to loopback.

### Prompt
Remediate deployment finding DEP-001 for the LOCAL-DEMO environment.

Inspect both Compose files and their merge behavior. Apply the smallest Compose-only change so Account Service remains available at `http://localhost:8080` and Keycloak at `http://localhost:8180` while neither port is published on all host interfaces.

Preserve container-to-container networking, Keycloak health checks, OIDC browser login, Keycloak back-channel communication, redirect URIs, and container service ports. Do not change secrets or Java security behavior.

Validate both the base and merged Keycloak Compose configurations with `config --quiet`. Do not commit or push.

## Prompt 5 — Synchronize stale testing/review skills
**Status:** RECONSTRUCTED
**Purpose:** Bring agent guidance in line with the validated Keycloak/OIDC architecture.

### Prompt
Synchronize `.claude/skills/spring-test-automation/SKILL.md` and `.claude/skills/secure-code-review/SKILL.md` with the final validated Account Service security architecture.

Correct stale guidance that says audience validation is not configured. Keycloak validates issuer and audience; RSA validates issuer only; HMAC validates neither. Represent `keycloak > rsa > local` precedence, the two Keycloak security chains, OIDC Authorization Code + PKCE, `/profile` token-free behavior, CSRF-protected logout, and SEC-001 logging requirements. Keep the skills methodological and avoid duplicating application documentation.

## Prompt 6 — Final consistency cleanup
**Status:** RECONSTRUCTED
**Purpose:** Resolve the final documentation/skill consistency findings.

### Prompt
Resolve three minor consistency findings, limited to `docs/DESIGN.md`, `.claude/skills/spring-development/SKILL.md`, and `docs/Keycloak-User-Guide.md`.

1. Correct DESIGN wording that described Keycloak mode as only a resource server; it is a Bearer-token resource server and an OIDC client/relying party.
2. Require both base and Keycloak-merged Compose validation for Docker/Compose changes.
3. Explicitly document LOCAL-DEMO loopback bindings `127.0.0.1:8080` and `127.0.0.1:8180`, while keeping browser URLs on `localhost` and Docker back-channel Keycloak URL on `keycloak:8080`.

Run `git diff --check`. Do not modify production code/tests/configuration. Do not commit or push.
