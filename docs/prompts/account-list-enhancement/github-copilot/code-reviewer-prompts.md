# Code Reviewer Agent Prompt Archive

## Purpose

Archive of the GitHub Copilot `code-reviewer` prompts used for independent review of the `GET /api/accounts` enhancement after Claude implementation and test automation.

## 1. Full independent enhancement review

```text
Review the current uncommitted GET /api/accounts enhancement using
the code-reviewer agent.

This is an independent review. Do not modify any files.

Review the complete working-tree change, including production code,
tests, documentation, and AI workflow/documentation changes related
to this enhancement.

Verify:

1. GET /api/accounts is actually protected by SCOPE_accounts.read.
2. Account ownership is determined only from the verified JWT subject.
3. A caller cannot supply another customerId to retrieve another
   customer's accounts.
4. ADMIN does not bypass account ownership or account scope.
5. An authenticated subject with no accounts returns 200 [].
6. Deterministic sorting by accountId is implemented correctly.
7. Existing GET /api/accounts/{accountId} behavior remains unchanged.
8. Local/HMAC behavior remains correct.
9. Default-profile behavior remains correct.
10. RSA behavior remains correct.
11. local,rsa profile isolation remains correct.
12. 401 vs 403 behavior is correct.
13. Tests exercise real security boundaries rather than mocking away
    JWT signature validation.
14. The new deterministic-sort test is appropriate. Specifically review
    its use of the private AccountService.accounts field and report
    whether that creates a material maintainability concern.
15. README.md and docs/DESIGN.md accurately describe the implemented
    behavior.
16. No unrelated production changes, dependencies, security changes,
    credentials, tokens, or generated artifacts were introduced.

The test-automation review reported:
- no known production defects
- mvn clean verify passed
- 90 tests executed
- 0 failures
- one deterministic sorting coverage gap was filled

Do not assume those conclusions are correct. Independently verify the
implementation and tests.

Distinguish:
- defects introduced by this enhancement
- pre-existing documented limitations
- optional future improvements
- test-only maintainability concerns

For each material finding provide:
- stable finding ID
- severity
- file and line range
- triggering scenario
- impact
- recommended correction
- confidence

Also report:
- tests/code inspected
- checks actually executed
- verification limitations
- positive observations

If there are no material defects, explicitly state:
No material defects found in the reviewed change.

Do not modify files.
Do not commit.
```

## 2. Narrow verification of review finding N-1

```text
Use the code-reviewer agent.

Verify only finding N-1 from the previous review.

Confirm that RsaProfileIsolationTests now explicitly verifies:

- local and rsa profiles are both active
- the RSA token is valid
- the token does not contain SCOPE_accounts.read
- GET /api/accounts returns 403

Also verify that resolving N-1 introduced no unrelated production changes.

Do not modify files.
Do not commit.

Report whether N-1 is resolved and identify any regression introduced
specifically by this fix.
```

## Suggested usage

Use the reviewer only after implementation and automated testing stabilize. Prefer an independent tool/model from the implementation path when practical, and return confirmed findings to the developer/test agents rather than letting the reviewer modify code.
