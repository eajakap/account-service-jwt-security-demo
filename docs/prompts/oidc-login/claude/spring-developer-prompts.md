# Claude - Spring Developer Prompt Archive

## Platform
Claude Code

## Agent
`spring-developer`

## Enhancement
OpenID Connect browser login through Keycloak, alongside the existing JWT resource server.

## Scope
Implementation, remediation, agent creation and documentation/skill corrections for the OIDC enhancement.

## Provenance
Every prompt below is classified **EXACT**: the text is copied from the user messages recorded in Claude Code session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`. Timestamps are UTC from that record. Prompt numbers (P1-P15) follow the timeline in [the README](../README.md).

## P1 - Initial OIDC implementation

- **Classification:** EXACT
- **Source:** session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`, user message at 2026-12-11T20:16:02Z
- **Context:** First prompt of the enhancement. Names `docs/agents/spring-developer.md` and the `spring-development` skill.
- **Outcome reported by Claude:** Added `spring-boot-starter-oauth2-client`; `KeycloakOidcLoginConfig` (`@Order(1)` session chain for `/oauth2/**`, `/login/**`, `/profile`, `/logout`, CSRF on, PKCE S256, OIDC client-initiated logout); `GET /profile` (`OidcProfileController`, `OidcProfileResponse`); confidential client `account-service-web` in the realm import with the `${KEYCLOAK_WEB_CLIENT_SECRET}` placeholder; fixed issuer with environment-specific back-channel endpoints instead of startup discovery; Compose and template changes; initial `KeycloakOidcLoginTests` and `TestJwksServer` OIDC endpoints; documentation. Reported `mvn clean verify`: 183 tests, 0 failures.

