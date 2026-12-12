# AI-Assisted Software Development Workflow

## Purpose and documentation boundaries

This tool-neutral process describes how AI assistance supports implementation,
automated testing, independent review, security and deployment assessment, and
documentation while humans retain design and
delivery accountability. It can be followed with Claude, GitHub Copilot, or
another assistant capable of reading the shared project guidance.

| Document | Responsibility |
|---|---|
| [DESIGN.md](../DESIGN.md) | Application architecture, authentication, and authorization design |
| [CLAUDE-WORKFLOW.md](CLAUDE-WORKFLOW.md) | Claude agent selection, prompts, and workflow mapping |
| [COPILOT-WORKFLOW.md](COPILOT-WORKFLOW.md) | Copilot registration, discovery, and shared-procedure routing |
| This document | Tool-neutral engineering stages, review gates, and delivery criteria |

This workflow applies to both Claude and GitHub Copilot. Project-wide rules
live in `CLAUDE.md`, shared role definitions in `docs/agents`, and reusable
procedures in `.claude/skills`. Assistant-specific agent files only register
tools and route to those shared sources.

See [Claude setup](CLAUDE-WORKFLOW.md) or [Copilot setup](COPILOT-WORKFLOW.md)
for discovery and selection instructions.

## Shared knowledge architecture

Both assistants consume the same project knowledge, role definitions, and
procedures. Arrows below represent knowledge dependencies, not automatic
file loading or agent execution.

```mermaid
flowchart TD
    Knowledge["Project knowledge"] --> Rules["CLAUDE.md"]
    Knowledge --> Design["docs/DESIGN.md"]
    Rules --> Skills["Shared skills: .claude/skills"]
    Design --> Skills
    Skills --> Dev["spring-development"]
    Skills --> Review["secure-code-review"]
    Skills --> Test["spring-test-automation"]
    Skills --> Security["security-assessment"]
    Skills --> Deploy["deployment-readiness"]
    Skills --> Docs["application-documentation"]
    Rules --> Roles["Shared roles: docs/agents"]
    Dev --> Claude["Claude Code"]
    Review --> Claude
    Test --> Claude
    Security --> Claude
    Deploy --> Claude
    Docs --> Claude
    Dev --> Copilot["GitHub Copilot"]
    Review --> Copilot
    Test --> Copilot
    Security --> Copilot
    Deploy --> Copilot
    Docs --> Copilot
    Roles --> Claude
    Roles --> Copilot
    Claude --> ClaudeAgents[".claude/agents: thin registrations"]
    Copilot --> CopilotInstructions[".github/copilot-instructions.md: entry point"]
    Copilot --> CopilotAgents[".github/agents: thin registrations"]
```

`CLAUDE.md` defines shared rules, `docs/DESIGN.md` explains application design,
and `.claude/skills` defines how to perform development, review, testing,
security assessment, deployment-readiness assessment, and documentation.
`docs/agents` defines who performs each job. Assistant-specific files route to
these shared sources rather than implementing a second architecture.

Copilot's instruction file supplies project guidance; named custom roles are
registered separately in `.github/agents`. Neither an instruction reference
nor this diagram guarantees automatic discovery or invocation. See the
assistant setup notes above for client-specific limitations.

## Available Agents

### spring-developer
Responsible for implementing application changes.

### code-reviewer
Responsible for independently reviewing code for correctness,
security, maintainability, and regression risk.

### test-automation-engineer
Responsible for creating and improving automated tests.

### security-engineer
Responsible for independent, read-only security, threat, abuse-case,
configuration, and residual-risk assessment. Reports classified findings and
leaves production fixes to spring-developer.

### deployment-engineer
Responsible for independent, read-only assessment of whether the artifact and
deployment configuration are ready for a named environment (`LOCAL-DEMO`,
`TEST`, or `PRODUCTION-CANDIDATE`). Reports blockers and warnings and leaves
changes to the responsible agent.

### user-guide-writer
Responsible for synchronizing user, developer, and operator documentation with
the validated application. Edits documentation only, derives every fact from
code, configuration, tests, or verified results, and hands implementation,
test, security, deployment, and code-quality discrepancies to the responsible
agent.

### Pipeline and hand-offs

| Stage | Agent | Output |
|---|---|---|
| Implementation | `spring-developer` | Code, configuration, tests, directly affected docs |
| Functional and regression verification | `test-automation-engineer` | Added tests, actual results |
| Correctness and quality review | `code-reviewer` | Findings, no edits |
| Security and risk assessment | `security-engineer` | `SECURITY ASSESSMENT`, no edits |
| Deployment readiness | `deployment-engineer` | `DEPLOYMENT READINESS`, no edits |
| Final documentation synchronization | `user-guide-writer` | Documentation changes, `DOCUMENTATION RESULT` |
| Git review, commit, release decision | Human | Approval |

