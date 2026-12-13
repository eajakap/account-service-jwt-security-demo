# OIDC Login - AI-Assisted Development Record (Claude)

This folder archives the Claude Code prompts used to implement, test, assess and document OpenID Connect browser login
through Keycloak for Account Service, alongside the existing JWT/OAuth2 resource server.

## Tool provenance

| Platform | Agents | Archived here |
|---|---|---|
| Claude Code | `spring-developer`, `test-automation-engineer`, `security-engineer`, `user-guide-writer` | Yes |
| GitHub Copilot | `code-reviewer`, `deployment-engineer` | No |

Copilot activity is referenced only where a Claude prompt responds to it (the TestJwksServer LOW finding, DEP-001 and the
final code-review baseline). Agent definitions under `.claude/agents` and `.github/agents` show that an agent exists, not that
it was invoked, so they were not used to assign activity.

## Evidence and classification

- **Primary evidence:** the user messages recorded in Claude Code session `5926c66d-b807-45c1-a5c4-0cd8b61292ca`. All 15 OIDC prompts are available
  there verbatim, so every entry is **EXACT**; there are no RECONSTRUCTED or SUMMARY entries.
- **Truncated prompts:** six prompts reached Claude cut off mid-sentence. They are archived as received and marked;
  their missing parts were not reconstructed. The only change to any prompt is removal of the trailing space at the
  three cut-off points.
- **Agent assignment:** taken from the role file each prompt names, or for P9, P14 and P15 from "Follow the repository's
  spring-developer instructions". P11's text does not name a role file; it is assigned to `security-engineer` because it
  requests a security assessment and was answered in that agent's report format.
- **Supporting evidence:** commit `4910c7b` ("Add Keycloak OIDC login and strengthen project validation") contains the
  resulting implementation, tests, Docker/realm changes, agents, skills and documentation.
- **Execution model:** the session record contains no subagent invocations. Each role was performed by the main Claude Code
  session, which read the named role definition (`docs/agents/<agent>.md`) and skill and followed them.
- **Excluded:** Claude session `cfd02bb1-9050-4c7a-ace3-8baee95df783` predates the OIDC work (account-list enhancement and the
  Keycloak resource-server integration, archived in `../keycloak-integration`).

## Timeline

| # | Time (UTC, 2026-12-11) | Agent | Activity | Classification |
|---|---|---|---|---|
| P1 | 2026-12-11 20:16 | `spring-developer` | Initial OIDC implementation | EXACT |
| P2 | 2026-12-11 21:46 | `test-automation-engineer` | Independent OIDC validation | EXACT (ends mid-sentence) |
| P3 | 2026-12-11 21:58 | `spring-developer` | Create the security-engineer and deployment-engineer agents | EXACT (ends mid-sentence) |
| P4 | 2026-12-11 22:11 | `test-automation-engineer` | TestJwksServer stale-state remediation | EXACT |
| P5 | 2026-12-11 22:19 | `security-engineer` | Independent security assessment | EXACT (ends mid-sentence) |
| P6 | 2026-12-11 22:24 | `spring-developer` | SEC-001 remediation | EXACT |
| P7 | 2026-12-11 22:28 | `test-automation-engineer` | SEC-001 sensitive-log regression test | EXACT (ends mid-sentence) |
| P8 | 2026-12-11 22:32 | `security-engineer` | SEC-001 re-verification | EXACT |
| P9 | 2026-12-11 22:43 | `spring-developer` | DEP-001 remediation | EXACT |
| P10 | 2026-12-11 22:53 | `test-automation-engineer` | Final complete test verification | EXACT |
| P11 | 2026-12-11 23:02 | `security-engineer` | Final security assessment | EXACT (ends mid-sentence) |
| P12 | 2026-12-11 23:21 | `spring-developer` | Create the user-guide-writer agent | EXACT |
| P13 | 2026-12-11 23:26 | `user-guide-writer` | First full documentation audit and synchronization | EXACT (ends mid-sentence) |
| P14 | 2026-12-11 23:30 | `spring-developer` | Skill synchronization | EXACT |
| P15 | 2026-12-11 23:35 | `spring-developer` | Final consistency corrections | EXACT |

## Follow-up chains

- **Implementation and validation:** P1 implementation -> P2 independent test validation.
- **Fixture isolation:** Copilot code-reviewer LOW finding -> P4 one-shot `TestJwksServer` state.
- **SEC-001 (ID token in logs):** P5 assessment found it -> P6 logging fix -> P7 regression test -> P8 re-verification: CLOSED.
- **DEP-001 (ports on all interfaces):** Copilot deployment-engineer finding -> P9 loopback-only bindings.
- **Final gates:** P10 test verification (202 tests, 0 failures) -> Copilot final code review -> P11 security assessment
  (PASS WITH FINDINGS, informational only).
- **Agents and documentation:** P3 security-engineer and deployment-engineer agents; P12 user-guide-writer agent ->
  P13 documentation audit -> P14 skill synchronization -> P15 final consistency corrections.

## Human review

The human performed the manual browser validation of login, `/profile`, API isolation and logout (reported in P2's
baseline), relayed findings between Claude and Copilot, and retained the commit decision. No prompt in this archive asked
Claude to commit or push.

## Prompt archive

- [Claude spring-developer prompts](claude/spring-developer-prompts.md)
- [Claude test-automation-engineer prompts](claude/test-automation-engineer-prompts.md)
- [Claude security-engineer prompts](claude/security-engineer-prompts.md)
- [Claude user-guide-writer prompts](claude/user-guide-writer-prompts.md)
