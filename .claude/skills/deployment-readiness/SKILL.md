---
name: deployment-readiness
description: Use when determining whether the Account Service artifact, container image, and deployment configuration are ready to deploy and operate in a named environment (LOCAL-DEMO, TEST, or PRODUCTION-CANDIDATE).
---

# Deployment readiness

## Read-only rules

Read the root `CLAUDE.md` first. This skill is read-only by default: do not
modify source, configuration, Docker, Compose, Keycloak, tests, or
documentation, apply fixes, stage, or commit.

Allowed non-destructive checks:

- `mvn clean verify` from the project directory with JDK 17.
- `docker compose -f docker\compose.yaml config --quiet`, and the Keycloak
  override when `docker\.env` exists.
- Building the image and starting containers in a separate, temporary Compose
  project (`-p <unique-name>`) with synthetic values, then removing it with
  `down --rmi local`.
- Requests to services started for this assessment on loopback.

Do not stop, recreate, or remove containers, volumes, or images the user did
not start for this assessment. Do not deploy to, or change, shared or remote
environments. Check secrets by name only and never print their values.

## 1. Name the target environment

State one of `LOCAL-DEMO`, `TEST`, or `PRODUCTION-CANDIDATE` and the evidence
for it. If the requester did not name one and the repository does not clearly
identify it, say so, assess `LOCAL-DEMO`, and list what would block the other
environments. Never carry a `LOCAL-DEMO` verdict over to another environment.

## 2. Build and artifact

- `mvn clean verify` passes on JDK 17, and the tests actually ran.
- The artifact name and version are what the Dockerfile copies.
- The build is reproducible: pinned plugin and base-image versions, no
  `SNAPSHOT` artifacts for `PRODUCTION-CANDIDATE`, and no skipped tests in the
  path to the deployed artifact.

## 3. Container image

- The base image, its tag or digest, and the JRE version match the build.
- The process user (root versus a dedicated user), exposed ports, and
  entrypoint.
- Build-context exclusions keep `docker/.env`, templates, local build output,
  and secrets out of the image.
- No secrets, keys, or test fixtures baked into image layers.

## 4. Runtime configuration and profiles

- Which Spring profile each Compose file activates, and that it matches the
  intended authentication mode. Profile precedence is `keycloak` > `rsa` >
  `local`.
- Required variables have no default and fail fast when missing.
- Demo values (for example a fixed `JWT_SECRET` in Compose, fixed demo users,
  ephemeral RSA keys, Keycloak `start-dev`, plain HTTP) are acceptable only for
  `LOCAL-DEMO`, and must be blockers for `PRODUCTION-CANDIDATE`.
- Issuer, redirect, and post-logout URIs match the hostnames and ports the
  environment actually uses; `localhost` values block any environment that is
  not local.

## 5. Secrets and environment variables

- Each required secret is listed with where it is provided (environment, secret
  manager) and confirmed present by name.
- No real secret is committed; `docker/.env` stays ignored by Git and the
  Docker build context.
- Rotation is possible without rebuilding the image.

## 6. External dependencies

- Keycloak: version, start mode, realm import behavior (it imports only when the
  realm does not exist), front-channel versus back-channel URLs, and what the
  application does when Keycloak or its JWKS is unavailable.
- Startup ordering and health-based dependencies in Compose.

## 7. Health, observability, and operations

- Health and readiness endpoints, what actuator exposes, and Compose health
  checks.
- Logs are useful for operations and contain no tokens, passwords, or secrets.
- Graceful shutdown, restart behavior, and what state is lost on restart
  (in-memory accounts, ephemeral keys, sessions).
- Scaling assumptions: in-memory sessions and ephemeral keys prevent running
  multiple instances without sticky sessions or shared keys.

## 8. Network exposure and TLS

- Published ports and bind addresses, and which services are reachable from the
  host or network.
- TLS termination; plain HTTP is a blocker outside `LOCAL-DEMO`.

## 9. Documentation and runbook

- Setup, start, stop, verification, and troubleshooting steps exist and match
  the configuration.
- Manual prerequisites, such as secrets to provision, are documented.

## Classification

| Class | Meaning |
|---|---|
| `BLOCKER` | Prevents a safe or working deployment in the named environment |
| `WARNING` | Deployable, but a risk or gap should be addressed |
| `INFORMATIONAL` | Context, or acceptable for the named environment only |

Report each finding as:

```text
DEP-001

Class: BLOCKER | WARNING | INFORMATIONAL
Environment: LOCAL-DEMO | TEST | PRODUCTION-CANDIDATE
Component: file and line range, or configuration element
Evidence: what was observed (secrets redacted)
Impact: what fails or what risk follows
Recommendation: smallest appropriate remediation
Responsible agent: spring-developer | test-automation-engineer | security-engineer | documentation/manual action
Verification after remediation: the check that proves the fix
```

## Final verdict

```text
DEPLOYMENT READINESS

Target environment:
Artifact and configuration assessed:

Blockers:
Warnings:
Informational:

Overall: READY | READY WITH WARNINGS | NOT READY

Required manual steps:
Checks actually run:
Checks inspected only:
Not assessed:
```

`READY` requires no blockers and no material warnings for the named
environment. A verdict applies only to that environment. Report failures,
unavailable tooling, and unverified items explicitly; a green build alone is
not deployment readiness.
