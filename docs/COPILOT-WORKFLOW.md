# GitHub Copilot setup

Use the [shared AI workflow](AI-DEVELOPMENT-WORKFLOW.md) for all role descriptions,
development/test/review prompts, coordination, and verification.

## Project-local registration

All configuration stays inside `account-service`:

```text
account-service
  CLAUDE.md                         Shared project rules
  .claude
    agents                          Thin Claude registrations
    skills                          One shared skill set
  .github
    copilot-instructions.md         Entry point to CLAUDE.md
    agents                          Thin Copilot registrations
    instructions                    Path-specific routing to shared procedures
  docs
    agents                          One shared role set
    AI-DEVELOPMENT-WORKFLOW.md      Tool-neutral workflow and delivery gates
    CLAUDE-WORKFLOW.md               Claude discovery notes
    COPILOT-WORKFLOW.md              Copilot discovery notes
```

Copilot agents explicitly read `CLAUDE.md`, their role in `docs/agents`, and
the relevant `.claude/skills\<skill-name>\SKILL.md`. Copilot supports
`.claude/skills` in supported experiences; if activation is unavailable,
the agent must read the referenced skill body directly. There is no separate
`.github/skills` copy.

## Path-specific instructions

The files under `.github/instructions` supplement the project-wide Copilot
instructions in clients that support them:

| File | Matching paths, relative to account-service | Shared procedure |
|---|---|---|
| `java.instructions.md` | Production Java | `spring-development` |
| `tests.instructions.md` | Test Java | `spring-test-automation` |
| `security.instructions.md` | Configuration, auth/token code, account controller, application YAML | `secure-code-review` checklist |

These are routing adapters, not additional standards. Multiple matching files
can apply alongside `.github/copilot-instructions.md`. Patterns select useful
context; they do not automatically invoke agents or exempt other files from
security requirements. Explicit implementation tasks remain editable even
when the security checklist is consulted; review tasks remain read-only.

The glob syntax uses forward slashes as required for `applyTo` patterns.
All references inside instruction bodies resolve from the project directory.
The nested-repository discovery limitation below also applies to these files.

## Discovery and use

Open `account-service` as the workspace and import its `pom.xml` in IntelliJ.
Use an up-to-date Copilot client with custom-agent support and select
`spring-developer`, `code-reviewer`, or `test-automation-engineer` in the
client's agent selector when available. UI and support vary by version.
Confirm the selected agent and tools; naming an agent in a prompt does not
guarantee invocation.

The actual Git root is still the parent `Interviews` directory. Repository-root
discovery and GitHub-hosted experiences may not automatically find this nested
`.github` folder or project `CLAUDE.md`. Opening the project alone does not
guarantee discovery in every client. No parent-root configuration is installed
as part of this project-local setup. The layout is ready for use if Account
Service later becomes a standalone repository.

If automatic discovery fails, explicitly attach the project's
`.github/agents\<agent-name>.agent.md`, `CLAUDE.md`, and referenced shared
role/skill files. This provides instructions but does not create a dedicated
agent invocation or enforce tool permissions.

The reviewer omits edit tools but can execute commands for inspection/tests.
That is not a read-only shell sandbox; review command approvals.

These registrations do not provision cloud runners, install Java/Maven,
configure GitHub Actions, or automatically execute all agents.

## References

- [Custom agent configuration](https://docs.github.com/en/copilot/reference/custom-agents-configuration)
- [Agent skills](https://docs.github.com/en/copilot/concepts/customizations/agent-skills)
