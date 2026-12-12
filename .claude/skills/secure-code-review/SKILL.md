---
name: secure-code-review
description: Use when reviewing Spring Boot, Spring Security, authentication, authorization, JWT, RSA key handling, Keycloak/OIDC login, or REST API changes.
---

# Secure code review

## Scope and evidence

Read the root `CLAUDE.md`, establish the requested scope, and inspect the diff,
relevant tests, and enough surrounding code to verify each issue. Consult
`docs/DESIGN.md` for the intended trust boundaries and profile behavior.

This skill is read-only: do not modify source, tests, configuration, or
documentation, apply automatic fixes, stage changes, or commit. Focused existing
tests may generate build output, but must not alter tracked files or application
data. If verification requires changes or dependency installation, report the
limitation rather than performing them.

## Review order

1. Authentication bypass
2. Authorization bypass
3. JWT verification
4. Key handling and OAuth2/OIDC flow integrity
5. Secrets exposure, including logging
6. Input validation
7. Error handling
8. Functional correctness
9. Test coverage
10. Maintainability

## JWT checks

Verify:

- Token signatures are validated with the intended algorithm and trusted key; unverified claims cannot drive access decisions.
- Expiration and applicable timestamp constraints are validated.
- Issuer and audience are validated when required by the trust boundary.
- RSA private keys are used for signing, not exposed or committed; public keys are used for verification.
- Key lifecycle, rotation, persistence, and multi-instance assumptions are consistent with the documented deployment.
- Claims contain no sensitive data, and token lifetimes are appropriate.
- Authorities are mapped explicitly without unintentionally granting privileges or losing required scopes.
- Public endpoints and matcher order are narrowly defined.
- Missing/invalid authentication on protected endpoints returns 401.
- Authenticated requests with insufficient authority return 403.
- Servlet error redispatch does not accidentally expose protected resources or obscure intended error responses.
- Tokens and credentials are not leaked through logs, errors, tests, or documentation; intentional login/token responses are the exception for returning access tokens. Check what DEBUG/TRACE logging records, including redirect URLs that carry tokens (for example `id_token_hint`), not only explicit log statements.

## Application-specific checks

- Account access requires both `SCOPE_accounts.read` and ownership by the verified authentication name (`sub` in `local`/`rsa`, `customer_id` in `keycloak`, with no fallback); `ADMIN` must not bypass either.
- Profile precedence is `keycloak` > `rsa` > `local`: activating `rsa` disables HMAC configuration and passwordless local issuance, and any combination with `keycloak` activates only Keycloak security.
- RSA authority conversion retains scopes and unprefixed `USER` / `ADMIN` authorities; Keycloak maps `scope` and only the realm roles `USER` and `ADMIN`.
- Keycloak access tokens are validated for signature, `exp`, the fixed issuer, the audience, and `customer_id`, with no fallback to another validator when JWKS is unavailable.
- In `keycloak` mode two `SecurityFilterChain`s stay separate: the ordered-first OIDC browser-login chain (`/oauth2/**`, `/login/**`, `/profile`, `/logout`; session-based, CSRF enabled) and the stateless Bearer chain for `/api/**` and all other paths. A browser session never authenticates the API, and a Bearer token never authenticates `/profile`.
- OIDC login uses Authorization Code with PKCE S256, `state`, and `nonce`; ID tokens are validated for signature, issuer, audience, timestamps, and nonce; issuer discovery is not used at startup.
- `/profile` returns identity claims only, never ID, access, or refresh tokens; logout is a CSRF-protected POST that redirects through the OIDC end-session endpoint.
- Stateless RSA and Keycloak API security, HMAC session defaults, CSRF choices, and login-response caching remain intentional.
- Input validation, unknown resources, invalid credentials, and exception handling match the API contract.
- Relevant negative-path and profile-isolation tests exist and exercise the security boundary rather than mocking it away.

The fixed demo users, ephemeral RSA keys, passwordless local issuer, the
absence of audience validation in the `local` and `rsa` profiles, and the local
Keycloak setup (`start-dev`, plain HTTP, no back-channel logout) are documented
limitations. Distinguish existing limitations from regressions in a change
review. In a broader security review, report an existing limitation when it
creates a concrete risk within the stated scope; documentation alone does not
make an unsafe deployment acceptable.

## Finding format

For each material finding include:

- Severity: Critical, High, Medium, or Low
- Location: file and line range
- Problem and triggering scenario
- Impact
- Recommended correction
- Confidence and material assumptions

Order findings by severity, then confidence. Do not report speculative findings
without supporting code evidence or inflate style preferences into defects.
Separate verified findings from open questions and test gaps.

Summarize whether the change appears safe within the reviewed scope. Report
which checks actually ran and any verification limits. If no material defects
are found, state: `No material defects found in the reviewed change.` Do not
claim the application is vulnerability-free.
