# Test Automation Engineer Agent Prompt Archive

## Purpose

Archive of the Claude `test-automation-engineer` prompts used to independently audit and strengthen automated testing for the `GET /api/accounts` enhancement.

## 1. Independent automated-test audit

```text
Use the test-automation-engineer agent.

Review the current uncommitted GET /api/accounts enhancement.

The spring-developer agent has already implemented the endpoint and added
initial tests. Do not assume those tests are sufficient.

First inspect the implementation and map the changed behavior against existing
test coverage.

Verify applicable scenarios including:

- ajay receives only accounts 10001 and 10002
- john receives only account 20001 in local mode
- results are sorted deterministically by accountId
- an authenticated subject with no accounts receives 200 []
- a token with no subject does not cause a server error
- missing authentication returns 401
- malformed token returns 401
- expired token returns 401
- invalid signature returns 401
- wrong RSA issuer returns 401
- valid token without SCOPE_accounts.read returns 403
- ADMIN does not bypass account ownership
- default-profile behavior
- local/HMAC behavior
- RSA behavior
- local,rsa profile isolation
- existing GET /api/accounts/{accountId} behavior remains unchanged

Reuse the existing JWT helpers and tests.

Do not duplicate coverage unnecessarily. If existing tests already adequately
cover a scenario, report that rather than adding another test.

Do not modify production code.

If you identify a production defect, report it separately instead of silently
fixing it.

Run the smallest relevant tests first, followed by:

mvn clean verify

Report:
1. Tests inspected
2. Tests added or changed
3. Existing coverage that was sufficient
4. Coverage gaps found
5. Commands actually executed
6. Actual test results
7. Any production defects or unresolved risks

Do not commit.
```

## 2. Resolve review finding N-1

```text
Use the test-automation-engineer agent to address confirmed review finding N-1.

Finding N-1:
docs/DESIGN.md states that an unscoped GET /api/accounts request returns
403 in every profile, but this specific behavior is not currently tested
under the combined local,rsa profile.

Add the smallest focused test to RsaProfileIsolationTests proving that:

- local and rsa profiles are both active
- a valid RSA JWT without SCOPE_accounts.read
- calling GET /api/accounts
- returns 403

Reuse existing RSA token-generation infrastructure.

Do not change production code.
Do not modify unrelated tests.
Do not commit.

Run the relevant targeted test.

Then run:
mvn clean verify

Report the actual results.
```

## Suggested usage

Use this agent after implementation. Its job is to identify meaningful missing coverage, avoid redundant tests, exercise the actual security boundary, and report production defects instead of silently changing production code.
