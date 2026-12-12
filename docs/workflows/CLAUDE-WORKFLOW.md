# Claude Development Workflow

Use the [AI development workflow](AI-DEVELOPMENT-WORKFLOW.md) for tool-neutral
stages, shared prompts, human-review gates, and verification.

Open `account-service` as the project. Claude registrations live in
`.claude/agents`; they declare Claude tools and skill metadata, then direct
the agent to explicitly read:

- `CLAUDE.md`: shared project rules and architecture.
- `docs/agents\<agent-name>.md`: the shared role definition.
- `.claude/skills\<skill-name>\SKILL.md`: the shared procedure.

Select `spring-developer`, `code-reviewer`, `test-automation-engineer`,
`security-engineer`, `deployment-engineer`, or `user-guide-writer` using the
installed client's supported agent interface. Confirm that the intended
agent actually ran; a prompt naming it alone is not proof of invocation.
If discovery is unavailable, attach the registration and shared files
explicitly; this supplies guidance, not enforced agent/tool isolation.

## Claude agent workflow

| Stage | Claude agent | Shared role |
|---|---|---|
| Implementation | `spring-developer` | `docs/agents\spring-developer.md` |
| Automated testing | `test-automation-engineer` | `docs/agents\test-automation-engineer.md` |
| Independent review | `code-reviewer` | `docs/agents\code-reviewer.md` |
| Security assessment | `security-engineer` | `docs/agents\security-engineer.md` |
| Deployment readiness | `deployment-engineer` | `docs/agents\deployment-engineer.md` |
| Documentation synchronization | `user-guide-writer` | `docs/agents\user-guide-writer.md` |

Run these stages sequentially; security assessment and deployment readiness
are read-only and run when the release or change requires them. Documentation
synchronization runs after behavior has stabilized and edits documentation
only. Return findings to the developer, test and
re-review fixes, then obtain human review and final verification before any
explicitly authorized commit or pull request.

## Claude prompts

Replace `[requirement]` and `[scope]` with concrete requirements and a defined
diff or file scope.

> Use the spring-developer agent to implement [requirement]. Read CLAUDE.md
> and the shared role and skill. Preserve profile isolation and authorization
> boundaries, add regression tests, and run `mvn clean verify`. Do not commit.

> Use the test-automation-engineer agent to inspect [scope] and add missing
> tests without duplicating coverage. Include applicable 401, 403, expiry,
> invalid-signature, authority-mapping, ownership, and profile-isolation cases.
> Run targeted tests followed by `mvn clean verify`.

> Use the code-reviewer agent to review [scope] for correctness, JWT validation,
> key handling, authorization boundaries, and missing tests. Report
> evidence-backed findings and verification limits. Do not modify files.

> Use the security-engineer agent to assess [scope] for [environment]. Report
> classified findings with evidence and the final security verdict. Do not
> modify files.

> Use the deployment-engineer agent to assess readiness for
> [LOCAL-DEMO | TEST | PRODUCTION-CANDIDATE]. Report blockers, warnings, and
> checks actually run. Do not modify files.

> Use the user-guide-writer agent to synchronize documentation for [scope]
> with the current implementation and verified results. Edit documentation
> only and report discrepancies to the responsible agent.

These are invocation examples, not independent engineering standards. Shared
roles, detailed procedures, and delivery gates remain in their shared sources.
