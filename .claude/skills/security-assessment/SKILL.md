---
name: security-assessment
description: Use when assessing the security posture, vulnerabilities, threats, abuse cases, configuration, or residual risk of Account Service, including OAuth 2.0, OIDC, JWT, Keycloak, sessions, secrets, Docker, and dependencies.
---

# Security assessment

## Read-only rules

Read the root `CLAUDE.md` and `docs/DESIGN.md` first. This skill is read-only:
do not modify source, tests, configuration, Docker, Keycloak, or documentation,
apply fixes, install tools, stage, or commit. Report the limitation when
verification would require a change.

Safe, non-destructive local checks are allowed: reading files, `git` status and
diff, `mvn clean verify` or focused existing tests, `mvn dependency:tree`,
`docker compose ... config --quiet`, and requests to an application or Keycloak
instance started for this assessment on loopback. No uncontrolled offensive
testing: no scanning or attacking hosts, denial of service, credential
guessing, real accounts or secrets, or traffic to external systems.

Never print real secrets, passwords, or tokens. Check `docker/.env` for a
variable by name only; never read its values. Redact values in evidence.

## Methodology

### 1. Establish the assessment boundary

State what is in scope (code, profiles, configuration, environments, threats)
and what is not. Name the target environment (local demo or production
candidate) because it changes what counts as an accepted demo risk.

### 2. Identify assets and trust boundaries

List the assets: account data, access and ID tokens, the OIDC client secret,
RSA and HMAC keys, Keycloak admin credentials, and sessions. Trace the trust
boundaries: browser to application, client to API, application to Keycloak
(front channel through the browser, back channel for token, JWKS, and
userinfo), and container to host.

### 3. Inspect authentication

For each profile, check how identity is established, which endpoints are
public, what missing or invalid credentials return (401), and that profile
isolation holds (`keycloak` > `rsa` > `local`). Confirm the passwordless local
issuer is never active alongside `rsa` or `keycloak`.

### 4. Inspect authorization

Check role and scope mapping, `SCOPE_accounts.read`, and object-level
authorization (IDOR/BOLA): account ownership must come from the verified
authentication name (`customer_id` in Keycloak mode, `sub` otherwise), never
from request parameters, headers, or unverified claims. `ADMIN` must not bypass
scope or ownership. Insufficient authority returns 403.

### 5. Inspect OAuth 2.0, OIDC, and JWT

- Access tokens: signature with the intended algorithm and trusted key,
  `exp`/`nbf` with the configured clock skew, exact issuer, audience,
  `customer_id` validation, and no fallback to another validator when JWKS is
  unavailable.
- ID tokens: signature, issuer, audience, `azp`, `exp`/`iat`, nonce, and the
  userinfo subject matching the ID token.
- Authorization Code flow: PKCE S256, `state`, nonce, exact redirect URIs,
  confidential-client authentication, and no implicit or password grants.
- OIDC logout: RP-initiated logout through the end-session endpoint with
  `id_token_hint` and a registered post-logout redirect URI.
- Token replay, token leakage (responses, logs, URLs, errors), and the
  boundary between resource server and OIDC client.
- Filter-chain ordering: the OIDC chain matches only browser-login paths and
  `/profile`; the stateless Bearer chain handles `/api/**` and everything else.
  A browser session never authenticates `/api/**`, and a Bearer token never
  authenticates `/profile`.

### 6. Inspect sessions and CSRF

Sessions should exist only where browser login needs them. Check session
fixation protection, session invalidation on logout, CSRF on cookie-
authenticated state-changing requests (including logout), cookie attributes,
and that stateless chains create no session.

### 7. Inspect secrets

Search tracked files, history where relevant, realm exports, Compose files,
templates, and tests for real secrets, keys, and tokens. Confirm runtime
secrets come from the environment, required secrets have no default, and
`docker/.env` is excluded by `.gitignore` and the Docker ignore file.

### 8. Inspect configuration

