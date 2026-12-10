---
name: spring-test-automation
description: Use when creating, updating, diagnosing, or reviewing automated tests for this Spring Boot application.
---

# Spring test automation

## Preparation

Read the root `CLAUDE.md`, `pom.xml`, and existing tests before adding coverage.
Reuse current dependencies and conventions. Consult `docs/DESIGN.md` for
authentication flows, profile behavior, and known error-handling limitations.

## Select the test level

- Pure Java logic: JUnit 5 and Mockito
- MVC and security behavior: MockMvc with Spring Security Test
- Application wiring and profile isolation: `SpringBootTest`
- Persistence behavior: focused database test, only when persistence exists
- Complete authentication flow: integration test with real signed JWTs

Use the smallest level that exercises the behavior. Account storage is currently
in memory; do not introduce a database or repository just for testing.
Use a full Spring context only when necessary.

## Required method

1. Identify the changed behavior and the relevant authentication mode.
2. List happy paths, failures, validation cases, and authorization boundaries.
3. Reuse existing test conventions and choose the smallest suitable test level.
4. Implement deterministic tests that assert observable behavior.
5. Run targeted tests.
6. Run `mvn clean verify` from the project directory using JDK 17.
7. Report actual results, assumptions, and remaining gaps.

For review-only work, inspect and run applicable existing tests without editing
files; report missing coverage instead of implementing it. Follow the root
documentation-only verification exemption where applicable.

## Security assertions

Cover the applicable outcomes:

| Scenario | Expected outcome |
|---|---|
| Public request without a token | 200 for the existing public GET endpoints |
| Missing authentication on a protected endpoint | 401 |
| Invalid authentication | 401 |
| Valid authentication | Endpoint-specific success, subject to authorization |
| Insufficient authority | 403 |
| Correct authority | Success only when all other checks, including ownership, pass |
| Invalid request | 400 when request validation is reached, subject to documented error redispatch behavior |

Never disable security filters merely to make a controller test pass. Do not
assume authentication alone grants resource access or that a public endpoint
ignores an invalid bearer token.

## JWT and profile coverage

For relevant changes, verify:

- Local token issuance for supported sample users and rejection of unsupported input.
- RSA login success, invalid credentials, missing bodies, and missing/blank fields.
- Signed token algorithm, subject, issuer, expiration interval, scope, and authorities.
- Account access for the owner and rejection for another user or unknown account.
- Account scope is enforced even for valid tokens.
- Missing, malformed, expired, wrong-signature, and wrong-issuer tokens are rejected as applicable.
- Public endpoints work without a token; admin access requires `ADMIN`.
- Admin authority does not bypass account ownership.
- Profile combinations `local`, `rsa`, and `local,rsa` register only the intended issuance/validation beans.
- RSA responses do not establish a security login session, and login responses prohibit caching.

Check issuer and audience enforcement where configured. RSA validates its
expected issuer; audience validation is not currently configured. Do not
silently add production validation as part of a test-only request.

## Test quality

- Use descriptive names and Arrange, Act, Assert.
- Use real RSA or HMAC encoders/decoders when verifying cryptographic integration. Mocked JWT authentication is not proof of signature validation.
- Use mocks for isolated collaborators, not for the security boundary under test.
- Avoid arbitrary sleeps; construct timestamps with sufficient margins for Spring's validation clock skew.
- Keep fixtures and assertions deterministic. Do not depend on test order or generated key bytes.
- Do not call external services. Loopback requests to an embedded test server are allowed when necessary.
- Do not weaken assertions, disable failing tests, or change production security to hide failures.
- Keep changes focused on tests unless production changes are explicitly requested.
- Do not retain generated token output, private keys, or real credentials.

MockMvc does not always reproduce a servlet container's error redispatch.
Use an embedded-server test when verifying container-level error handling;
do not assume a controller-level assertion proves the status seen by a real
client when `/error` is secured.

## Execution and reporting

Run commands from the project directory:

```powershell
mvn "-Dtest=TokenControllerTest,TokenControllerMvcTests" test
mvn "-Dtest=RsaAuthenticationTests,RsaProfileIsolationTests" test
```

Run only the relevant selection first, followed by:

```shell
mvn clean verify
```

For review-only work, choose existing checks appropriate to the review scope.
Do not install tooling or add coverage dependencies without a task requirement.
Claim coverage reports or thresholds only if configured and actually executed.

Report changed test files, scenarios covered, commands actually run, results,
and important remaining gaps. State failures, unavailable tooling, and
unverified behavior explicitly. Do not claim tests passed unless they completed
successfully. Do not commit unless explicitly requested.