Findings from any stage go back to the agent that owns the fix:
implementation and configuration to `spring-developer`, tests to
`test-automation-engineer`, documentation to `user-guide-writer`.
`spring-developer` still updates documentation directly affected by its own
change; `user-guide-writer` runs once behavior has stabilized to synchronize
and audit documentation across the project.


## Define the Scope First

Replace placeholders such as `[requirement]`, `[base-ref]`, and `[IDs]` before
using a prompt. State whether "current changes" means uncommitted changes,
the latest commit, or a branch comparison. Include relevant untracked files
when reviewing newly added code.

Use an existing base reference; do not assume the repository has a `main`
branch. A comparison such as `[base-ref]...HEAD` covers committed branch
changes, not uncommitted or untracked work.

Agents read the shared role definitions in `docs/agents` and follow the
project-wide rules in `CLAUDE.md` and their associated
skills. State additional task-specific constraints explicitly.

## Reusable task prompts

The role names below are shared project roles, not a requirement to use a
particular assistant. Select the corresponding role in your tool or explicitly
provide its shared definition. Claude-specific invocation examples are also
listed in [CLAUDE-WORKFLOW.md](CLAUDE-WORKFLOW.md).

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

### 4. Security Assessment

Before release, or after changes to authentication, authorization, secrets, or
deployment configuration:

> Use the security-engineer agent to assess [scope] for the [environment]
> environment. Cover authentication, authorization, OAuth 2.0/OIDC/JWT,
> sessions and CSRF, secrets, configuration, container exposure, dependencies,
> and abuse cases. Report classified findings with evidence and the final
> security verdict. Do not modify files.

To verify remediation:

> Use the security-engineer agent to verify that findings [IDs] are resolved,
> using the verification steps recorded in each finding. Report residual risk
> without modifying files.

### 5. Deployment Readiness

> Use the deployment-engineer agent to assess deployment readiness of the
> current build and configuration for [LOCAL-DEMO | TEST | PRODUCTION-CANDIDATE].
> Report blockers, warnings, required manual steps, and the checks actually
> run. Do not modify files or touch existing containers.

### 6. Documentation Synchronization

After behavior and assessments have stabilized:

> Use the user-guide-writer agent to synchronize README.md, docs/DESIGN.md,
> and docs/Keycloak-User-Guide.md with the current implementation, tests, and
> verified assessment results for [scope]. Document variables by name only.
> Report drift corrected, discrepancies handed off, and the documentation
> result. Edit documentation only.

## Coordination and Completion

- Finish implementation before test-automation edits begin; avoid simultaneous
  editing by development and test agents.
- Start the independent review after implementation and testing stop changing.
  If files change during review, identify and review the updated scope.
- Give findings stable IDs so fixes and follow-up reviews can reference them.
- Security and deployment assessments are read-only. Send confirmed security
  and deployment findings to spring-developer (or test-automation-engineer for
  missing tests), then ask the assessing agent to verify the fix.
- Send confirmed findings back to the developer, then request another review
  of the fixes and regression tests.
- Require human review of requirements, authorization decisions, test
  adequacy, AI findings, and the proposed diff. AI review does not replace
  human approval. If human feedback changes code, repeat relevant tests and
  AI review before final verification.
- Run `mvn clean verify` after the final code changes. Report actual results
  and any remaining blockers; do not claim unexecuted checks passed.
- Inspect the final diff and repository status, including newly added files.
  Keep secrets and generated output out of commits.
- Commit only with explicit user approval; agent execution does not authorize
  committing changes or creating a pull request.

## Recommended Workflow

```text
Feature and acceptance criteria
  |
Define scope and investigate if needed
  |
AI-assisted implementation
  |
Automated testing
  |
AI code review
  |
Findings? -> Developer fixes -> Tests -> Reviewer verifies fixes
  |
Security assessment and deployment readiness (when in scope)
  |
Findings? -> Developer fixes -> Tests -> Assessor verifies fixes
  |
Documentation synchronization (user-guide-writer)
  |
Human review
  |
mvn clean verify
  |
Inspect final diff and status
  |
Commit / Pull Request only with explicit approval
```

`mvn clean verify` is also required during implementation as defined in
`CLAUDE.md`; this final gate confirms the reviewed code still passes after
all fixes. Documentation-only changes retain the documented build exemption.

## Delivery evidence

Before delivery, record the requirement and reviewed scope, meaningful changes,
test commands and actual results, unresolved findings and accepted limitations,
and human approval. Keep evidence in the task response or pull request rather
than creating extra tracking files without a requirement.

Use the final diff and repository status to confirm only intended files are
included, secrets and generated output are excluded, and documentation matches
the behavior. An AI recommendation or a green local build is not permission
to merge; follow the repository's human review and branch protection rules.