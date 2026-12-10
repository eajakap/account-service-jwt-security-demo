# Keycloak Integration - AI-Assisted Development Record

This folder archives the prompts used to investigate, implement, test, and independently review the Keycloak resource-server integration for Account Service.

## Workflow

1. **Claude / spring-developer**
   - Investigated a separate `keycloak` Spring profile.
   - Designed Docker-hosted Keycloak 26.8.2 integration.
   - Verified issuer, JWKS networking, PKCE, `customer_id`, audience, roles, and realm import against a live Keycloak container.
   - Implemented the Keycloak resource-server profile and Docker assets.
   - Fixed independent-review findings K-1 and K-2.

2. **Claude / test-automation-engineer**
   - Independently audited the uncommitted Keycloak implementation.
   - Mapped authentication, authorization, ownership, profile isolation, Docker configuration, and realm security to automated coverage.
   - Ran focused tests and `mvn clean verify`.

3. **GitHub Copilot / code-reviewer**
   - Performed an independent read-only security review.
   - Reported K-1: Keycloak tokens without `exp` were accepted.
   - Reported K-2: `docker/.env` was not excluded from the Docker build context.
   - Re-reviewed both fixes and confirmed them resolved without regression.

4. **Human review**
   - Approved architecture and security decisions.
   - Reviewed profile changes, Keycloak security configuration, account ownership abstraction, YAML, Docker/Compose configuration, realm import, tests, and staged Git changes.

## Result

The integration adds a separate `keycloak` profile where Keycloak is the external OAuth2/OIDC authorization server and Account Service is only a resource server. Local/HMAC and RSA demo profiles remain available with precedence `keycloak > rsa > local`.

## Prompt archive

- [Claude spring-developer prompts](claude/spring-developer-prompts.md)
- [Claude test-automation-engineer prompts](claude/test-automation-engineer-prompts.md)
- [GitHub Copilot code-reviewer prompts](github-copilot/code-reviewer-prompts.md)
