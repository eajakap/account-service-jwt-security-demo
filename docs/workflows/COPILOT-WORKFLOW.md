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

### Verified configuration versus runtime discovery

Checked against GitHub's custom-agent reference on December 9, 2026:

| Agent | Configured tools | Status |
|---|---|---|
| `spring-developer` | `read`, `search`, `edit`, `execute` | Documented Copilot tool aliases |
| `test-automation-engineer` | `read`, `search`, `edit`, `execute` | Documented Copilot tool aliases |
| `code-reviewer` | `read`, `search`, `execute` | Documented Copilot tool aliases, without edit tools |
| `security-engineer` | `read`, `search`, `execute` | Documented Copilot tool aliases, without edit tools |
| `deployment-engineer` | `read`, `search`, `execute` | Documented Copilot tool aliases, without edit tools |
| `user-guide-writer` | `read`, `search`, `edit`, `execute` | Documented Copilot tool aliases; documentation-only edits are an instruction, not a tool restriction |

These are supported aliases, not assumptions about a particular IDE's internal
tool names. GitHub documents that unrecognized tool names are ignored, so
verify the effective tools in the installed client's agent UI/session.
Shell execution remains capable of writes even for the read-only agents.

The `.agent.md` registrations contain the required `description` and supported
`name` and `tools` fields. GitHub currently labels JetBrains custom-agent support
as public preview. Valid file syntax does not establish successful discovery.

`git rev-parse --show-toplevel` currently resolves to
`E:\AjayKapoorDesktop\TRAINING\Interviews`, not `account-service`.
GitHub documents repository agent registration at the repository's
`.github/agents` directory. Consequently, this project's nested registrations
must not be claimed as registered repository-level cloud agents. Their
discovery in the local IntelliJ client has not been demonstrated by this
configuration check.

### Local discovery smoke check

1. Open `account-service` in IntelliJ with an up-to-date Copilot plugin.
2. Confirm all six custom agents appear in its agent selector. If they do
   not, discovery has failed for this workspace/client; do not infer success
   from files merely being present.
3. Select `code-reviewer` and request: "Without modifying files, read CLAUDE.md,
   docs\agents\code-reviewer.md, and the shared review skill. Report the active
   role and available tools." Confirm the client shows the intended selection
   and effective tools, not just an assistant's textual claim.
4. Confirm the shared files are actually read before a scoped task. Use the
   explicit-file fallback below if discovery is unavailable.

This smoke check is manual and has not been completed as part of static
configuration verification.

Open `account-service` as the workspace and import its `pom.xml` in IntelliJ.
Use an up-to-date Copilot client with custom-agent support and select
`spring-developer`, `code-reviewer`, `test-automation-engineer`,
`security-engineer`, `deployment-engineer`, or `user-guide-writer` in the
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

The reviewer, security engineer, and deployment engineer omit edit tools but
can execute commands for inspection/tests.
That is not a read-only shell sandbox; review command approvals.

These registrations do not provision cloud runners, install Java/Maven,
configure GitHub Actions, or automatically execute all agents.

## References

- [Custom agent configuration](https://docs.github.com/en/copilot/reference/custom-agents-configuration)
- [Repository custom-agent registration](https://docs.github.com/en/copilot/how-tos/copilot-on-github/customize-copilot/customize-cloud-agent/create-custom-agents)
- [Agent skills](https://docs.github.com/en/copilot/concepts/customizations/agent-skills)
