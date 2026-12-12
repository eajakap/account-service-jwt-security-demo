# OIDC Enhancement Prompt Archive

This archive documents the AI-assisted workflow used to add OpenID Connect (OIDC) browser authentication through Keycloak while preserving the existing OAuth2/JWT Resource Server behavior.

## Provenance

| Stage | Agent | Environment |
|---|---|---|
| Development | `spring-developer` | Claude |
| Testing | `test-automation-engineer` | Claude |
| Code review | `code-reviewer` | GitHub Copilot |
| Security assessment | `security-engineer` | Claude |
| Deployment verification | `deployment-engineer` | GitHub Copilot |
| Documentation | `user-guide-writer` | Claude |

## Workflow

`spring-developer -> test-automation-engineer -> code-reviewer -> security-engineer -> deployment-engineer -> user-guide-writer -> human review`

## Scope

The enhancement added Authorization Code + PKCE S256 browser login, a separate OIDC security chain, `/profile`, RP-initiated logout, expanded OIDC negative-path tests, security/deployment gates, and synchronized documentation.

## Important findings

- **SEC-001:** Spring Security redirect DEBUG logging exposed the OIDC logout URL containing `id_token_hint`. The remediation pinned `DefaultRedirectStrategy` at INFO while retaining broader DEBUG diagnostics, and a regression test was added.
- **DEP-001:** LOCAL-DEMO Docker ports were initially published on wildcard interfaces. The archived DEP-001 prompt is a request to perform re-verification, not an execution transcript. The historical outcome summary is that DEP-001 was subsequently closed after loopback-only bindings were independently verified: Account Service on `127.0.0.1:8080` and Keycloak on `127.0.0.1:8180`, with Docker-internal communication remaining on `keycloak:8080`.
- **Test fixture isolation:** `TestJwksServer` mutable OIDC response state was changed to one-shot/reset behavior. Parallel OIDC test execution remains a future hardening consideration.

## Historical accuracy

All prompts are labeled **RECONSTRUCTED**. They are reconstructed from the development record, retained interaction context, repository evidence, and verified implementation. They preserve the intent and constraints of the workflow but are not represented as verbatim conversational transcripts. A prompt may be promoted to **EXACT** later only if a contemporaneous source containing its original wording is recovered.

## Files

### Claude
- `spring-developer-prompts.md`
- `test-automation-engineer-prompts.md`
- `security-engineer-prompts.md`
- `user-guide-writer-prompts.md`

### GitHub Copilot
- `code-reviewer-prompts.md`
- `deployment-engineer-prompts.md`

No real secrets, tokens, private keys, authorization codes, PKCE verifiers, or `docker/.env` contents belong in this archive.
