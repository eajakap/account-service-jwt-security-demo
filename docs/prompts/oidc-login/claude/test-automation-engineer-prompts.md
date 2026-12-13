# Claude - Test Automation Engineer Prompt Archive

## Platform
Claude Code

## Agent
`test-automation-engineer`

## Enhancement
OpenID Connect browser login through Keycloak, alongside the existing JWT resource server.

## Scope
Independent OIDC test validation, fixture isolation, the SEC-001 regression test and the final test gate.

## Provenance
Every prompt below is classified **EXACT**: the text is copied from the user messages recorded in Claude Code session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`. Timestamps are UTC from that record. Prompt numbers (P1-P15) follow the timeline in [the README](../README.md).

## P2 - Independent OIDC validation

- **Classification:** EXACT
- **Source:** session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`, user message at 2026-12-11T21:46:02Z
- **Context:** Follows P1. Its baseline also cites a manual browser validation performed by the human.
- **Outcome reported by Claude:** No production defect found. Added 17 negative-path tests (ID-token claim and signature failures, missing ID token, UserInfo subject mismatch, token-endpoint and authorization errors, callback replay, session fixation, state/nonce/PKCE freshness, GET-logout confirmation). `mvn clean verify`: 200 tests, 0 failures.
- **Note:** The prompt as received ends mid-sentence. It is archived exactly as received and has not been completed or reconstructed; the reply stated which parts were filled in by judgement.

```text
Independently validate the OpenID Connect (OIDC) enhancement that was just implemented for this Account Service project.

This is a testing and verification task. Do not redesign the implementation and do not modify production code unless you first identify and clearly report a genuine production defect that prevents correct testing.

Before doing any work:

1. Read and follow all project-specific testing instructions, including:
   - CLAUDE.md
   - docs/agents/test-automation-engineer.md
   - .claude/skills/spring-test-automation/SKILL.md
   - any applicable repository-level Copilot instructions

2. Inspect the current working tree and existing implementation before changing anything.

3. Read the current production OIDC implementation, especially:
   - pom.xml
   - src/main/resources/application-keycloak.yml
   - KeycloakOidcLoginConfig.java
   - KeycloakSecurityConfig.java
   - OidcProfileController.java
   - OidcProfileResponse.java
   - docker/compose.keycloak.yaml
   - docker/keycloak/account-demo-realm.json

4. Inspect all existing security and authentication tests before writing additional tests.

Context:

The spring-developer agent added OpenID Connect browser login through Keycloak while preserving the existing OAuth2 Resource Server behavior.

The intended security architecture is:

A. OAuth2 Resource Server
   - /api/** continues to use Bearer JWT authentication.
   - Existing role/scope authorization remains unchanged.
   - Existing account/customer ownership authorization remains unchanged.
   - Existing 200, 401 and 403 behavior must remain unchanged.
   - API authentication must remain stateless.

B. OpenID Connect Client
   - Browser authentication uses Keycloak.
   - Authorization Code flow is used.
   - PKCE S256 is required.
   - Spring Security oauth2Login is used.
   - /profile requires an authenticated OIDC user.
   - OIDC login uses a browser session.
   - OIDC logout terminates the local application session and redirects through Keycloak logout.
   - OIDC authentication must not authenticate /api/**.

The implementation uses two Spring Security filter chains:

1. OIDC browser chain, @Order(1)
   - /oauth2/**
   - /login/**
   - /profile
   - /logout

2. Existing OAuth2 Resource Server chain, @Order(2)
   - /api/**
   - all other routes handled by the existing resource-server configuration

The developer reports:
- spring-boot-starter-oauth2-client was added.
- A separate confidential Keycloak client named account-service-web was added.
- GET /profile returns only appropriate identity claims.
- Access tokens, ID tokens, refresh tokens and client secrets are not returned from /profile.
- KEYCLOAK_WEB_CLIENT_SECRET is required and must not be committed.
- Existing resource-server rules were not weakened.
- Existing tests were preserved.
- New KeycloakOidcLoginTests were added.
- The test JWKS server was extended to simulate the required OIDC endpoints.
- mvn clean verify reportedly passed 183 tests with 0 failures.

The following manual validation has also been performed successfully:

1. Docker Compose started Account Service and Keycloak successfully.
2. Keycloak reported healthy.
3. GET /actuator/health returned UP.
4. Opening http://localhost:8080/profile redirected to Keycloak.
5. Keycloak displayed the account-demo login page for client account-service-web.
6. Login succeeded.
7. /profile returned:
   - subject
   - preferredUsername
   - email
   - givenName
   - familyName
8. No tokens were exposed in the /profile response.
9. While authenticated through the OIDC browser session, opening /api/accounts returned HTTP 401.
10. GET /logout displayed Spring Security's logout confirmation page.
11. Completing logout returned the browser to /login.
12. Requesting /profile after logout redirected to the Keycloak login page again.

Your task is to independently verify that the automated test suite adequately proves this architecture and behavior.

Testing requirements:

1. Regression testing

Run the complete existing test suite.

Verify that all pre-existing JWT authentication and authorization behavior still passes.

Pay particular attention to:
- successful Bearer authentication
- missing Bearer token -> 401 where appropriate
- insufficient authority -> 403
- account/customer ownership restrictions
- role/scope restrictions
- issuer validation
- audience validation
- expiration validation
- signature validation
- profile isolation

Do not weaken or delete an existing assertion merely to make the suite pass.

2. OIDC authorization request

Verify the automated tests prove that requesting the protected OIDC resource initiates the correct authorization flow.

Check that the authorization request contains or correctly enforces, as applicable:
- response_type=code
- correct client ID
- correct redirect URI
- openid scope
- state
- nonce
- PKCE code challenge
- PKCE S256

Do not write brittle assertions against incidental URL parameter ordering.

3. Authorization Code exchange

Verify that tests adequately exercise the callback:

/login/oauth2/code/keycloak

Validate the code exchange behavior.

Confirm testing covers the confidential client authentication mechanism and PKCE verifier/challenge relationship.

Do not expose the client secret in test output.

4. ID Token validation

Verify negative tests exist for important ID Token validation failures.

At minimum assess coverage for:
- invalid
```