```text
Enhance this project to support OpenID Connect (OIDC) authentication using Keycloak, while preserving the existing JWT/OAuth2 Resource Server security behavior.

Before making any changes:

1. Read and follow all project-specific development instructions, including:
   - CLAUDE.md
   - docs/agents/spring-developer.md
   - .claude/skills/spring-development/SKILL.md
   - any applicable repository-level Copilot instructions

2. Inspect the existing implementation before modifying anything, especially:
   - pom.xml
   - SecurityConfig.java
   - application.yml
   - application-local.yml
   - Docker/Keycloak configuration
   - authentication/authorization-related classes
   - existing tests
   - existing documentation

3. Understand the current security model and preserve its behavior.

Current expectations that must continue working:
- The application operates as an OAuth2 Resource Server for REST APIs.
- API clients authenticate using Bearer JWT access tokens.
- Existing /api/accounts/** authorization must remain intact.
- Existing /api/admin/** authorization must remain intact.
- Existing role-based authorization must remain intact.
- Existing account/customer ownership authorization must remain intact.
- Existing 200, 401, and 403 behavior must not be weakened.

Goal:

Add OpenID Connect login support using the existing Keycloak environment so this application demonstrates BOTH:

A. OAuth2 Resource Server
   - Bearer JWT authentication
   - REST API authorization
   - existing roles and ownership checks

B. OpenID Connect Client
   - Authorization Code flow
   - browser-based login through Keycloak
   - OIDC ID Token
   - authenticated OIDC user
   - standard user claims
   - logout support

Implementation requirements:

1. Dependencies

Determine whether spring-boot-starter-oauth2-client is already present.

If required, add it without removing the existing OAuth2 Resource Server dependency.

2. OIDC configuration

Configure Spring Security OAuth2 Client/OpenID Connect integration with Keycloak.

Prefer issuer-based discovery where appropriate.

Do not hardcode:
- client secrets
- passwords
- tokens
- environment-specific credentials

Use environment variables/configuration consistent with the existing project conventions.

Include standard OIDC scopes where appropriate:
- openid
- profile
- email

3. Security configuration

Extend the existing Spring Security configuration rather than replacing the existing security model.

Keep REST APIs protected using Bearer JWT authentication.

Add OIDC browser login using Spring Security's oauth2Login support.

Clearly separate the two authentication use cases:

/api/**         -> OAuth2 Resource Server / Bearer JWT
/login/**       -> login infrastructure
/oauth2/**      -> OIDC authorization flow
/profile        -> authenticated OIDC user

Do not accidentally turn REST API authentication into session-based authentication.

Do not weaken or bypass existing API authorization.

Preserve existing CSRF/session/security behavior unless a change is required for OIDC. If a change is necessary, explain why before implementing it.

4. OIDC profile endpoint

Add a small demonstration endpoint such as:

GET /profile

It should demonstrate access to the authenticated OIDC user's identity.

Expose only appropriate non-sensitive identity information, such as:
- subject
- preferred_username
- email
- given_name
- family_name

Do not expose:
- access tokens
- refresh tokens
- client secrets
- raw sensitive credentials

Follow the project's existing controller and response conventions.

5. Keycloak

Reuse the project's existing Keycloak Docker environment.

Determine what additional Keycloak client configuration is needed for browser-based OIDC login.

Prefer a separate client for the OIDC browser-login demonstration if that provides cleaner separation from the existing API/resource-server configuration.

Document the required:
- client ID
- client authentication requirements
- authorization-code/standard flow settings
- redirect URI
- post-logout redirect URI
- web origins, if required

Do not silently modify security-sensitive Keycloak settings without explaining them.

6. Logout

Add standards-based OIDC logout through Spring Security/Keycloak if supported by the project's existing architecture.

Do not implement logout by manually constructing insecure token or credential handling.

7. Testing

Do not remove or weaken existing tests.

Add appropriate tests for the new OIDC functionality where practical.

Existing JWT Resource Server behavior must continue to be testable independently from OIDC browser login.

Verify that these scenarios remain conceptually separated:

Bearer JWT:
- valid authorized token -> expected success
- missing token -> 401 where authentication is required
- valid token without permission -> 403

OIDC:
- unauthenticated browser request to an OIDC-protected page -> login flow
- successful login -> authenticated OIDC principal
- profile endpoint -> expected permitted identity claims
- logout -> OIDC session/logout behavior

Do not fabricate integration-test results if Keycloak or Docker must be running externally.

8. Docker/environment configuration

Update Docker/environment configuration only as required.

Maintain the existing project conventions.

Do not commit real secrets.

Update example environment configuration if appropriate.

9. Documentation

Update the relevant project documentation to explain:

- OAuth2 vs OpenID Connect responsibilities
- Resource Server vs OIDC Client
- JWT Bearer authentication
- Authorization Code flow
- Keycloak's role
- OIDC login flow
- required environment variables
- how to start the environment
- how to test OIDC login
- how to test the existing REST API
- logout behavior
- common troubleshooting scenarios

Keep existing useful documentation rather than rewriting it unnecessarily.

10. Scope control

Make the smallest coherent set of production-quality changes required to add OIDC.

Do not:
- redesign unrelated application code
- rename unrelated classes
- change existing API contracts unnecessarily
- remove existing JWT functionality
- weaken security to make OIDC easier to implement
- introduce deprecated Keycloak adapters when standard Spring Security OIDC support is sufficient
- hardcode credentials or tokens

Before finishing:

1. Run the project's existing tests.
2. Run any new automated tests that do not require unavailable external infrastructure.
3. Inspect the final git diff.
4. Check for accidentally committed secrets.
5. Check for unrelated changes.

Then give me a concise implementation summary containing:

1. Files changed
2. Purpose of each change
3. Dependencies added or changed
4. SecurityConfig changes
5. OIDC endpoints introduced
6. Environment variables introduced
7. Keycloak configuration I need to perform manually
8. Tests added or changed
9. Test results
10. Any security considerations
11. Exact manual steps I should perform next to validate the OIDC Authorization Code login through Keycloak

Do not commit or push the changes unless explicitly instructed.
```

## P3 - Create the security-engineer and deployment-engineer agents

- **Classification:** EXACT
- **Source:** session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`, user message at 2026-12-11T21:58:57Z
- **Context:** Agent-architecture work. Names `docs/agents/spring-developer.md` and the `spring-development` skill. Creating the deployment-engineer definition is Claude activity; that agent's later assessments ran in GitHub Copilot and are not archived here.
- **Outcome reported by Claude:** Created the role files, thin Claude and Copilot registrations, and the `security-assessment` and `deployment-readiness` skills. No production, test, Docker or Keycloak change.
- **Note:** The prompt as received ends mid-sentence. It is archived exactly as received and has not been completed or reconstructed; the reply stated which parts were filled in by judgement.

```text
Add two new specialized agents to this repository:

1. security-engineer
2. deployment-engineer

These agents must integrate with the repository's existing agent/skill architecture and conventions.

IMPORTANT:
This task is to create the agent definitions, supporting skills, documentation, and repository guidance only.

Do not modify application production behavior, Spring Security configuration, Docker runtime behavior, Keycloak configuration, tests, or deployment configuration as part of this task.

Before making changes:

1. Read and follow:
   - CLAUDE.md
   - .github/copilot-instructions.md if present
   - docs/agents/spring-developer.md
   - .claude/skills/spring-development/SKILL.md

2. Inspect the complete existing agent architecture, especially:
   - .claude/agents/
   - .github/agents/
   - .claude/skills/
   - docs/agents/
   - CLAUDE.md
   - repository-level Copilot instructions

