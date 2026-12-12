# Code Reviewer Prompts

**Environment:** GitHub Copilot

**Historical note:** The reconstructed archive reflects the review taxonomy used during the OIDC workflow. Current shared agent guidance may use a different taxonomy; this note does not claim the archived wording is verbatim.

## Prompt 1 — Initial OIDC code review
**Status:** RECONSTRUCTED
**Purpose:** Review the complete OIDC implementation without modifying files.

### Prompt
Review all current uncommitted Account Service changes. Follow the code-reviewer role and secure-code-review skill. Remain strictly read-only.

Focus on the OIDC/Keycloak enhancement, security architecture correctness, SecurityFilterChain separation/order, stateless Bearer API, `/profile`, CSRF/session/logout, authorization preservation, secret/token exposure, OIDC/JWT tests, TestJwksServer, agent architecture additions, configuration consistency, maintainability, and unrelated changes. Inspect the complete git diff. Classify findings as BLOCKER, MAJOR, MINOR, or SUGGESTION with evidence, impact, recommendation, and responsible agent. Do not commit or push.

## Prompt 2 — Re-review TestJwksServer isolation remediation
**Status:** RECONSTRUCTED
**Purpose:** Verify the LOW stale-state fix and its regression test.

### Prompt
Re-review the current uncommitted changes after TestJwksServer isolation remediation. Verify the original LOW finding is actually resolved: pending token responses are atomically consumed, stale token/error/UserInfo state cannot leak sequentially, UserInfo is bound to the issued access token, reset behavior is deterministic, `lastTokenRequest` is reset, and the regression test distinguishes the old behavior. Assess the remaining JVM-wide parallel-test risk under the current execution model. Briefly confirm the overall OIDC/JWT/configuration boundaries remain intact. Read-only; do not commit or push.

## Prompt 3 — Final complete code review
**Status:** RECONSTRUCTED
**Purpose:** Final quality/correctness gate after the fresh full test verification.

### Prompt
Perform the final read-only code review of the complete current uncommitted Account Service working tree. Review OIDC production implementation, SecurityFilterChains, configuration, SEC-001 remediation, Docker/DEP-001, OIDC/JWT tests, TestJwksServer isolation, SEC-001 logging regression, new security/deployment/documentation agents and skills, and workflow/docs. Use the final test results as evidence, not proof. Classify findings and identify any required action before security review. Do not modify, commit, or push.

## Prompt 4 — Final documentation/agent consistency review
**Status:** RECONSTRUCTED
**Purpose:** Check docs, agents, skills, and workflow after documentation synchronization.

### Prompt
Perform a final read-only consistency review limited to documentation, agents, skills, and workflow guidance. Verify README, DESIGN, Keycloak User Guide; six agents and their hand-offs; all skill references; `keycloak > rsa > local`; per-profile issuer/audience rules; OIDC/Bearer separation; token-free `/profile`; CSRF-protected logout; SEC-001 logging guidance; DEP-001 loopback guidance; LOCAL-DEMO labeling; and the pipeline Develop -> Test -> Code Review -> Security -> Deployment -> Documentation -> Human approval. Check stale pre-OIDC statements, conflicts, secrets, and `git diff --check`. Do not modify files.