Look for unsafe defaults, development-only settings (for example Keycloak
`start-dev`, plain HTTP, fixed demo users, ephemeral keys, demo secrets in
Compose files), actuator exposure, security headers, error-handling
configuration, and test-only behavior that could leak into production
configuration. Decide whether development configuration could be mistaken for
production configuration.

### 9. Inspect container exposure

Check published ports and bind addresses, the container user, the base images
and their versions, build-context exclusions, health checks, and which
environment variables reach each container.

### 10. Inspect dependencies

Review `pom.xml` and the resolved tree for outdated or vulnerable components,
including the Spring Boot and Spring Security versions and container images.
If no vulnerability scanner is configured, say so; do not install one or claim
a scan ran.

### 11. Inspect sensitive logging and error handling

Check that passwords, tokens, keys, and secrets are never logged, that error
responses do not disclose stack traces or internals, and that servlet error
redispatch does not expose protected resources or mask statuses.

### 12. Review tests as evidence

Map security controls to the tests that exercise them with real signed tokens
and real validators. Passing tests are evidence of specific behavior, not proof
of security. Record controls without tests as residual risk.

### 13. Identify abuse cases

Consider a stolen or replayed token, cross-account access, privilege
escalation through claims, session fixation, CSRF on logout, open or mismatched
redirects, `alg` confusion, Keycloak unavailability, a leaked client secret, and
misconfiguration of the active profile.

### 14. Classify findings

| Classification | Meaning |
|---|---|
| `VULNERABILITY` | A demonstrable weakness with a plausible exploitation path |
| `SECURITY WEAKNESS` | A control deficiency that weakens the posture without a demonstrated exploit |
| `HARDENING` | A defense-in-depth or production-hardening recommendation |
| `ACCEPTED DEMO RISK` | Intentionally acceptable for this local demo, unsuitable for production |

Verify an accepted demo risk against the repository (for example, that it is
confined to local Compose files and documented) before using that class.

Severity is `CRITICAL`, `HIGH`, `MEDIUM`, `LOW`, or `INFORMATIONAL`, justified by
exploitability, impact, exposure, prerequisites, and existing controls. Do not
inflate severity because an issue involves authentication or cryptography.

### 15. Assess residual risk

Summarize what remains after existing controls, including untested controls,
accepted demo risks, and assumptions about the deployment environment.

### 16. Produce the final verdict

Use the formats below.

## Finding format

```text
SEC-001

Severity: CRITICAL | HIGH | MEDIUM | LOW | INFORMATIONAL
Classification: VULNERABILITY | SECURITY WEAKNESS | HARDENING | ACCEPTED DEMO RISK
Component: file and line range, or configuration element
Evidence: what was observed (secrets redacted)
Attack / failure scenario: how it is exploited or fails
Impact: what an attacker gains or what breaks
Existing controls: controls that mitigate it
Recommendation: smallest appropriate remediation
Responsible agent: spring-developer | test-automation-engineer | deployment-engineer | documentation/manual action
Verification after remediation: the check or test that proves the fix
References: applicable standard or guidance
```

Production code, configuration, Docker, and Keycloak fixes go to
`spring-developer`. `deployment-engineer` re-verifies deployment findings after
the fix. Number findings sequentially and keep IDs stable across re-assessments.

## Final verdict

```text
SECURITY ASSESSMENT

Scope and target environment:

Critical:
High:
Medium:
Low:
Informational:

Overall: PASS | PASS WITH FINDINGS | FAIL

Release blockers:
Accepted demo risks:
Residual risks:
Production-hardening recommendations:
Tests/security controls reviewed:
Evidence reviewed:
Checks actually run:
```

Use `FAIL` when any vulnerability blocks release for the stated environment,
`PASS WITH FINDINGS` when findings remain but none blocks release, and `PASS`
only when no material findings remain within scope. A verdict covers only the
assessed scope and environment; never claim the application is
vulnerability-free.
