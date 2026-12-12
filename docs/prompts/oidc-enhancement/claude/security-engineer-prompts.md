# Security Engineer Prompts

**Environment:** Claude

## Prompt 1 — Full OIDC security assessment
**Status:** RECONSTRUCTED
**Purpose:** Independently assess vulnerabilities, weaknesses, hardening needs, and accepted demo risks.

### Prompt
Perform an independent read-only security assessment of the current uncommitted Account Service OIDC changes.

Assess OAuth2/OIDC Authorization Code + PKCE, state/nonce, confidential-client authentication, redirect handling, ID Token signature/issuer/audience/azp/time validation, replay, UserInfo subject consistency, OIDC logout, JWT Resource Server validation, authorization/BOLA/IDOR, OIDC-session vs Bearer-API isolation, sessions/CSRF, Keycloak, secrets, Docker/network boundaries, dependencies/configuration, and sensitive logging.

Use recognized guidance where applicable. Classify findings as VULNERABILITY, SECURITY WEAKNESS, HARDENING, or ACCEPTED DEMO RISK; use CRITICAL/HIGH/MEDIUM/LOW/INFORMATIONAL severity without inflation. Report evidence, attack/failure scenario, impact, controls, recommendation, owner, and verification. Remain read-only and never print real secrets/tokens.

## Prompt 2 — Targeted SEC-001 re-verification
**Status:** RECONSTRUCTED
**Purpose:** Close the ID-token logging finding after remediation and regression testing.

### Prompt
Perform a targeted read-only re-verification of SEC-001.

Original finding: Spring Security DEBUG logging caused `DefaultRedirectStrategy` to log the complete OIDC logout redirect including `id_token_hint`.

Verify the checked-in `DefaultRedirectStrategy: INFO` override prevents the leak while broader Spring Security diagnostics remain available; OIDC login/logout behavior is unchanged; the ID token is still correctly sent to Keycloak but not logged; the regression test checks the security outcome rather than a logger property; the test detects recurrence; and no new sensitive logging path exists.

Return status CLOSED, PARTIALLY REMEDIATED, or OPEN, residual risk, effect on the prior verdict, LOCAL-DEMO decision, and readiness for deployment review. Do not modify files.

## Prompt 3 — Final security gate
**Status:** RECONSTRUCTED
**Purpose:** Reassess the exact final working tree after completed testing/code review and DEP-001 remediation.

### Prompt
Perform the final read-only security assessment of the exact current uncommitted tree. Treat the final passing test/code-review results as evidence, not proof. Re-check OIDC/JWT trust boundaries, authorization, session/CSRF/logout, Keycloak, secrets/logging, SEC-001 closure, Docker/network exposure after DEP-001, and accepted LOCAL-DEMO risks. Confirm whether any Critical/High/Medium/Low finding remains and state the LOCAL-DEMO security decision. Do not modify, commit, or push.