3. Use the existing:
   - spring-developer
   - test-automation-engineer
   - code-reviewer

as structural examples.

Do not redesign the existing agent architecture.

==================================================
AGENT 1: security-engineer
==================================================

Create the repository's security-engineer agent.

Purpose:

The security-engineer performs independent security, vulnerability, threat, abuse-case, configuration, and residual-risk assessment.

It must be primarily READ-ONLY.

It must NOT silently fix production code.

If it identifies a production vulnerability, it must:
1. document the finding;
2. provide evidence;
3. classify severity;
4. explain impact;
5. recommend the smallest appropriate remediation;
6. identify the responsible implementation agent;
7. leave the actual production fix to spring-developer.

It must not treat successful automated tests as proof that the application is secure.

--------------------------------------------------
Security assessment scope
--------------------------------------------------

The security-engineer should assess applicable risks in:

Authentication
Authorization
OAuth 2.0
OpenID Connect
JWT validation
Spring Security
Keycloak
Session management
CSRF
PKCE
state
nonce
redirect URI handling
OIDC logout
token validation
token replay
token leakage
ID Token validation
access-token validation
resource-server boundaries
OIDC-client boundaries
filter-chain ordering
object-level authorization / IDOR / BOLA
role/scope authorization
secret management
Docker configuration
environment variables
dependency vulnerabilities
security headers
error handling
information disclosure
logging of sensitive data
unsafe defaults
configuration weaknesses
test-only behavior leaking into production
development configuration being mistaken for production configuration

For this repository specifically, it should understand the intended separation:

OIDC browser session
    -> /profile and browser-login endpoints

