# User Guide Writer Prompts

**Environment:** Claude

## Prompt 1 — Create the user-guide-writer agent
**Status:** RECONSTRUCTED
**Purpose:** Add a documentation-only agent and reusable documentation methodology.

### Prompt
Add a specialized `user-guide-writer` agent using the repository's established three-layer architecture. Create the Claude and GitHub Copilot registrations, shared role document, and `application-documentation` skill. The agent may edit documentation only; it must not change source, tests, Maven, application configuration, Docker/Compose, Keycloak, or secrets.

Cover audiences including new users, developers, operators, security reviewers, and portfolio/interview reviewers. Define canonical documentation ownership, evidence-based writing, PowerShell vs Bash/WSL clarity, host vs Docker-network URLs, LOCAL-DEMO vs production requirements, secret protection, drift detection, and hand-offs to developer/test/security/deployment/review agents.

Integrate it into the workflow after deployment validation and before human Git approval. Do not commit or push.

## Prompt 2 — Full documentation audit and synchronization
**Status:** RECONSTRUCTED
**Purpose:** Synchronize the final validated OIDC behavior across canonical documentation.

### Prompt
Perform the first full documentation audit and synchronization of Account Service. Follow the user-guide-writer role and application-documentation skill. Edit documentation only.

Audit README, DESIGN, Keycloak User Guide, workflows, and any other behavior documentation against implementation/configuration/tests. Cover overview, quick start, profiles, JWT/RSA/HMAC, Keycloak access tokens, OIDC Authorization Code + PKCE, `/profile`, OIDC-session/Bearer-API isolation, roles/scopes/ownership, 401/403, logout, CSRF, Docker startup/shutdown, loopback ports, host vs Docker URLs, environment variables, health, testing, troubleshooting, LOCAL-DEMO limitations, production hardening, and six-agent workflow.

Document SEC-001's final logging protection and DEP-001's loopback-only bindings where useful. Do not copy real secrets or transient test counts into permanent docs. Prefer canonical ownership and cross-links over duplication. Report implementation discrepancies instead of silently changing application behavior. Run `git diff --check`; do not commit or push.
