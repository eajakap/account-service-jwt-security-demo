# GitHub Copilot - Code Reviewer Prompt Archive

## Platform
GitHub Copilot

## Agent
`code-reviewer`

## Enhancement
Independent read-only security review of the Keycloak integration.

## Prompt 1 - Full independent review

```text
Review the complete current uncommitted Keycloak integration using the code-reviewer agent.

This is an independent security/correctness review. Do not modify files, apply fixes, stage, or commit. Do not assume Claude developer/test conclusions are correct.

Review all tracked/untracked Account Service changes plus relevant surrounding security code.

Verify:
- trust boundary: RS256, timestamps, exact issuer, audience account-service, valid customer_id
- rejection of HMAC/local RSA/unsigned/malformed/untrusted tokens
- strict customer_id type/format, principal-name mapping, no fallback or caller override
- accounts.read -> SCOPE_accounts.read; only USER/ADMIN from realm_access.roles; ADMIN bypasses neither scope nor ownership
- all profile combinations and absence of conflicting local/RSA beans in keycloak mode
- token-issuing controllers are absent/unavailable
- fixed issuer plus environment-specific JWKS, no validation fallback on outage
- Docker/Compose security, realm import, bootstrap credential handling, build-context exposure
- realm file has no private keys, secrets, tokens, sessions, hashes, or production credentials
- test architecture uses real signatures and real production decoder, no Docker dependency, reliable cleanup/discovery
- no regressions to no-profile/local/rsa/local+rsa behavior
- README/DESIGN/CLAUDE accuracy
- no secrets or generated sensitive data in the diff

Run read-only/test-generated checks only when materially helpful; at minimum inspect the full diff and run `git diff --check`. Do not unnecessarily repeat the full live smoke test.

Report merge assessment, findings by severity with stable IDs/file/lines/scenario/impact/fix/confidence, meaningful test gaps, documentation findings, positive observations, and verification limits. If none, state: `No material defects found in the reviewed change.`
```

## Findings produced

- **K-1 MEDIUM:** a trusted correctly signed Keycloak token without `exp` could authenticate indefinitely.
- **K-2 MEDIUM:** `docker/.env` was not excluded from the Docker build context.

## Prompt 2 - Narrow verification of K-1 and K-2

```text
Use the code-reviewer agent to verify only findings K-1 and K-2 from the previous Keycloak integration review.

Read-only only. Do not modify or commit.

K-1: Confirm the implementation explicitly requires exp in keycloak mode; missing exp -> 401; valid/expired tokens and 60-second skew remain correct; nbf is validated when present but optional; issuer/audience/customer_id remain unchanged; local/RSA behavior is unchanged; regression tests use the real production decoder/security chain; CLAUDE.md matches the invariant.

K-2: Confirm docker/.env is excluded by Dockerfile.dockerignore and .gitignore; the image build does not need it; the committed template remains available; credentials were not moved into Dockerfile/Compose/build args/source/tracked files.

Inspect only changes needed for K-1/K-2 plus corresponding documentation. Report each as RESOLVED/UNRESOLVED with evidence, regression, and confidence. Conclude exactly whether both are resolved with no regression or further correction is required.
```

## Verification result recorded during the workflow

K-1 and K-2 were independently reported as resolved, with no regression found.
