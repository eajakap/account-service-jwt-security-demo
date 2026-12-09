# Account Service Design

## Purpose and architecture

This Java 17 / Spring Boot application demonstrates JWT authentication, scope-based authorization, role/authority checks, and account ownership checks. It is a local interview/demo application, not a production identity platform.

The application performs token issuance and resource-server duties in the same process. It does **not** use an external authentication server or Spring Authorization Server. Spring Security's OAuth2 Resource Server support validates incoming bearer tokens; that dependency does not provide an OAuth2/OIDC authorization server.

```text
HTTP Client
  |
  +-- Token request --> Token controller --> Token service --> JwtEncoder
  |
  +-- Bearer request --> Spring Security filter chain
                           |
                           +--> JwtDecoder: verify signature and validate claims
                           +--> JWT authorities conversion
                           +--> Endpoint authorization
                                  |
                                  +--> AccountController --> AccountService
                                         |
                                         +--> JWT subject / account owner check
```

`AccountService` stores sample accounts in memory. There is no database, external user directory, API gateway, or remote token-validation call.

## Profile selection

| Active profiles | Security configuration | Token issuance |
|---|---|---|
| None | `SecurityConfig`, HMAC validation | No token-issuing controller |
| `local` | `SecurityConfig`, HMAC validation | `TokenController` / `TokenService` |
| `rsa` | `RsaSecurityConfig`, RSA validation | `RsaAuthController` / `RsaTokenService` |
| `local,rsa` | RSA takes precedence | RSA login only |

`SecurityConfig` has `@Profile("!rsa")`. The local token controller and service have `@Profile("local & !rsa")`. RSA components have `@Profile("rsa")`. These conditions prevent conflicting filter chains and encoder/decoder beans, and prevent unauthenticated local issuance from being used in RSA mode.

`application.yml` loads in all modes. `application-local.yml` loads whenever `local` is active, including alongside `rsa`, but its issuer/lifetime settings are used only by the HMAC token service. There is currently no `application-rsa.yml`: RSA issuer and lifetime are defined in Java. Profile activation does not require a matching YAML file.

## Local HMAC flow

1. The client posts a JSON username to `/api/auth/token`.
2. `TokenController` calls `TokenService`, which accepts only the sample subjects `ajay` and `john`. No password authentication occurs.
3. `NimbusJwtEncoder` signs a JWT with HS256 using `security.jwt.secret`.
4. The client sends the returned token with the `Bearer` authorization scheme on account requests.
5. `NimbusJwtDecoder` verifies the signature with the same shared secret and applies default timestamp validation.

The secret defaults to a demo value in `application.yml` and can be overridden with `JWT_SECRET`. The issuer and 900-second lifetime come from `application-local.yml`. The issuer is included in issued HMAC tokens, but the HMAC decoder does not currently enforce an expected issuer or audience.

This endpoint intentionally allows impersonation of the sample users for local testing. It must not be enabled in production.

## RSA username/password flow

```text
POST /auth/login
  --> RsaAuthController: validate LoginRequest
  --> RsaTokenService
        --> AuthenticationManager (ProviderManager)
              --> DaoAuthenticationProvider
                    --> InMemoryUserDetailsManager: find user
                    --> BCryptPasswordEncoder: verify password
        --> NimbusJwtEncoder: sign RS256 token with RSA private key
  <-- LoginResponse: accessToken, tokenType, expiresIn
```

`LoginRequest` and `LoginResponse` are records in the `model` package. `@Valid` and `@NotBlank` reject missing or blank credentials. Authentication failures return a generic **401** rather than revealing whether the username exists. Successful login responses use `Cache-Control: no-store`.

The demo users are created in `RsaSecurityConfig.userDetailsService`:

| User | Authorities | Account ownership |
|---|---|---|
| `ajay` | `USER` | `10001`, `10002` |
| `admin` | `USER`, `ADMIN` | None |

Passwords are checked against BCrypt hashes in memory; the fixed demo credentials are documented in [README.md](README.md). There is no RSA login for `john`.

At startup, `rsaKeyPair` generates a 2048-bit RSA key pair. `NimbusJwtEncoder` signs with the private key; `NimbusJwtDecoder` verifies with the public key and validates timestamps and issuer `account-service-rsa`. There is no audience validation.

Keys are not persisted or published as JWKS. Restarting invalidates existing RSA tokens, and separately started instances cannot validate each other's tokens. HMAC and RSA tokens are not interchangeable.

## JWT claims and authority mapping