## P4 - TestJwksServer stale-state remediation

- **Classification:** EXACT
- **Source:** session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`, user message at 2026-12-11T22:11:16Z
- **Context:** Responds to a LOW finding from the GitHub Copilot code-reviewer (not archived here).
- **Outcome reported by Claude:** Made per-login OIDC state one-shot (token response consumed by exactly one exchange; UserInfo bound to a unique access token) with a deterministic reset before each test. Test code only. Focused tests 34/34; full suite 201 tests, 0 failures.

```text
Address the LOW test-isolation finding reported by code-reviewer in TestJwksServer.

Follow:
- CLAUDE.md
- docs/agents/test-automation-engineer.md
- .claude/skills/spring-test-automation/SKILL.md

Finding:

TestJwksServer is a JVM-wide singleton and retains mutable OIDC token-response/error state. Current tests reset the fixture appropriately and no current failure exists, but stale state could affect future tests or parallel execution.

Your task:

1. Inspect TestJwksServer and KeycloakOidcLoginTests before changing anything.

2. Determine whether mutable one-shot OIDC test state can leak between requests or tests, particularly:
   - next ID token
   - next UserInfo response
   - next token-endpoint error
   - recorded token requests
   - any other mutable per-login state

3. Make the smallest test-only change needed to improve isolation.

4. Prefer one-shot behavior where appropriate:
   - state configured for the "next" request should be atomically consumed by that request rather than remaining available indefinitely.

5. Ensure reset behavior is deterministic between tests.

6. Do not modify production code.

7. Do not weaken existing assertions.

8. Preserve all existing OIDC negative-path tests and cryptographic validation.

9. Consider future parallel/reordered test execution, but do not perform a broad redesign unless necessary.

Validation:

Run the focused OIDC tests first.

Then run:

mvn clean verify

Report:
- exact files changed
- mutable state that could previously persist
- how isolation was improved
- focused OIDC test result
- full-suite test count/failures/errors/skips
- whether any production files changed
- git diff summary

Do not commit or push.
```

## P7 - SEC-001 sensitive-log regression test

- **Classification:** EXACT
- **Source:** session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`, user message at 2026-12-11T22:28:55Z
- **Context:** Implements the regression-test hand-off from P6.
- **Outcome reported by Claude:** Added `loginAndLogoutNeverWriteTokensCodesOrSecretsToTheLog` using `OutputCaptureExtension`. A negative control (command-line DEBUG override, no file change) made it fail as intended. Full suite 202 tests, 0 failures.
- **Note:** The prompt as received ends mid-sentence. It is archived exactly as received and has not been completed or reconstructed; the reply stated which parts were filled in by judgement.

```text
Add an automated regression test for security finding SEC-001: OIDC tokens must not appear in application logs during login/logout.

Follow:
- CLAUDE.md
- docs/agents/test-automation-engineer.md
- .claude/skills/spring-test-automation/SKILL.md
- applicable repository/Copilot instructions

Do not modify production code unless you discover a genuine production defect. If you find one, stop and report it for spring-developer.

CONTEXT

SEC-001 was caused by:

logging.level.org.springframework.security: DEBUG

Spring Security's DefaultRedirectStrategy logged the complete OIDC logout redirect URL, including the signed ID token in:

id_token_hint=<ID token>

spring-developer remediated this by adding the narrow logger override:

org.springframework.security.web.DefaultRedirectStrategy: INFO

The broader Spring Security DEBUG logging remains intentionally available for troubleshooting.

Current baseline:
- KeycloakOidcLoginTests: 34 passing
- full suite: 201 tests
- 0 failures
- 0 errors
- 0 skipped
- security-engineer reported no Critical, High or Medium findings
- SEC-001 is the finding being regression-tested

TASK

Add the smallest maintainable automated regression test proving that sensitive OIDC values are not written to application output
```

## P10 - Final complete test verification

- **Classification:** EXACT
- **Source:** session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`, user message at 2026-12-11T22:53:34Z
- **Context:** Final test gate after P4, P6, P7 and P9.
- **Outcome reported by Claude:** PASS: `mvn clean verify` 202 tests, 0 failures, 0 errors, 0 skipped; `KeycloakOidcLoginTests` 35/35. No file changed.

```text
Perform the final complete test verification of the current uncommitted account-service working tree.

Follow CLAUDE.md, docs/agents/test-automation-engineer.md, .claude/skills/spring-test-automation/SKILL.md, and applicable repository instructions.

Do not modify production code. Do not commit or push.

This is the final test gate after all OIDC, SEC-001 logging, test-isolation, and DEP-001 loopback-binding changes.

Tasks:

1. Inspect the current git diff before testing.
2. Confirm no test has been weakened or disabled.
3. Run:
   mvn clean verify
4. Verify the complete JWT/resource-server regression suite.
5. Verify the complete OIDC suite, including:
   - Authorization Code + PKCE
   - state and nonce
   - ID-token validation
   - callback replay
   - UserInfo subject consistency
   - session/API isolation
   - CSRF logout
   - SEC-001 sensitive-log regression test
6. Confirm profile isolation still works.
7. Confirm TestJwksServer isolation behavior remains correct.
8. Inspect Surefire results.
9. Confirm no production file was changed by this test pass.

Expected baseline is currently 202 tests, but report the ACTUAL result rather than assuming that number.

Return:

FINAL TEST VERIFICATION

Overall: PASS | FAIL

Tests:
Failures:
Errors:
Skipped:
Build:

JWT/resource-server regression:
OIDC regression:
SEC-001 regression:
Test-fixture isolation:
Profile isolation:

Production files changed by this assessment:
Unexpected findings:
Required action before code review:
git status/diff summary:

Do not commit or push.
```
