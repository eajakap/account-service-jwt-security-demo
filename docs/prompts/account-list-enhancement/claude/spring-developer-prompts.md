# Spring Developer Agent Prompt Archive

## Purpose

Archive of the Claude `spring-developer` prompts used while implementing the `GET /api/accounts` enhancement and the later JaCoCo build-tooling enhancement in Account Service.

## 1. Investigate the account-list enhancement

```text
Use the spring-developer agent to investigate the following enhancement.

Do not modify files yet.

Requirement:

Add:

GET /api/accounts

The endpoint must:
- require JWT authentication
- require SCOPE_accounts.read
- return only accounts owned by the authenticated JWT subject
- preserve the existing account ownership security model
- preserve current local/HMAC and RSA profile behavior
- not allow ADMIN to bypass account ownership
- not introduce a database or new dependency

Before implementation:

1. Read CLAUDE.md.
2. Read the shared spring-developer role and spring-development skill.
3. Inspect the existing AccountController, AccountService, security
   configurations, DESIGN.md, and relevant tests.
4. Identify exactly which files need to change.
5. Identify existing tests that can be extended.
6. Identify security and profile-isolation risks.
7. Propose the smallest implementation plan.

Do not edit files.
Do not commit.
```

## 2. Implement the approved account-list plan

```text
Yes. Proceed with the plan using the spring-developer agent.

Requirements:

1. Add GET /api/accounts.
2. Require the existing SCOPE_accounts.read authorization.
3. Determine ownership exclusively from the verified JWT subject.
4. Return only accounts owned by that subject.
5. Return 200 with an empty list when the authenticated subject owns no accounts.
6. Sort the returned accounts by accountId for deterministic behavior.
7. ADMIN must not bypass account ownership.
8. Preserve local/HMAC, default, RSA, and local+rsa profile behavior.
9. Do not add a database, repository, new dependency, method security, or new security configuration unless a failing test demonstrates that the existing URL matcher does not protect the endpoint.
10. Add the planned tests, including explicit verification that GET /api/accounts without accounts.read returns 403.
11. Update README.md and docs/DESIGN.md for the new endpoint.
12. Correct the stale TokenControllerTests Maven example in CLAUDE.md if the investigation confirms that class does not exist.

Run the smallest relevant tests first.

Then run:
mvn clean verify

Report:
- files changed
- behavior implemented
- tests added/modified
- commands actually executed
- actual test results
- any assumptions or unresolved issues

Do not commit.
```

## 3. Correct stale Maven test references

```text
Yes. Correct the remaining stale TokenControllerTests references in:

- docs/DESIGN.md
- .claude/skills/spring-development/SKILL.md
- .claude/skills/spring-test-automation/SKILL.md

Replace the nonexistent TokenControllerTests reference with the actual
TokenControllerTest and TokenControllerMvcTests selection, consistent with
CLAUDE.md.

This is documentation/AI-workflow cleanup only.

Do not change production code or tests.
Do not commit.

After making the changes, report the files changed.
```

## 4. Investigate and add JaCoCo coverage reporting

```text
Use the spring-developer agent to investigate and add code coverage reporting
to the account-service Maven project.

Current situation:
- mvn clean verify passes.
- The project currently has no code coverage tool configured in pom.xml.
- The current working tree already contains uncommitted changes for the
  GET /api/accounts enhancement, its tests, documentation updates, AI skill
  documentation fixes, and the N-1 regression test.
- Do not overwrite, revert, or unnecessarily modify any of those existing changes.

Requirements:

1. Inspect pom.xml and the existing Maven test configuration first.
2. Determine the appropriate JaCoCo Maven configuration for this Java 17 /
   Spring Boot 3.2.9 project.
3. Add only the minimum Maven configuration required to:
   - collect test coverage during the normal Maven lifecycle
   - generate an HTML coverage report
   - work with mvn clean verify
4. Do not introduce a coverage threshold or fail the build based on coverage
   percentage unless I explicitly request that separately.
5. Do not exclude application classes merely to improve the coverage percentage.
6. Do not modify production Java code just to increase coverage.
7. Do not add tests solely to inflate a coverage number.
8. Preserve all existing tests and security behavior.
9. Ensure generated coverage output remains under target/ and is not committed.
10. Update CLAUDE.md or relevant project documentation only if necessary to
    accurately describe how coverage is generated.

Verification:

Run:
mvn clean verify

Then confirm:
- BUILD SUCCESS
- all tests still pass
- the JaCoCo report was actually generated
- the exact location of the HTML report
- the overall instruction/line/branch coverage values that JaCoCo actually reports,
  without estimating or inventing numbers

Also run:
git status --short

Confirm that generated coverage files under target/ are not tracked.

Report:
1. pom.xml changes
2. any documentation changes
3. Maven commands actually executed
4. test results
5. JaCoCo report location
6. actual coverage metrics
7. generated files
8. any warnings or limitations

Do not commit.

Important:
Treat this as a separate build/tooling enhancement from GET /api/accounts.
Do not change the endpoint implementation or its tests unless required to
correct an actual build failure caused by the coverage configuration.
```

## Suggested usage

Use these prompts as templates. Replace the endpoint, requirements, and verification criteria for future enhancements while preserving the same investigate → approve → implement → verify workflow.