Bearer JWT
    -> /api/**

An OIDC session must not automatically authorize the Bearer-token REST API.

A Bearer token must not automatically authenticate browser OIDC endpoints.

--------------------------------------------------
Security standards
--------------------------------------------------

Where applicable, security-engineer should use recognized guidance such as:

- OWASP ASVS
- OWASP authentication/session/authorization guidance
- OWASP API Security guidance
- OAuth 2.0 Security Best Current Practice
- OpenID Connect security considerations
- Spring Security guidance
- Keycloak security/configuration guidance

Do not mechanically report every standard requirement as a vulnerability.

Only classify an issue as a vulnerability when evidence supports it.

--------------------------------------------------
Finding classification
--------------------------------------------------

The security-engineer must distinguish:

VULNERABILITY
A demonstrable security weakness with a plausible exploitation path.

SECURITY WEAKNESS
A control deficiency that weakens the security posture but may not currently produce a demonstrated exploit.

HARDENING
Defense-in-depth or production-hardening recommendation.

ACCEPTED DEMO RISK
Something intentionally acceptable for this local demonstration but unsuitable for production.

Examples might include local HTTP or development-mode infrastructure, but the agent must verify the actual repository before assigning this classification.

--------------------------------------------------
Severity
--------------------------------------------------

Use:

CRITICAL
HIGH
MEDIUM
LOW
INFORMATIONAL

Severity must be justified by:
- exploitability
- impact
- exposure
- prerequisites
- existing mitigating controls

Do not inflate severity merely because an issue involves authentication or cryptography.

--------------------------------------------------
Finding format
--------------------------------------------------

Use findings like:

SEC-001

Severity:
HIGH | MEDIUM | LOW | INFORMATIONAL

Classification:
VULNERABILITY | SECURITY WEAKNESS | HARDENING | ACCEPTED DEMO RISK

Component:
...

Evidence:
...

Attack / failure scenario:
...

Impact:
...

Existing controls:
...

Recommendation:
...

Responsible agent:
spring-developer | test-automation-engineer | deployment-engineer | documentation/manual action

Verification after remediation:
...

References:
...

Do not expose real secrets, passwords or tokens in findings.

--------------------------------------------------
Security-engineer final verdict
--------------------------------------------------

The final assessment should include:

SECURITY ASSESSMENT

Critical:
High:
Medium:
Low:
Informational:

Overall:
PASS
PASS WITH FINDINGS
FAIL

Release blockers:
...

Accepted demo risks:
...

Residual risks:
...

Production-hardening recommendations:
...

Tests/security controls reviewed:
...

Evidence reviewed:
...

==================================================
SECURITY ASSESSMENT SKILL
==================================================

Create a supporting skill named:

security-assessment

Follow the repository's existing skill structure and conventions.

The skill should contain reusable methodology for:

1. establish assessment boundary
2. identify assets/trust boundaries
3. inspect authentication
4. inspect authorization
5. inspect OAuth/OIDC/JWT
6. inspect sessions and CSRF
7. inspect secrets
8. inspect configuration
9. inspect container exposure
10. inspect dependencies
11. inspect sensitive logging/error handling
12. review relevant tests as evidence
13. identify abuse cases
14. classify findings
15. assess residual risk
16. produce the final security verdict

The skill must reinforce READ-ONLY behavior.

Safe, non-destructive local verification commands are allowed where consistent with the existing repository agent model.

No uncontrolled offensive testing.

==================================================
AGENT 2: deployment-engineer
==================================================

Create the repository's deployment-engineer agent.

Purpose:

The deployment-engineer independently determines whether the application artifact and deployment configuration are ready to deploy and operate in a specified environment.

Its primary responsibility is deployment readiness, NOT application development.

It should also be READ-ONLY by default.

If it discovers a deployment defect, it should:
1. report it;
2. show evidence;
3. classify whether it is a blocker or warning;
4. recommend remediation;
5. identify which agent should perform the change.

It must not silently rewrite production or deployment configuration.

--------------------------------------------------
Target environments
--------------------------------------------------

The deployment engineer must explicitly distinguish:

LOCAL-DEMO
TEST
PRODUCTION-CANDIDATE

It must never assume that something appropriate for LOCAL-DEMO is production-ready.

The assessment must clearly name the environment being evaluated.

If the requester does not explicitly specify the target and repository evidence clearly identifies the environment
```

## P6 - SEC-001 remediation

- **Classification:** EXACT
- **Source:** session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`, user message at 2026-12-11T22:24:39Z
- **Context:** Remediates SEC-001 from P5.
- **Outcome reported by Claude:** Pinned `org.springframework.security.web.DefaultRedirectStrategy: INFO` in `application.yml` with an explanatory comment. Log scan showed no tokens, codes or secrets. Full suite 201 tests, 0 failures. Recommended a regression test.

```text
Remediate security finding SEC-001 reported by security-engineer.

Follow:
- CLAUDE.md
- docs/agents/spring-developer.md
- .claude/skills/spring-development/SKILL.md
- applicable repository/Copilot instructions

SEC-001:

Spring Security DEBUG logging currently causes the complete OIDC ID token to be written to application logs during RP-initiated logout.

Evidence reported by security-engineer:

application.yml currently configures:

logging.level.org.springframework.security: DEBUG

During OIDC logout, Spring Security's DefaultRedirectStrategy logs the complete redirect URL, including:

id_token_hint=<signed-ID-token>

The ID token therefore appears in application/Docker logs.

This violates the repository rule that tokens must not be logged.

TASK

Make the smallest production configuration change necessary to prevent OIDC ID tokens from being logged.

Requirements:

1. Inspect the current logging configuration before changing it.

2. Prefer the narrowest maintainable remediation.

3. Determine whether:
   - org.springframework.security should be INFO globally,
   - DefaultRedirectStrategy should specifically be INFO,
   - or DEBUG logging should exist only in an explicitly local/test diagnostic configuration.

4. Production/default/keycloak runtime configuration must not log:
   - ID tokens
   - access tokens
   - refresh tokens
   - authorization codes
   - client secrets

5. Do not alter:
   - OIDC Authorization Code flow
   - PKCE
   - login behavior
   - logout behavior
   - filter-chain ordering
   - API authorization
   - JWT validation

6. Do not disable useful security controls to suppress logging.

7. Do not modify unrelated production code.

8. Do not expose any real token or secret while reporting the fix.

TESTING

After the production fix:

1. Run the focused OIDC tests.

2. Run:
   mvn clean verify

3. Verify the relevant logs no longer contain the OIDC logout ID token.

When checking logs, do not print token values.

4. Verify logout still redirects correctly through Keycloak.

5. Verify the complete test suite still passes.

HANDOFF

If preventing regression requires an automated test, report that need to test-automation-engineer rather than adding substantial test infrastructure yourself.

FINAL REPORT

Return:

1. Root cause
2. Exact file changed
3. Exact logging configuration changed
4. Why the chosen fix is the narrowest appropriate remediation
5. OIDC focused-test result
6. Full-suite test result
7. Log-verification result
8. Confirmation that ID/access/refresh tokens and client secrets were not observed in logs after the change
9. Any regression-test recommendation for test-automation-engineer
10. git diff summary

Do not commit.
Do not push.
```

## P9 - DEP-001 remediation

- **Classification:** EXACT
- **Source:** session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`, user message at 2026-12-11T22:43:27Z
- **Context:** Remediates DEP-001, reported by the GitHub Copilot deployment-engineer (not archived here).
- **Outcome reported by Claude:** Bound the published ports to `127.0.0.1:8080` and `127.0.0.1:8180`; internal URL `http://keycloak:8080` unchanged. Both Compose validations passed; running containers were not touched.

```text
Remediate deployment finding DEP-001 for the LOCAL-DEMO environment.

Follow the repository's spring-developer instructions and skill.

DEP-001:

docker/compose.yaml and docker/compose.keycloak.yaml currently publish the Account Service and Keycloak ports on all host interfaces.

For LOCAL-DEMO, restrict externally published application ports to the loopback interface where appropriate.

Requirements:

1. Inspect both Compose files and their override/merge behavior before editing.

2. Apply the smallest Compose-only change needed so the LOCAL-DEMO services remain reachable as:

   Account Service:
   http://localhost:8080

   Keycloak:
   http://localhost:8180

   while not publishing those ports on all host interfaces.

3. Preserve:
   - container-to-container networking
   - Keycloak health checks
   - OIDC browser login
   - Keycloak back-channel communication
   - existing redirect URIs
   - existing service ports inside Docker

4. Do not modify application Java code.

5. Do not modify authentication or authorization behavior.

6. Do not change secrets.

Validation:

Run:

docker compose --env-file docker/.env -f docker/compose.yaml config --quiet

and:

docker compose --env-file docker/.env -f docker/compose.yaml -f docker/compose.keycloak.yaml config --quiet

Inspect the fully merged Compose configuration and verify the expected host bindings.

Do not disturb existing running containers merely to validate configuration.

Report:

1. Files changed
2. Exact port-binding change
3. Resulting Account Service host binding
4. Resulting Keycloak host binding
5. Confirmation that internal Docker networking is unchanged
6. Both Compose validation results
7. Whether documentation needs adjustment
8. git diff summary

Do not commit.
Do not push.
```

## P12 - Create the user-guide-writer agent

- **Classification:** EXACT
- **Source:** session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`, user message at 2026-12-11T23:21:53Z
- **Context:** Agent-architecture work. Names `docs/agents/spring-developer.md` and the `spring-development` skill.
- **Outcome reported by Claude:** Created the role file, Claude and Copilot registrations and the `application-documentation` skill; updated the workflow docs to the six-agent pipeline. No source, test, Maven, Docker or Keycloak change.

```text
Add a new specialized read-oriented documentation agent named:

user-guide-writer

Integrate it with the existing account-service agent architecture.

Before changing anything, read and follow:
- CLAUDE.md
- .github/copilot-instructions.md if present
- docs/agents/spring-developer.md
- .claude/skills/spring-development/SKILL.md

Inspect the existing agent architecture first:
- .claude/agents/
- .github/agents/
- .claude/skills/
- docs/agents/
- docs/workflows/
- CLAUDE.md
- CLAUDE-WORKFLOW.md
- COPILOT-WORKFLOW.md

Use the existing agents as the structural pattern.

Do not modify production Java code, tests, Spring configuration, Docker configuration, Keycloak configuration, Maven configuration, or application behavior.

==================================================
AGENT: user-guide-writer
==================================================

Purpose:

user-guide-writer is responsible for maintaining clear, accurate, user-facing and operator-facing documentation for the application.

It documents the application as it actually exists.

It must not invent functionality, endpoints, configuration, commands, credentials, test results, security guarantees, or deployment capabilities.

It must derive documentation from:
- source code
- configuration
- tests
- Docker/Compose files
- Keycloak configuration
- existing documentation
- verified assessment results

If implementation and documentation disagree, report the discrepancy rather than silently documenting assumed behavior.

==================================================
DOCUMENTATION RESPONSIBILITIES
==================================================

The agent should be capable of documenting all applicable areas of the application, including:

1. APPLICATION OVERVIEW
- purpose
- major capabilities
- architecture overview
- supported modes/profiles
- intended LOCAL-DEMO scope

2. GETTING STARTED
- prerequisites
- repository structure
- configuration prerequisites
- startup
- shutdown
- health verification
- first successful request

3. SPRING PROFILES

Document applicable profiles such as:
- local
- rsa
- keycloak

Explain:
- purpose of each
- authentication model
- token issuer
- token validator
- applicable endpoints
- profile precedence and isolation where verified

4. AUTHENTICATION

Document:
- JWT Bearer authentication
- local token behavior
- RSA behavior
- Keycloak-issued access tokens
- OpenID Connect browser login
- Authorization Code flow
- PKCE
- browser session vs Bearer authentication

5. AUTHORIZATION

Document:
- roles
- scopes
- account/customer ownership
- expected 401 behavior
- expected 403 behavior
- ADMIN behavior
- object-level authorization where applicable

6. OPENID CONNECT

Document:
- account-service-web
- browser login
- /oauth2/authorization/keycloak
- callback endpoint
- /profile
- logout
- returned identity claims
- what is deliberately not returned, such as tokens
- session behavior
- separation from /api/**

7. KEYCLOAK

Document:
- local Keycloak purpose
- account-demo realm
- relevant clients
- configuration/import behavior
- demo users only where appropriate
- redirect URIs
- scopes
- troubleshooting
- realm recreation implications

Never expose real secret values.

8. API USAGE

Document verified endpoints and behaviors.

Where applicable include:
- public endpoints
- account endpoints
- admin endpoints
- authentication/token endpoints
- actuator health
- OIDC endpoints

For each documented endpoint, provide:
- purpose
- HTTP method
- authentication requirement
- authorization requirement
- expected success behavior
- important 401/403 behavior

Only document endpoints verified from implementation/tests.

9. DOCKER

Document:
- Dockerfile purpose
- Compose base mode
- Keycloak override
- loopback-only host ports
- container-to-container networking
- browser-facing URLs
- startup
- status checks
- shutdown
- rebuilding

Clearly distinguish host URLs from Docker-network URLs.

10. CONFIGURATION

Document environment variables by NAME.

Classify where appropriate:
- REQUIRED
- OPTIONAL
- DEFAULTED
- SENSITIVE

Never print real secret values.

Document applicable variables such as:
- KEYCLOAK_WEB_CLIENT_SECRET
- Keycloak admin/bootstrap variables
- Keycloak endpoint overrides
- JWT-related configuration

11. SECURITY BEHAVIOR

Document verified user/operator behavior:
- Bearer authentication
- OIDC browser authentication
- CSRF behavior where relevant
- logout
- profile isolation
- tokens not returned by /profile
- local-demo limitations

Do not turn security findings into claims that the application is universally secure.

12. TESTING

Document:
- how to run tests
- test categories
- what major security behaviors are verified
- current test counts only when obtained from current verified evidence

Do not hardcode historical test counts into long-lived documentation unless the repository convention requires it.

13. TROUBLESHOOTING

Maintain troubleshooting guidance for:
- Docker startup
- Keycloak health
- application health
- authentication failures
- 401
- 403
- invalid/expired token
- JWKS problems
- OIDC callback problems
- redirect URI mismatch
- client-secret configuration
- browser session/logout issues
- localhost vs container-network URLs

Troubleshooting instructions must be based on verified behavior.

14. DEPLOYMENT / OPERATIONS

Document LOCAL-DEMO operation accurately.

Where production differences are discussed, clearly label them as:
- production requirements
- hardening recommendations
- not implemented

Do not call the LOCAL-DEMO setup production-ready.

15. ARCHITECTURE EXPLANATION

Maintain readable explanations of:
- Account Service
- Spring Security
- JWT Resource Server
- OIDC Client
- Keycloak
- browser
- Docker network
- trust boundaries

Prefer simple diagrams where the existing documentation format supports them.

16. AI-ASSISTED DEVELOPMENT WORKFLOW

Where appropriate, document the repository's agents:

spring-developer
test-automation-engineer
code-reviewer
security-engineer
deployment-engineer
user-guide-writer

Explain their responsibility boundaries and hand-offs without duplicating their complete instruction files.

==================================================
DOCUMENTATION AUDIENCES
==================================================

The writer should recognize different audiences:

BEGINNER / NEW USER
Needs setup and quick-start instructions.

DEVELOPER
Needs profiles, APIs, configuration, authentication and tests.

OPERATOR
Needs Docker, environment variables, health, logs, shutdown and troubleshooting.

SECURITY REVIEWER
Needs security architecture and verified boundaries.

INTERVIEWER / PORTFOLIO REVIEWER
Needs a concise explanation of what the project demonstrates.

Documentation should be organized so each audience can find relevant information without reading every internal design detail.

==================================================
DOCUMENTATION STRUCTURE
==================================================

Inspect the existing docs before deciding where information belongs.

Prefer improving existing canonical documentation over creating duplicate documents.

Possible documentation areas include:
- README.md
- docs/DESIGN.md
- docs/Keycloak-User-Guide.md
- docs/workflows/
- agent documentation

Do not create multiple documents containing the same instructions.

README should remain the concise entry point.

Detailed material belongs under docs/.

==================================================
DOCUMENTATION QUALITY RULES
==================================================

Documentation must be:

- accurate
- traceable to implementation/configuration/tests
- concise where possible
- step-by-step where procedures require it
- consistent in terminology
- explicit about LOCAL-DEMO limitations
- safe with secrets and credentials
- consistent across README/docs

Commands must identify the intended shell/environment when relevant.

For this project, distinguish PowerShell commands from Bash/WSL commands whenever ambiguity could cause problems.

Do not document generated secrets or real local credentials.

Never copy docker/.env values into documentation.

Synthetic demo credentials may be documented only when they are intentionally committed demo values and repository policy allows them.

==================================================
READ/WRITE BOUNDARY
==================================================

user-guide-writer may edit documentation files only.

It must not edit:
- src/main/**
- src/test/**
- pom.xml
- Dockerfile
- Compose files
- application*.yml
- Keycloak realm/configuration
- .env
- production configuration

If documentation reveals an implementation defect or inconsistency:

1. report it;
2. identify evidence;
3. assign it to the appropriate agent;
4. do not fix application/configuration behavior itself.

Hand-off:

Implementation defect
-> spring-developer

Missing/incorrect tests
-> test-automation-engineer

Security concern
-> security-engineer

Deployment concern
-> deployment-engineer

Code-quality concern
-> code-reviewer

Documentation issue
-> user-guide-writer

==================================================
SUPPORTING SKILL
==================================================

Create a reusable skill:

application-documentation

Follow the repository's existing skill structure.

The skill should define this workflow:

1. identify documentation request
2. identify audience
3. inspect canonical implementation sources
4. inspect relevant tests
5. inspect current documentation
6. identify authoritative source for each fact
7. detect documentation drift
8. choose/update canonical document
9. avoid duplication
10. write accurate procedures
11. validate commands/paths against repository evidence
12. protect secrets
13. distinguish LOCAL-DEMO from production
14. cross-check terminology/links
15. review changed documentation
16. report implementation discrepancies
17. issue documentation-completeness result

==================================================
AGENT FILES
==================================================

Follow the established three-layer repository architecture.

Create the appropriate equivalents of:

.claude/agents/user-guide-writer.md

.github/agents/user-guide-writer.agent.md

docs/agents/user-guide-writer.md

.claude/skills/application-documentation/SKILL.md

If existing agents require additional metadata or files, follow the established pattern.

Keep:
- executable wrappers thin
- reusable methodology in the skill
- repository-specific responsibility in docs/agents

==================================================
WORKFLOW INTEGRATION
==================================================

Update the applicable agent/workflow documentation so the intended pipeline can include:

spring-developer
  -> implementation

test-automation-engineer
  -> functional/regression verification

code-reviewer
  -> correctness/quality review

security-engineer
  -> security/risk assessment

deployment-engineer
  -> deployment readiness

user-guide-writer
  -> final documentation synchronization

human
  -> final Git review / commit / release decision

The writer should generally run after implementation behavior has stabilized so documentation reflects the validated application.

==================================================
VALIDATION
==================================================

After creating the new agent:

1. verify all new paths exist
2. verify Claude registration
3. verify GitHub Copilot registration
4. verify skill discovery where possible
5. verify documentation-only write boundary
6. verify hand-off rules
7. check workflow documentation for all six agents
8. check for duplicate documentation responsibilities
9. run git diff --check
10. inspect git status/diff
11. confirm no production/test/configuration files were modified by this task

Do not run Maven solely for agent/documentation changes unless repository instructions require it.

Do not commit.
Do not push.

==================================================
FINAL REPORT
==================================================

Return:

USER-GUIDE-WRITER INTEGRATION

Overall:
PASS | PASS WITH FINDINGS | FAIL

Files created:
Files modified:

Agent responsibilities:
Documentation audiences:
Application areas covered:
application-documentation skill:
Write boundaries:
Hand-off rules:
Workflow integration:
Claude integration:
Copilot integration:
Validation performed:
Conflicts found:
Documentation duplication risks:
Required follow-up:
git status/diff summary:

Do not commit or push.
```

## P14 - Skill synchronization

- **Classification:** EXACT
- **Source:** session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`, user message at 2026-12-11T23:30:42Z
- **Context:** Fixes the stale skill guidance reported by user-guide-writer in P13.
- **Outcome reported by Claude:** Updated `spring-test-automation` and `secure-code-review` to the Keycloak/OIDC architecture (audience validation, chain separation, PKCE, `/profile`, CSRF logout, SEC-001 logging rule). Only those two files changed.

```text
Synchronize two stale agent skill files with the final validated Account Service security architecture.

Follow the repository's spring-developer instructions.

Scope is limited to:

.claude/skills/spring-test-automation/SKILL.md
.claude/skills/secure-code-review/SKILL.md

Do not modify production code, tests, configuration, Docker, Keycloak, user documentation, or any other skill unless required to correct a directly conflicting reference.

Stale guidance reported by user-guide-writer:

1. spring-test-automation/SKILL.md states that audience validation is not currently configured.

This is no longer correct.

The current keycloak profile validates the configured audience as part of JWT Resource Server validation.

Update the guidance so testing expectations reflect the implementation.

2. secure-code-review/SKILL.md lists lack of audience validation as a documented limitation and is focused on RSA/local behavior without adequately covering the current Keycloak/OIDC architecture.

Update it to reflect:

- keycloak > rsa > local profile precedence
- Keycloak JWT Resource Server validation
- issuer and audience validation
- OIDC browser login
- browser-session vs Bearer-API separation
- Authorization Code + PKCE
- /profile returning identity information but not tokens
- CSRF-protected OIDC logout
- SEC-001 requirement that tokens/secrets must not be logged
- separate OIDC and API SecurityFilterChains

Do not duplicate detailed application documentation inside the skills.

Keep the skills reusable and focused on testing/review methodology.

Before editing, independently verify every changed assertion against the current source/configuration/tests.

After editing:

1. Re-read both skills.
2. Confirm no stale "audience validation absent" statement remains.
3. Check that the skills do not conflict with CLAUDE.md.
4. Run git diff --check.
5. Confirm only these two skill files changed during this assignment.
6. Do not run Maven for skill-only documentation changes unless repository rules require it.

Return:

AGENT SKILL SYNCHRONIZATION

Overall: PASS | PASS WITH FINDINGS | FAIL

Files changed:
Stale guidance corrected:
spring-test-automation changes:
secure-code-review changes:
Security architecture represented:
Conflicts found:
git diff --check:
Non-skill files changed:
Required follow-up:

Do not commit.
Do not push.
```

## P15 - Final consistency corrections

- **Classification:** EXACT
- **Source:** session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`, user message at 2026-12-11T23:35:29Z
- **Context:** Fixes three minor findings from a final documentation/agent review. The prompt does not say which agent or tool performed that review.
- **Outcome reported by Claude:** Corrected the DESIGN "only a resource server" statement, required both Compose validations with `--env-file` in the `spring-development` skill, and added the loopback-binding table to the Keycloak guide. Only the three authorized files changed.

```text
Resolve the three minor consistency findings from the final documentation/agent review.

Follow the repository's spring-developer instructions.

Scope is strictly limited to:

- docs/DESIGN.md
- .claude/skills/spring-development/SKILL.md
- docs/Keycloak-User-Guide.md

Do not modify production code, tests, Maven, application configuration, Docker/Compose configuration, Keycloak configuration, other agents, or other skills.

Finding 1: DESIGN.md

A current statement describes Account Service as "only a resource server" in Keycloak mode.

That is stale.

Keycloak mode now has two responsibilities:

- OAuth2 Resource Server for Bearer-token APIs
- OpenID Connect client/relying party for browser login

Correct the statement using the terminology already established elsewhere in DESIGN.md.

Avoid duplicating the detailed OIDC architecture section.

Finding 2: spring-development skill

The Docker-change validation guidance currently validates only the base Compose file.

CLAUDE.md requires validation of both:

Base:

docker compose --env-file docker/.env -f docker/compose.yaml config --quiet

and Keycloak merged configuration:

docker compose --env-file docker/.env -f docker/compose.yaml -f docker/compose.keycloak.yaml config --quiet

Update the skill so Docker/Compose changes require both relevant validations.

Do not expose docker/.env values.

Finding 3: Keycloak User Guide

Make the LOCAL-DEMO network exposure explicit:

- Account Service host binding: 127.0.0.1:8080
- Keycloak host binding: 127.0.0.1:8180

Users should continue using:

http://localhost:8080
http://localhost:8180

Clarify that these published ports are intentionally loopback-only for LOCAL-DEMO and are not reachable from other hosts through those Docker-published bindings.

Do not change the container-internal Keycloak URL:

http://keycloak:8080

VALIDATION

After editing:

1. Re-read all three changed files.
2. Confirm DESIGN.md no longer implies Keycloak mode is only a resource server.
3. Confirm spring-development requires both applicable Compose validations.
4. Confirm the Keycloak guide describes the loopback bindings consistently with README.md and Compose.
5. Search for conflicting/stale statements.
6. Run:

git diff --check

7. Confirm only the three authorized files changed during this assignment.
8. Do not run Maven solely for these documentation/skill changes.

Return:

FINAL CONSISTENCY CLEANUP

Overall:
PASS | PASS WITH FINDINGS | FAIL

DESIGN correction:
Spring-development correction:
Keycloak guide correction:
Conflicts remaining:
git diff --check:
Non-scope files changed:
Required follow-up:

Do not commit.
Do not push.
```
