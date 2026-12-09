---
name: secure-code-review
description: Use when reviewing Spring Boot, Spring Security, authentication, authorization, JWT, RSA key handling, or REST API changes.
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
4. RSA key handling
5. Secrets exposure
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
- Tokens and credentials are not leaked through logs, errors, tests, or documentation; intentional login/token responses are the exception for returning access tokens.

## Application-specific checks

- Account access requires both `SCOPE_accounts.read` and subject ownership; `ADMIN` must not bypass either.
- RSA authority conversion retains scopes and unprefixed `USER` / `ADMIN` authorities.
- Activating `rsa` disables HMAC configuration and passwordless local issuance, even alongside `local`.
- Stateless RSA security, HMAC session defaults, CSRF choices, and login-response caching remain intentional.
- Input validation, unknown resources, invalid credentials, and exception handling match the API contract.
- Relevant negative-path and profile-isolation tests exist and exercise the security boundary rather than mocking it away.

The fixed demo users, ephemeral RSA keys, passwordless local issuer, and lack of
audience validation are documented limitations. Distinguish existing limitations
from regressions in a change review. In a broader security review, report an
existing limitation when it creates a concrete risk within the stated scope;
documentation alone does not make an unsafe deployment acceptable.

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
