# Test Automation Engineer Prompts

**Environment:** Claude

## Prompt 1 — Independently validate the OIDC enhancement
**Status:** RECONSTRUCTED
**Purpose:** Prove OIDC behavior without weakening existing JWT/security tests.

### Prompt
Independently validate the OIDC enhancement. Read project testing instructions and inspect the current production implementation and existing tests first.

Run the full regression suite. Verify Authorization Code + PKCE S256, state, nonce, confidential-client code exchange, ID Token validation, `/profile`, browser-session/Bearer-API separation, session behavior, CSRF/logout, profile isolation, secret handling, and test independence. Do not weaken existing assertions or depend on a real Keycloak instance when the project's synthetic OIDC/JWKS infrastructure is appropriate.

After justified test-only improvements, run `mvn clean verify` and report actual tests/failures/errors/skips/build result. Do not fix production defects yourself; report them to `spring-developer`. Do not commit or push.

## Prompt 2 — Expand OIDC negative-path coverage
**Status:** RECONSTRUCTED
**Purpose:** Close gaps found during the independent test review.

### Prompt
Add targeted OIDC negative-path tests without changing production code. Cover missing/wrong issuer and audience, `azp`/multi-audience behavior, missing/invalid timestamps, nonce failures, unsigned/HS256/untrusted-signature ID tokens, missing ID token, UserInfo subject mismatch, token endpoint errors, authorization errors, callback replay, fresh state/nonce/PKCE per request, and session fixation. Assert the specific OAuth2 error code so failures cannot pass for incidental reasons.

## Prompt 3 — Fix TestJwksServer isolation
**Status:** RECONSTRUCTED
**Purpose:** Resolve the code-reviewer's LOW stale-state finding.

### Prompt
Address the LOW test-isolation finding in `TestJwksServer`.

Inspect `TestJwksServer` and `KeycloakOidcLoginTests`. Determine whether mutable one-shot OIDC state can leak between requests/tests, including next ID token, UserInfo, token errors, recorded token request, and other per-login state. Make the smallest test-only change needed. Prefer atomically consumed one-shot behavior; ensure deterministic reset between tests. Do not modify production code or weaken assertions.

Run focused OIDC tests, then `mvn clean verify`. Report files changed, state that could previously persist, how isolation improved, actual test counts, and git diff summary. Do not commit or push.

## Prompt 4 — Add SEC-001 logging regression test
**Status:** RECONSTRUCTED
**Purpose:** Make the token-log protection permanent.

### Prompt
Add an automated regression test for SEC-001: OIDC tokens must not appear in application logs during login/logout.

Prefer adding the test to `KeycloakOidcLoginTests` using Spring Boot `OutputCaptureExtension` if appropriate. Exercise the real synthetic OIDC flow: start login, complete code exchange, access `/profile`, perform CSRF-protected logout, verify logout behavior, and capture application output.

Assert that captured output does not contain the actual synthetic ID token, access token, OIDC client secret, or `id_token_hint`; where practical also cover refresh token, authorization code, and actual PKCE verifier. Avoid broad string checks. Ensure the test proves logging is really being captured. It must fail if `DefaultRedirectStrategy` is returned to DEBUG and recreates SEC-001. Do not change production code. Run focused tests then `mvn clean verify`.

## Prompt 5 — Final complete test verification
**Status:** RECONSTRUCTED
**Purpose:** Run the final test gate against the complete uncommitted tree.

### Prompt
Perform the final complete test verification after OIDC, SEC-001, test-isolation, and DEP-001 changes.

Inspect the current diff; confirm no test was weakened/disabled; run `mvn clean verify`; verify JWT/resource-server regression, the complete OIDC suite, SEC-001 regression, profile isolation, and TestJwksServer isolation behavior; inspect Surefire results; and confirm the assessment changes no production files. Report actual counts rather than assuming the previous baseline. Do not commit or push.
