# Claude - Test Automation Engineer Prompt Archive

## Platform
Claude Code

## Agent
`test-automation-engineer`

## Enhancement
Independent automated-test audit of the Keycloak integration.

## Prompt - Independent audit

```text
Use the test-automation-engineer agent to independently audit the current uncommitted Keycloak integration.

Do not assume the spring-developer tests or conclusions are sufficient. Do not modify production code. Report production defects rather than silently fixing them. Do not commit.

Inspect all tracked/untracked changes, KeycloakSecurityConfig, application-keycloak.yml, @Profile expressions, AccountController, realm import, Compose files, ignore files, README/DESIGN/CLAUDE, TestJwksServer, all Keycloak tests, and affected local/RSA tests.

Validate:
- keycloak-only security for every profile combination containing keycloak
- no local/RSA issuer/encoder/login beans in keycloak mode
- no fallback to HMAC/RSA
- real RS256 signature verification and failures for bad signature/kid/alg/HMAC/malformed/missing token
- exp/nbf timing, issuer, audience, JWKS unavailability
- strict customer_id type/format with no sub/preferred_username/query/header fallback
- scope, USER/ADMIN mapping, ignored built-in/client/RSA-style roles
- ADMIN scope/ownership behavior
- ajay/john/admin ownership
- public/admin/account endpoints and absence of token issuers
- sanitized realm security, PKCE-only client, audience/customer_id mappers, fullScopeAllowed=false
- Docker credentials, health, issuer/JWKS networking and base-workflow preservation
- test quality, deterministic execution, no Docker dependency, no crypto mocking, profile test discovery
- existing local/RSA regression behavior

Run focused tests, then `mvn clean verify`, report actual counts/results and JaCoCo totals. Validate both Compose configurations with temporary gitignored values. Do not repeat live Keycloak smoke testing unless a discrepancy requires it.

Return inspected files/tests, behavior-to-test map, sufficient coverage, material gaps, tests changed, defects, doc mismatches, realm/Docker findings, commands/results, remaining risks, and ready/not-ready recommendation.
```
