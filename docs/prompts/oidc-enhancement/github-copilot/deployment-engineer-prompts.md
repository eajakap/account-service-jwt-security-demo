# Deployment Engineer Prompts

**Environment:** GitHub Copilot

## Prompt 1 — LOCAL-DEMO deployment-readiness assessment
**Status:** RECONSTRUCTED
**Purpose:** Gate the validated OIDC application for local deployment without conflating it with production readiness.

### Prompt
Perform the final deployment-readiness assessment of the current uncommitted Account Service changes for target `LOCAL-DEMO`. Remain read-only.

Assess build readiness, deployable JAR, Dockerfile/image assumptions, base and merged Compose configuration, required environment-variable names and secret delivery, Keycloak dependency/readiness, browser vs Docker-network URLs, host ports, Actuator health, observability, security-gate results, rollback/recovery, documentation, test/verification evidence, and production gap analysis. Distinguish BUILD SUCCESS, APPLICATION STARTED, APPLICATION HEALTHY, and DEPLOYMENT READY. Classify findings as BLOCKER, WARNING, IMPROVEMENT, or ACCEPTED DEMO LIMITATION. Never print secret values. Do not modify files/containers or commit/push.

## Prompt 2 — Targeted DEP-001 re-verification
**Status:** RECONSTRUCTED
**Purpose:** Close the wildcard host-port exposure warning after live loopback validation.

### Prompt
Perform a targeted read-only re-verification of DEP-001 for LOCAL-DEMO.

Verify Account Service is configured and live-published only on `127.0.0.1:8080`, Keycloak only on `127.0.0.1:8180`, no wildcard/IPv6 wildcard mapping is introduced by the merged Compose configuration, container-internal networking remains unchanged, back-channel calls still use `keycloak:8080`, Keycloak health/dependency behavior is unchanged, browser URLs/redirects remain valid, the CLI callback is unaffected, no secret changed, and documentation remains accurate. Return CLOSED/PARTIAL/OPEN and whether final human Git review may proceed. Do not modify files or containers.

## Prompt 3 — Final deployment verification
**Status:** RECONSTRUCTED
**Purpose:** Final deployment gate after test, code-review, security, SEC-001, and DEP-001 closure.

### Prompt
Perform the final read-only deployment verification against the exact current uncommitted tree for LOCAL-DEMO. Verify build/test evidence, artifact, Dockerfile, Compose/merged Compose, current running-container state, loopback bindings, DEP-001 closure, Keycloak health, Account Service runtime state, `keycloak:8080` internal networking, localhost browser URLs, environment-variable names, ignored `docker/.env`, health/readiness, SEC-001 deployment implications, security-gate status, documentation, and accepted demo limitations. Return READY/READY WITH WARNINGS/NOT READY and whether the project is ready for final human Git review. Do not modify or push.
