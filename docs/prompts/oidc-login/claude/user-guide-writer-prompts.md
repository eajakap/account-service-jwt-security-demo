# Claude - User Guide Writer Prompt Archive

## Platform
Claude Code

## Agent
`user-guide-writer`

## Enhancement
OpenID Connect browser login through Keycloak, alongside the existing JWT resource server.

## Scope
Documentation audit and synchronization after the application stabilized.

## Provenance
Every prompt below is classified **EXACT**: the text is copied from the user messages recorded in Claude Code session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`. Timestamps are UTC from that record. Prompt numbers (P1-P15) follow the timeline in [the README](../README.md).

## P13 - First full documentation audit and synchronization

- **Classification:** EXACT
- **Source:** session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`, user message at 2026-12-11T23:26:29Z
- **Context:** First use of the agent created in P12.
- **Outcome reported by Claude:** COMPLETE WITH GAPS. Corrected a false troubleshooting claim (login failures are logged only at TRACE), documented the loopback ports and the SEC-001 logging change, and completed the README API section. Reported stale guidance in two skills as outside its scope.
- **Note:** The prompt as received ends mid-sentence. It is archived exactly as received and has not been completed or reconstructed; the reply stated which parts were filled in by judgement.

```text
Perform the first full documentation audit and synchronization of the current account-service project.

Follow:
- CLAUDE.md
- docs/agents/user-guide-writer.md
- .claude/skills/application-documentation/SKILL.md
- applicable repository/Copilot instructions

You may edit DOCUMENTATION ONLY.

Do not modify:
- src/**
- pom.xml
- application*.yml
- Dockerfile
- Docker Compose files
- Keycloak realm/configuration
- .env files
- tests
- production configuration

Do not commit or push.

==================================================
OBJECTIVE
==================================================

Bring the user-facing, developer-facing and operator-facing documentation into sync with the FINAL validated application.

Do not redesign the documentation unnecessarily.

Prefer updating the existing canonical document for each topic rather than duplicating information.

Primary documents:

- README.md
- docs/DESIGN.md
- docs/Keycloak-User-Guide.md
- relevant docs/workflows/**

Inspect other documentation if it contains application behavior that may now be stale.

==================================================
VALIDATED BASELINE
==================================================

The current application has completed the final validation pipeline:

TEST
- PASS
- mvn clean verify: BUILD SUCCESS
- 202 tests
- 0 failures
- 0 errors
- 0 skipped
- 35 OIDC tests

CODE REVIEW
- PASS WITH FINDINGS
- no Blocker, Major or Minor findings
-
```
