# Claude Development Workflow

## Available Agents

### spring-developer
Responsible for implementing application changes.

### code-reviewer
Responsible for independently reviewing code for correctness,
security, maintainability, and regression risk.

### test-automation-engineer
Responsible for creating and improving automated tests.


## Define the Scope First

Replace placeholders such as `[requirement]`, `[base-ref]`, and `[IDs]` before
using a prompt. State whether "current changes" means uncommitted changes,
the latest commit, or a branch comparison. Include relevant untracked files
when reviewing newly added code.

Use an existing base reference; do not assume the repository has a `main`
branch. A comparison such as `[base-ref]...HEAD` covers committed branch
changes, not uncommitted or untracked work.

Agents follow the project-wide rules in `CLAUDE.md` and their associated
skills. State additional task-specific constraints explicitly.

## How to Use the Agents

### 1. Development

Example prompt:

> Use the spring-developer agent to add issuer and audience validation
> to the JWT implementation. Preserve the existing design, add tests,
> and run Maven verification.

For investigation before implementation:

> Use the spring-developer agent to inspect [requirement]. Identify affected
> endpoints, profiles, and compatibility risks. Propose the smallest
> implementation plan without modifying files.

To fix confirmed review findings:

> Use the spring-developer agent to fix confirmed findings [IDs]. Preserve
> unrelated changes and existing authorization boundaries. Add regression
> tests and run `mvn clean verify`. Do not commit.


### 2. Test Automation

After implementation, run:

> Use the test-automation-engineer agent to inspect the current changes
> and add missing automated tests. Include applicable 401, 403,
> expired-token, invalid-signature, and authority-mapping cases.
> Run `mvn clean verify`.

To identify missing coverage without duplicating tests:

> Use the test-automation-engineer agent to map changed behavior in [scope]
> to existing tests. Identify missing success, failure, ownership, and
> profile-isolation cases. Add only missing coverage and run
> `mvn clean verify`.

To exercise JWT validation boundaries:

> Use the test-automation-engineer agent to add applicable future `nbf`,
> expired-token, wrong-issuer, wrong-key, and algorithm-mismatch cases using
> real signed tokens. Account for clock skew without sleeps. Do not change
> production behavior. Run targeted tests followed by `mvn clean verify`.

Only assert validation that is configured or required by the task. Report
missing production validation separately rather than silently implementing it
in a test-only request.


### 3. Independent Code Review

After development and testing:

> Use the code-reviewer agent to review the current changes.
> Focus on JWT validation, RSA key handling, authorization boundaries,
> error handling, regression risks, and missing tests.
> Do not modify files.

For an explicit branch and working-tree review:

> Use the code-reviewer agent to review [base-ref]...HEAD, staged and unstaged
> changes, and relevant untracked files. Report evidence-backed findings with
> severity, file/line, impact, and correction. Separate pre-existing limitations
> from regressions. Do not modify files.

To verify fixes after implementation:

> Use the code-reviewer agent to verify that findings [IDs] are resolved and
> covered by regression tests. Check for newly introduced issues. Report
> unresolved findings without modifying files.

## Coordination and Completion

- Finish implementation before test-automation edits begin; avoid simultaneous
  editing by development and test agents.
- Start the independent review after implementation and testing stop changing.
  If files change during review, identify and review the updated scope.
- Give findings stable IDs so fixes and follow-up reviews can reference them.
- Send confirmed findings back to the developer, then request another review
  of the fixes and regression tests.
- Run `mvn clean verify` after the final code changes. Report actual results
  and any remaining blockers; do not claim unexecuted checks passed.
- Inspect the final diff and repository status, including newly added files.
  Keep secrets and generated output out of commits.
- Commit only with explicit user approval; agent execution does not authorize
  committing changes.

## Recommended Workflow

```text
Requirement
  |
Define scope and investigate if needed
  |
spring-developer
  |
test-automation-engineer
  |
code-reviewer
  |
Findings? -> Developer fixes -> Tests -> Reviewer verifies fixes
  |
mvn clean verify
  |
Inspect final diff and status
  |
Commit only with explicit approval
```