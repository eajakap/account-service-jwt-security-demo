# GET `/api/accounts` Enhancement

This folder archives the prompts used to implement, test, and independently
review the account-list enhancement in Account Service.

## Enhancement overview

The enhancement adds `GET /api/accounts`, which returns the accounts owned by
the authenticated caller. The endpoint must require JWT authentication and
`SCOPE_accounts.read`. Ownership is derived exclusively from the verified JWT
subject; callers cannot select another customer, and `ADMIN` does not bypass
the scope or ownership checks. An authenticated subject with no matching
accounts receives `200 OK` with an empty JSON array. Results are ordered
deterministically by `accountId`.

The enhancement preserves the existing `GET /api/accounts/{accountId}`
behavior and local/HMAC, default, RSA, and combined `local,rsa` profile
behavior. It does not introduce a database, repository, dependency, or
additional security configuration.

## Verification focus

The prompts call for focused coverage of returned accounts and ordering,
empty results, missing or invalid authentication, insufficient scope,
ownership enforcement, and profile isolation. Security tests should exercise
the real JWT verification boundary, including signed tokens and invalid
signatures, rather than mocking away token validation. The combined
`local,rsa` profile test also verifies that a valid RSA token without the
account-read scope is denied access to the list endpoint.

The README and design documentation are expected to describe the endpoint's
scope requirement, ownership behavior, and empty-list response accurately.

## Prompt archive

- [Claude spring-developer prompts](claude/spring-developer-prompts.md) —
  implementation investigation and approval workflow, endpoint implementation,
  related documentation cleanup, and a separate JaCoCo tooling prompt.
- [Claude test-automation-engineer prompts](claude/test-automation-engineer-prompts.md) —
  independent test audit and focused profile-isolation regression coverage.
- [GitHub Copilot code-reviewer prompts](github-copilot/code-reviewer-prompts.md) —
  independent review and follow-up verification of the regression test.

The prompts distinguish the account-list change from the later JaCoCo
build-tooling enhancement; the latter is archived for context and is not part
of the endpoint behavior.