Both issuers produce 15-minute tokens by default:

| Claim | Purpose |
|---|---|
| `sub` | Sample username / authenticated username; used for account ownership |
| `iat` | Issued-at timestamp |
| `exp` | Expiration timestamp |
| `iss` | `account-service-local` for local issuance; `account-service-rsa` for RSA |
| `scope` | `accounts.read` |
| `authorities` | RSA only: authenticated user's authorities |

RSA lifetime is fixed at 900 seconds in `RsaTokenService`; HMAC lifetime is configurable through the local YAML.

In HMAC mode, Spring's default converter maps `scope: accounts.read` to `SCOPE_accounts.read`.

In RSA mode, the `jwtAuthenticationConverter` bean combines two conversions:

- The default scope converter produces `SCOPE_accounts.read`.
- A second converter reads `authorities` with an empty prefix, producing `USER` and/or `ADMIN`, not `ROLE_USER` or `SCOPE_ADMIN`.

The RSA issuer writes an array such as `["USER", "ADMIN"]`. The converter also supports a space-delimited string such as `"USER ADMIN"`. Combining both converters preserves account scope checks while supporting `hasAuthority("ADMIN")`.

JWT claims are signed, not encrypted. Clients must treat the token as a credential and must not put secrets in its payload.

## Authorization rules

| Endpoint | HMAC/local mode | RSA mode |
|---|---|---|
| `GET /actuator/health` | Public | Public |
| `POST /api/auth/token` | Public; controller exists only with `local` | Denied; controller disabled |
| `POST /auth/login` | Controller not enabled | Public credential-based login |
| `GET /api/public` | Controller not enabled | Public |
| `GET /api/admin` | Controller not enabled | Requires `ADMIN` |
| `GET /api/accounts/{accountId}` | Requires `SCOPE_accounts.read` and ownership | Same |
| Other requests | Authentication required | Authentication required |

Account authorization has two layers: the filter chain requires `SCOPE_accounts.read`, then `AccountController` requires JWT `sub` to equal the account's `customerId`. `ADMIN` does not bypass ownership. Both an unknown account ID and an account owned by another user produce **403**.

Missing, invalid, or expired bearer tokens on protected endpoints produce **401**. A valid token with insufficient authority produces **403**; Spring may describe this as `insufficient_scope`, including when the missing authority is `ADMIN`.

## Sessions, CSRF, and errors

RSA mode uses `SessionCreationPolicy.STATELESS`: Spring Security does not create or use an HTTP session to retain authentication. Every protected request must carry a bearer token. This does not prohibit unrelated application code from creating a session.

RSA mode disables CSRF for this header-based bearer API; it does not authenticate through automatically submitted browser cookies. Changing to cookie-based authentication would require revisiting CSRF protection.

The HMAC configuration retains default session behavior and CSRF protection, except that `/api/auth/token` is excluded from CSRF checks. A preserved `JSESSIONID` cookie is not a substitute for sending the bearer token.

RSA mode permits `DispatcherType.ERROR` so error dispatches can render their original status without a second authentication failure. HMAC mode does not have that exemption: validation or request-body errors dispatched to `/error` can appear as **401** rather than the controller's original error status.

## Demo limitations and production direction

Neither custom token endpoint implements a standard OAuth2 grant or OIDC flow. There are no refresh tokens, logout/revocation mechanism, registration, MFA, or persistent users. With no revocation mechanism, issued tokens normally remain usable until expiry unless the relevant signing key changes.

A production design should delegate authentication and token issuance to a trusted OAuth2/OIDC provider, such as Keycloak, Okta, or Microsoft Entra ID, or use a separately designed Spring Authorization Server deployment. Account Service would retain its resource-server and ownership checks, validate the trusted issuer and audience, and obtain verification keys through managed configuration/JWKS.

Other necessary production changes include HTTPS, managed signing secrets/keys and rotation, persistent user/account storage, secure credential provisioning, login abuse controls, and an explicit token lifecycle policy. Current Spring Security DEBUG logging is for local diagnostics and should be reviewed before deployment.

## Verification and local usage

`TokenControllerTests` covers local token issuance and account access. `RsaAuthenticationTests` covers RSA login, claims, account/admin authorization, malformed login requests, and missing/invalid/expired tokens. `RsaProfileIsolationTests` checks RSA bean isolation when both profiles are active.

See [README.md](README.md) for IntelliJ profile setup, runnable HTTP Client requests, expected response codes, and Docker instructions.
