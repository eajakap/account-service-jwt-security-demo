# Account Service Design

## Purpose and architecture

This Java 17 / Spring Boot application demonstrates JWT authentication, scope-based authorization, role/authority checks, and account ownership checks. It is a local interview/demo application, not a production identity platform.

In the `local` and `rsa` profiles, the application performs token issuance and resource-server duties in the same process. In the `keycloak` profile, a locally run Keycloak server is the external authorization server: it authenticates users and issues all tokens, and Account Service issues none. Account Service is an OAuth2 resource server for the Bearer-token API and an OIDC client / relying party for browser login, in separate filter chains. The application never uses Spring Authorization Server. Spring Security's OAuth2 Resource Server support validates incoming bearer tokens; that dependency does not provide an OAuth2/OIDC authorization server.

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
                                         +--> verified owner identity / account owner check
                                              (sub in local/rsa, customer_id in keycloak)
```

`AccountService` stores sample accounts in memory. There is no database, API gateway, or token-introspection call. Only the `keycloak` profile uses an external identity provider. As a resource server it contacts Keycloak only to fetch the public signing keys (JWKS). The same profile also makes Account Service an OpenID Connect client for browser login; see [OIDC browser login](#oidc-browser-login-oauth2-client).

## Profile selection

| Active profiles | Security configuration | Token issuance |
|---|---|---|
| None | `SecurityConfig`, HMAC validation | No token-issuing controller |
| `local` | `SecurityConfig`, HMAC validation | `TokenController` / `TokenService` |
| `rsa` | `RsaSecurityConfig`, RSA validation | `RsaAuthController` / `RsaTokenService` |
| `local,rsa` | RSA takes precedence | RSA login only |
| `keycloak`, `local,keycloak`, `rsa,keycloak`, `local,rsa,keycloak` | `KeycloakSecurityConfig`, Keycloak JWKS validation, plus `KeycloakOidcLoginConfig` for browser login | None in Account Service (Keycloak issues tokens) |

Precedence is `keycloak` > `rsa` > `local`.

| Component | `@Profile` |
|---|---|
| `KeycloakSecurityConfig`, `KeycloakOidcLoginConfig`, `OidcProfileController` (`/profile`) | `keycloak` |
| `SecurityConfig` (HMAC) | `!rsa & !keycloak` |
| `RsaSecurityConfig`, `RsaAuthController`, `RsaTokenService` | `rsa & !keycloak` |
| `TokenController`, `TokenService` | `local & !rsa & !keycloak` |
| `RsaDemoController` (`/api/public`, `/api/admin`) | `rsa \| keycloak` |

These conditions prevent conflicting filter chains and encoder/decoder beans, and prevent unauthenticated local issuance from being used in RSA or Keycloak mode. They matter especially for Keycloak: Spring Boot creates the Keycloak `JwtDecoder` only when no other `JwtDecoder` bean exists, so an active HMAC configuration would otherwise silently replace it. `KeycloakProfileIsolationTests` checks all four Keycloak combinations.

`application.yml` loads in all modes. `application-local.yml` loads whenever `local` is active, including alongside `rsa`, but its issuer/lifetime settings are used only by the HMAC token service. There is currently no `application-rsa.yml`: RSA issuer and lifetime are defined in Java. Profile activation does not require a matching YAML file. `application-keycloak.yml` holds the fixed Keycloak issuer and audience and an environment-overridable JWKS URL.

### Startup and profile selection

```mermaid
sequenceDiagram
    participant IDE as IntelliJ / Docker
    participant Boot as Spring Boot
    participant Config as Security configuration
    participant Keys as Signing / verification keys

    IDE->>Boot: Start with active profiles
    Boot->>Boot: Load application.yml and active profile YAML
    alt keycloak is active (with or without local/rsa)
        Boot->>Config: Activate KeycloakSecurityConfig and RsaDemoController
        Note over Boot,Config: HMAC, RSA, and local token issuance disabled
        Boot->>Config: Auto-configure JwtDecoder (JWKS URL, issuer, audience, customer_id validator)
        Note over Config,Keys: Keycloak keys are fetched on first use, not at startup
        Config->>Config: Configure stateless JWT filter chain and Keycloak authority converter
    else rsa is active without keycloak (including local,rsa)
        Boot->>Config: Activate RsaSecurityConfig and RSA controllers/services
        Note over Boot,Config: HMAC configuration and local token issuance disabled
        Config->>Keys: Generate 2048-bit RSA key pair
        Keys-->>Config: Private key for signing, public key for verification
        Config->>Config: Register BCrypt users and AuthenticationManager
        Config->>Config: Configure stateless JWT filter chain and authority converter
    else local is active without rsa or keycloak
        Boot->>Config: Activate SecurityConfig and local token controller/service
        Config->>Keys: Read shared secret (JWT_SECRET override supported)
        Keys-->>Config: Same HMAC key for signing and verification
        Config->>Config: Configure JWT filter chain and default scope converter
    else None of local, rsa, or keycloak is active
        Boot->>Config: Activate HMAC validation only
        Note over Boot,Config: No token-issuing controller is registered
    end
    Boot-->>IDE: Application ready on port 8080
```

## Local HMAC flow

1. The client posts a JSON username to `/api/auth/token`.
2. `TokenController` calls `TokenService`, which accepts only the sample subjects `ajay` and `john`. No password authentication occurs.
3. `NimbusJwtEncoder` signs a JWT with HS256 using `security.jwt.secret`.
4. The client sends the returned token with the `Bearer` authorization scheme on account requests.
5. `NimbusJwtDecoder` verifies the signature with the same shared secret and applies default timestamp validation.

The secret defaults to a demo value in `application.yml` and can be overridden with `JWT_SECRET`. The issuer and 900-second lifetime come from `application-local.yml`. The issuer is included in issued HMAC tokens, but the HMAC decoder does not currently enforce an expected issuer or audience.

This endpoint intentionally allows impersonation of the sample users for local testing. It must not be enabled in production.

```mermaid
sequenceDiagram
    participant Client as HTTP Client
    participant Security as Spring Security
    participant MVC as Spring MVC
    participant Controller as TokenController
    participant Service as TokenService
    participant Encoder as NimbusJwtEncoder

    Client->>Security: POST /api/auth/token (JSON username, no bearer token)
    Security->>MVC: Permit request (token path excluded from CSRF)
    alt Missing or unreadable JSON body
        MVC-->>Client: Request error (error dispatch can mask status as 401)
    else Body is readable
        MVC->>Controller: createToken(request)
        Controller->>Service: createToken(username)
        alt Username is not ajay or john
            Service-->>Controller: IllegalArgumentException
            Controller-->>MVC: 400 response status exception
            MVC-->>Client: Error dispatch can mask 400 as 401
        else Known sample user
            Service->>Service: Build sub, iss, iat, exp and scope claims
            Note over Service: No credential authentication<br/>Default lifetime 900 seconds
            Service->>Encoder: Encode claims using HS256 and shared secret
            Encoder-->>Service: Signed JWT
            Service-->>Controller: IssuedToken
            Controller-->>Client: 200 (accessToken, tokenType=Bearer, expiresIn)
        end
    end
    Note over Client: Send returned token on subsequent protected requests
```

## RSA username/password flow

```mermaid
sequenceDiagram
    participant Client as HTTP Client
    participant Web as Security / Spring MVC
    participant Controller as RsaAuthController
    participant Service as RsaTokenService
    participant Manager as ProviderManager
    participant Provider as DaoAuthenticationProvider
    participant Users as InMemoryUserDetailsManager
    participant BCrypt as BCryptPasswordEncoder
    participant Encoder as NimbusJwtEncoder

    Client->>Web: POST /auth/login (JSON username and password, no token)
    Note over Web: Public login path<br/>CSRF disabled, stateless security
    Web->>Web: Deserialize and validate LoginRequest
    alt Missing body or missing/blank credentials
        Web-->>Client: 400 Bad Request
    else Valid request shape
        Web->>Controller: login(request)
        Controller->>Service: login(username, password)
        Service->>Manager: authenticate(unauthenticated username/password token)
        Manager->>Provider: authenticate(credentials)
        Provider->>Users: loadUserByUsername(username)
        Users-->>Provider: User details or user-not-found error
        opt User exists
            Provider->>BCrypt: matches(submitted password, stored hash)
            BCrypt-->>Provider: Match result
        end
        alt User unknown or password incorrect
            Provider-->>Manager: AuthenticationException
            Manager-->>Service: AuthenticationException
            Service-->>Controller: AuthenticationException
            Controller-->>Client: 401 Invalid username or password
        else Credentials accepted
            Provider-->>Manager: Authenticated user and authorities
            Manager-->>Service: Authentication
            Service->>Service: Build issuer, subject, timestamps, scope and authorities
            Service->>Encoder: Sign RS256 JWT with RSA private key
            Encoder-->>Service: Signed JWT
            Service-->>Controller: LoginResponse (900-second lifetime)
            Controller-->>Client: 200 LoginResponse (Cache-Control: no-store)
        end
    end
    Note over Client,Web: No login session is established<br/>Subsequent requests need the JWT
```

`LoginRequest` and `LoginResponse` are records in the `model` package. `@Valid` and `@NotBlank` reject missing or blank credentials. Authentication failures return a generic **401** rather than revealing whether the username exists. Successful login responses use `Cache-Control: no-store`.

The demo users are created in `RsaSecurityConfig.userDetailsService`:

| User | Authorities | Account ownership |
|---|---|---|
| `ajay` | `USER` | `10001`, `10002` |
| `admin` | `USER`, `ADMIN` | None |

Passwords are checked against BCrypt hashes in memory; the fixed demo credentials are documented in [README.md](../README.md). There is no RSA login for `john`.

At startup, `rsaKeyPair` generates a 2048-bit RSA key pair. `NimbusJwtEncoder` signs with the private key; `NimbusJwtDecoder` verifies with the public key and validates timestamps and issuer `account-service-rsa`. There is no audience validation.

Keys are not persisted or published as JWKS. Restarting invalidates existing RSA tokens, and separately started instances cannot validate each other's tokens. HMAC and RSA tokens are not interchangeable.

## Keycloak resource-server flow

Keycloak 26.8.2 runs from `docker/compose.keycloak.yaml` in `start-dev` mode on host port 8180 and imports `docker/keycloak/account-demo-realm.json`. The public client `account-service-cli` allows only Authorization Code with PKCE (S256), with the single redirect URI `http://127.0.0.1:8765/callback`. Password, implicit, client-credentials, and device grants are disabled.

```mermaid
sequenceDiagram
    participant User as User / browser
    participant Client as HTTP Client (PKCE)
    participant KC as Keycloak (localhost:8180)
    participant Filter as Account Service security
    participant Controller as AccountController

    Client->>User: Open authorization endpoint (code_challenge S256, scope openid accounts.read)
    User->>KC: Sign in
    KC-->>Client: Redirect to http://127.0.0.1:8765/callback with code
    Client->>KC: Token request (code + code_verifier)
    KC-->>Client: RS256 access token (iss, aud, customer_id, scope, realm_access)
    Client->>Filter: GET /api/accounts with Bearer token
    Filter->>KC: Fetch JWKS (first use, unknown kid, or cache refresh)
    Filter->>Filter: Verify signature, required exp, optional nbf, iss, aud, customer_id
    alt Validation fails
        Filter-->>Client: 401 invalid_token
    else Missing SCOPE_accounts.read
        Filter-->>Client: 403 insufficient_scope
    else Valid
        Filter->>Controller: Authentication name = customer_id
        Controller-->>Client: 200 accounts owned by customer_id
    end
```

### Issuer, keys, and audience

`KC_HOSTNAME=http://localhost:8180` fixes Keycloak's frontend URL. Live verification against 26.8.2 confirmed that both the discovery `issuer` and the token `iss` are exactly `http://localhost:8180/realms/account-demo`, including when discovery is requested from inside the Docker network. Discovery from a container therefore points back to `localhost`, so the design does not use issuer-based discovery. It sets the JWKS URL explicitly and checks the issuer as a fixed string:

| Setting | Host mode | Docker mode |
|---|---|---|
| `issuer-uri` (string comparison only) | `http://localhost:8180/realms/account-demo` | same |
| `jwk-set-uri` | `http://localhost:8180/realms/account-demo/protocol/openid-connect/certs` | `http://keycloak:8080/realms/account-demo/protocol/openid-connect/certs` via `KEYCLOAK_JWK_SET_URI` |
| `audiences` | `account-service` (fixed, not overridable) | same |

Spring Boot 3.2.9 builds a `NimbusJwtDecoder` from these properties. Its validator is the combination of:
- the default timestamp validator with the issuer check;
- an `aud` validator requiring `account-service` (string or array form);
- every `OAuth2TokenValidator<Jwt>` bean.

Spring's timestamp validator checks `exp` and `nbf` (with 60 seconds of clock skew) only when they are present. `KeycloakSecurityConfig` therefore contributes two validator beans:
- one requiring an `exp` claim;
- one requiring a valid `customer_id`.

`nbf` remains optional. Tests confirm the production decoder rejects an otherwise valid token missing either claim. These beans exist only in the `keycloak` profile and are consumed only by Boot's auto-configured decoder; the HMAC and RSA decoders are explicit beans with their own validators. Signing keys are fetched lazily, so Keycloak need not be running at Account Service startup.

When the JWKS cannot be fetched (for example, Keycloak is stopped and no key is cached), Spring Security raises `AuthenticationServiceException` and the container returns **500**. Live testing confirmed this; there is no fallback to HMAC/RSA validation and no unverified token is accepted. Keys already cached by a running instance keep validating unexpired tokens.

### Claims, authorities, and ownership

| Claim | Use |
|---|---|
| `iss`, `aud`, `exp` (required), `nbf` (optional), signature | Validated; failure or a missing `exp` gives 401 |
| `customer_id` | Required single string matching `[A-Za-z0-9_-]{1,64}`; becomes the authentication name and account owner. Missing or invalid gives 401 `invalid_token` |
| `scope` | `SCOPE_*` authorities (`accounts.read` is an optional client scope) |
| `realm_access.roles` | Only `USER` and `ADMIN` become unprefixed authorities |
| `sub`, `preferred_username` | Not used for authorization (`sub` is a Keycloak UUID; usernames are mutable) |
| `resource_access`, `authorities` | Ignored in Keycloak mode |

`customer_id` comes from a managed Keycloak user-profile attribute: users can view it, only admins can edit it. A dedicated default client scope, `account-service`, emits it to the access token (not the ID token) together with the audience mapper. A token requested without `accounts.read` therefore still carries `aud` and `customer_id`, and receives **403** rather than **401**.

A token without a usable `customer_id` cannot identify an account owner for this resource server, so it is treated as invalid: **401**, like a wrong audience or issuer. It never falls back to another claim. The demo client uses `fullScopeAllowed=false` with scope mappings for `USER` and `ADMIN` only, so Keycloak's default roles are not emitted.

The realm file includes Keycloak's built-in client scopes (`basic`, `roles`, `profile`, `email`, `web-origins`, `acr`) and sets them as realm defaults. During live verification, an import that listed only custom scopes suppressed the built-ins, and tokens lacked `sub`, `preferred_username`, and `realm_access`.

## OIDC browser login (OAuth2 client)

OAuth2 is about **delegated authorization**: an access token lets a client call an API. OpenID Connect adds **authentication** on top: an ID token tells a client who signed in. In the `keycloak` profile, Account Service plays both roles, in separate filter chains:

| Role | Spring Security feature | Filter chain (order) | Paths | Keycloak client |
|---|---|---|---|---|
| OIDC client / relying party | `oauth2Login` (`spring-boot-starter-oauth2-client`) | `oidcLoginSecurityFilterChain` in `KeycloakOidcLoginConfig` (1) | `/oauth2/**`, `/login/**`, `/profile`, `/logout` | `account-service-web` |
| OAuth2 resource server | `oauth2ResourceServer().jwt()` | `securityFilterChain` in `KeycloakSecurityConfig` (2) | Everything else, including `/api/**` | Tokens from `account-service-cli` |

The browser chain has a `securityMatcher`, so the resource-server chain is unchanged and still handles every other request. The browser chain uses an HTTP session, which holds the authorization request (`state`, `nonce`, PKCE verifier) and then the authenticated `OidcUser`. It keeps Spring Security's default CSRF protection because it authenticates with a cookie. The API chain stays stateless with CSRF disabled. A browser session therefore never authenticates `/api/**`, and a Bearer token never authenticates `/profile`. The browser chain has no resource-server support, so `/profile` with only a Bearer token redirects to login.

```mermaid
sequenceDiagram
    participant Browser
    participant App as Account Service (OIDC chain)
    participant KC as Keycloak (localhost:8180)

    Browser->>App: GET /profile (no session)
    App-->>Browser: 302 /oauth2/authorization/keycloak
    Browser->>App: GET /oauth2/authorization/keycloak
    App->>App: Save state, nonce, PKCE verifier in session
    App-->>Browser: 302 KC /auth?response_type=code&client_id=account-service-web&scope=openid profile email&state&nonce&code_challenge(S256)
    Browser->>KC: Sign in
    KC-->>Browser: 302 /login/oauth2/code/keycloak?code&state
    Browser->>App: GET /login/oauth2/code/keycloak?code&state
    App->>App: Match state with the saved request
    App->>KC: POST token endpoint (code, code_verifier, client_secret_basic) [back channel]
    KC-->>App: ID token + access token (+ refresh token)
    App->>KC: Fetch JWKS; GET userinfo [back channel]
    App->>App: Verify ID token signature, iss, aud=account-service-web, exp/iat, nonce
    App-->>Browser: 302 /profile (new session id)
    Browser->>App: GET /profile (session cookie)
    App-->>Browser: 200 {subject, preferredUsername, email, givenName, familyName}
```

### Configuration

The registration uses the standard `spring.security.oauth2.client.registration.keycloak` and `provider.keycloak` properties in `application-keycloak.yml`: scopes `openid`, `profile`, and `email`, `client_secret_basic`, and redirect URI `{baseUrl}/login/oauth2/code/{registrationId}`. As with the resource server, **issuer discovery is not used**. Discovery would require Keycloak at startup, and inside Docker the fixed issuer points back at the container. Endpoints are therefore set explicitly:

| Endpoint | Channel | Value |
|---|---|---|
| Authorization, end-session | Browser (front channel) | Fixed `http://localhost:8180/realms/account-demo/...` |
| Token, JWKS, userinfo | Server (back channel) | `localhost:8180` by default; `keycloak:8080` in Docker via `KEYCLOAK_TOKEN_URI`, `KEYCLOAK_JWK_SET_URI`, `KEYCLOAK_USER_INFO_URI` |

`KeycloakOidcLoginConfig` builds the `ClientRegistrationRepository` from those properties. It adds the two values discovery would otherwise supply:
- the issuer, which is the same fixed value the resource server uses, so the ID token `iss` is validated;
- the `end_session_endpoint` metadata, which enables RP-initiated logout.

It also adds PKCE (S256) to the confidential client. The client secret comes only from `KEYCLOAK_WEB_CLIENT_SECRET` and has no default, so the `keycloak` profile fails at startup without it.

### Keycloak client `account-service-web`

| Setting | Value | Why |
|---|---|---|
| Client authentication | On (confidential), `client-secret` | A server-side app can keep a secret |
| Secret | `${KEYCLOAK_WEB_CLIENT_SECRET}` placeholder in the realm file | Keycloak substitutes the environment variable at import. No secret is committed |
| Standard flow | On; implicit, direct access (password), service accounts, device grant off | Authorization Code only |
| PKCE | Required, `S256` | Defense in depth against code interception |
| Redirect URI | Exactly `http://localhost:8080/login/oauth2/code/keycloak` | No wildcards |
| Post-logout redirect URI | Exactly `http://localhost:8080/login` | Where Keycloak returns after logout |
| Web origins | None | No browser JavaScript calls Keycloak (no CORS) |
| Default scopes | `basic`, `profile`, `email`, `acr` | Identity claims only. No `account-service` scope, so its tokens lack `aud=account-service` and `customer_id` and are not usable on `/api/**` |
| `fullScopeAllowed` | `false`, no role scope mappings | No realm roles in its tokens |

The resource-server client `account-service-cli` is unchanged.

### Logout

`POST /logout` (CSRF token required; `GET /logout` shows Spring's confirmation form) invalidates the session. `OidcClientInitiatedLogoutSuccessHandler` then redirects to Keycloak's end-session endpoint with `id_token_hint` and `post_logout_redirect_uri=http://localhost:8080/login`. Keycloak ends its SSO session and redirects back. There is no back-channel logout: a Keycloak session ended elsewhere, such as in the admin console, does not end an existing Account Service session. Logout revokes no access token; the OIDC client's tokens stay in memory only and are never returned to the browser.

## JWT claims and authority mapping

Both in-process issuers (`local` and `rsa`) produce 15-minute tokens by default. Keycloak claims are described in [Keycloak resource-server flow](#keycloak-resource-server-flow).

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

| Endpoint | HMAC/local mode | RSA mode | Keycloak mode |
|---|---|---|---|
| `GET /actuator/health` | Public | Public | Public |
| `POST /api/auth/token` | Public; controller exists only with `local` | Denied; controller disabled | Denied; controller disabled |
| `POST /auth/login` | Controller not enabled | Public credential-based login | Denied; controller disabled |
| `GET /api/public` | Controller not enabled | Public | Public |
| `GET /api/admin` | Controller not enabled | Requires `ADMIN` | Requires `ADMIN` (realm role) |
| `GET /api/accounts` | Requires `SCOPE_accounts.read`; returns only the owner's accounts | Same | Same (owner = `customer_id`) |
| `GET /api/accounts/{accountId}` | Requires `SCOPE_accounts.read` and ownership | Same | Same (owner = `customer_id`) |
| Other requests | Authentication required | Authentication required | Authentication required |

Account authorization has two layers. First, the filter chain requires `SCOPE_accounts.read`. Then ownership is enforced against the verified owner identity, `Authentication#getName()`. That is the JWT `sub` in the local and RSA profiles (the default principal claim) and the `customer_id` claim in the Keycloak profile (`JwtAuthenticationConverter.setPrincipalClaimName`). The descriptions of `sub` below apply to the local and RSA profiles. For a single account, `AccountController` requires `sub` to equal the account's `customerId`. Both an unknown account ID and an account owned by another user produce **403**. For the account list, `AccountService.getAccountsForCustomer` returns only accounts whose `customerId` equals `sub`, sorted by `accountId`. The owner is never taken from a request parameter, and a subject with no accounts (or a token without `sub`) receives **200** with `[]`. `ADMIN` does not bypass ownership in either case.

The `/api/accounts/**` matcher in both filter chains also matches the bare `/api/accounts` path, so the list endpoint requires the same scope. Tests in every profile assert that an otherwise valid token without `accounts.read` receives **403** there.

Missing, invalid, or expired bearer tokens on protected endpoints produce **401**. A valid token with insufficient authority produces **403**; Spring may describe this as `insufficient_scope`, including when the missing authority is `ADMIN`.

### Protected account request (both modes)

```mermaid
sequenceDiagram
    participant Client as HTTP Client
    participant Filter as BearerTokenAuthenticationFilter
    participant Provider as JwtAuthenticationProvider
    participant Decoder as NimbusJwtDecoder
    participant Converter as JWT authority converter
    participant Security as Endpoint authorization
    participant Controller as AccountController
    participant Service as AccountService

    Client->>Filter: GET /api/accounts/{accountId}
    alt No bearer token
        Filter->>Security: Continue without JWT authentication
        Security-->>Client: 401 Unauthorized
    else Bearer token provided
        Filter->>Provider: Authenticate bearer token
        Provider->>Decoder: Decode and validate JWT
        Note over Decoder: HMAC: shared key + timestamps<br/>RSA: public key + timestamps + expected issuer<br/>Neither mode validates audience
        alt Malformed token, wrong signature, expired token or other validation failure
            Decoder-->>Provider: JWT validation failure
            Provider-->>Filter: Authentication failure
            Filter-->>Client: 401 Unauthorized
        else JWT valid
            Decoder-->>Provider: Validated Jwt
            Provider->>Converter: Convert claims to authorities
            Note over Converter: Both: scope to SCOPE_accounts.read<br/>RSA also: authorities to USER / ADMIN
            Converter-->>Provider: JwtAuthenticationToken
            Provider-->>Filter: Authenticated token
            Filter->>Security: Set SecurityContext and authorize request
            alt Missing SCOPE_accounts.read
                Security-->>Client: 403 Forbidden
            else Account scope present
                Security->>Controller: getAccount(accountId, authenticated Jwt)
                Controller->>Service: getAccount(accountId)
                Service-->>Controller: Optional account from in-memory map
                Controller->>Controller: Compare Jwt.sub with account.customerId
                alt Account exists and subject owns account
                    Controller-->>Client: 200 Account JSON
                else Account missing or subject is not owner
                    Controller-->>Client: 403 Forbidden
                end
            end
        end
    end
    Note over Security,Controller: ADMIN does not bypass scope or account ownership checks
```

### Account list request (both modes)

`GET /api/accounts` follows the same authentication and scope path as the diagram above. Only the step after authorization differs:

```mermaid
sequenceDiagram
    participant Client as HTTP Client
    participant Security as Endpoint authorization
    participant Controller as AccountController
    participant Service as AccountService

    Client->>Security: GET /api/accounts (validated JWT)
    alt Missing SCOPE_accounts.read
        Security-->>Client: 403 Forbidden
    else Account scope present
        Security->>Controller: getAccounts(authenticated Jwt)
        Controller->>Service: getAccountsForCustomer(Jwt.sub)
        Service-->>Controller: Accounts with customerId == sub, sorted by accountId
        Controller-->>Client: 200 JSON array (empty when the subject owns none)
    end
    Note over Security,Service: Owner comes only from the verified sub.<br/>ADMIN receives only its own accounts
```

### Public and admin requests (RSA mode)

```mermaid
sequenceDiagram
    participant Client as HTTP Client
    participant JWT as JWT authentication filters
    participant Security as Endpoint authorization
    participant Controller as RsaDemoController / Health actuator

    Client->>JWT: GET /api/public or /actuator/health (no token)
    JWT->>Security: Continue anonymously
    Security->>Controller: Public path permitted
    Controller-->>Client: 200 Public message or health JSON

    Client->>JWT: GET /api/admin
    alt Invalid bearer token
        JWT-->>Client: 401 Unauthorized
    else No token
        JWT->>Security: Continue without JWT authentication
        Security-->>Client: 401 Unauthorized
    else Valid token
        JWT->>Security: Authentication with converted authorities
        alt ADMIN authority absent (for example ajay)
            Security-->>Client: 403 insufficient_scope
        else ADMIN authority present
            Security->>Controller: adminEndpoint()
            Controller-->>Client: 200 Admin message
        end
    end
    Note over Client,JWT: Public means no token required, not invalid tokens ignored.<br/>An invalid bearer token on a public path can still cause 401.
```

## Sessions, CSRF, and errors

RSA mode uses `SessionCreationPolicy.STATELESS`: Spring Security does not create or use an HTTP session to retain authentication. Every protected request must carry a bearer token. This does not prohibit unrelated application code from creating a session.

RSA mode disables CSRF for this header-based bearer API; it does not authenticate through automatically submitted browser cookies. Changing to cookie-based authentication would require revisiting CSRF protection.

The HMAC configuration retains default session behavior and CSRF protection, except that `/api/auth/token` is excluded from CSRF checks. A preserved `JSESSIONID` cookie is not a substitute for sending the bearer token.

Keycloak mode follows the RSA settings for its API chain: stateless, CSRF disabled for the bearer API, and `DispatcherType.ERROR` permitted. Its separate OIDC browser-login chain (`/oauth2/**`, `/login/**`, `/profile`, `/logout`) uses a session and keeps CSRF protection enabled. Errors from that chain are dispatched to `/error`, which the API chain permits.

RSA mode permits `DispatcherType.ERROR` so error dispatches can render their original status without a second authentication failure. HMAC mode does not have that exemption: validation or request-body errors dispatched to `/error` can appear as **401** rather than the controller's original error status.

## Demo limitations and production direction

Neither custom token endpoint implements a standard OAuth2 grant or OIDC flow. There are no refresh tokens, logout/revocation mechanism, registration, MFA, or persistent users. With no revocation mechanism, issued tokens normally remain usable until expiry unless the relevant signing key changes.

A production design should delegate authentication and token issuance to a trusted OAuth2/OIDC provider, such as Keycloak, Okta, or Microsoft Entra ID, or use a separately designed Spring Authorization Server deployment. Account Service would retain its resource-server and ownership checks, validate the trusted issuer and audience, and obtain verification keys through managed configuration/JWKS.

The `keycloak` profile demonstrates that delegation locally. Its Keycloak setup is not production-ready:
- `start-dev` over plain HTTP, with a disposable dev-file database;
- synthetic demo passwords in the realm file;
- bootstrap admin credentials from a local `docker/.env`, copied from the committed placeholder-only `docker/keycloak.env.template`; `docker/.env` is never committed and is excluded by `.gitignore` and from the Docker build context by `docker/Dockerfile.dockerignore`;
- no production hostname, reverse proxy, or TLS configuration;
- Compose host ports bound to `127.0.0.1` only (`8080` for Account Service, `8180` for Keycloak), so neither service nor the Keycloak admin console is reachable from other machines.

Access tokens remain valid until expiry (300 seconds) even after logout, because Account Service does not introspect tokens. Refresh tokens are the client's concern. Key rotation relies on JWKS refetching for unknown key IDs.

Other necessary production changes include HTTPS, managed signing secrets/keys and rotation, persistent user/account storage, secure credential provisioning, login abuse controls, and an explicit token lifecycle policy. Spring Security logs at DEBUG for local diagnostics. `org.springframework.security.web.DefaultRedirectStrategy` is held at INFO because, at DEBUG, it logs full redirect URLs and the OIDC logout redirect carries the ID token (`id_token_hint`); `KeycloakOidcLoginTests` verifies that login and logout write no token, authorization code, PKCE verifier, or client secret to the log. DEBUG output still includes signed-in users' identity claims (for example email), so production logging should be INFO or above.

## Verification and local usage

JUnit 5 unit tests under the `controller` and `service` test packages exercise account lookup, ownership decisions, token claim construction, authentication failures, and response mapping without starting Spring. Mockito isolates collaborators; signed-token integration tests separately verify the security filter chain and cryptographic behavior.

`TokenControllerTest` and `TokenControllerMvcTests` cover local token issuance and account access. `RsaAuthenticationTests` covers RSA login, claims, account/admin authorization, malformed login requests, and missing/invalid/expired tokens. `RsaProfileIsolationTests` checks RSA bean isolation when both profiles are active.

Keycloak-mode tests do not need Docker or a running Keycloak. `TestJwksServer` (test utilities) serves a synthetic RSA public key over a loopback HTTP JWKS endpoint, and tests sign real RS256 tokens that the production, Boot-configured decoder verifies.
- `KeycloakSecurityConfigTest` unit-tests the authority converter, the principal claim, and the `customer_id` validator.
- `KeycloakAuthenticationTests` covers ownership by `customer_id` (including `sub`/username mismatches and attempted request-parameter or header overrides), `customer_id`, audience, issuer, timestamp, and signature failures (401), missing scope and role mapping (403), and admin behavior.
- `KeycloakJwksUnavailableTests` checks the no-fallback behavior when the JWKS is unreachable.
- `KeycloakProfileIsolationTests` covers `keycloak`, `local,keycloak`, `rsa,keycloak`, and `local,rsa,keycloak`.
- `KeycloakOidcLoginTests` runs the browser login end to end. `TestJwksServer` also stands in for Keycloak's token and userinfo endpoints, and the ID tokens it returns carry real RS256 signatures. The tests cover the redirect into the login flow and the authorization request (code, PKCE S256, `state`, `nonce`). They also cover the code exchange (`client_secret_basic` and a verifier matching the challenge) and the `/profile` response, which exposes only identity claims. On the failure side, they check that wrong nonce, issuer, audience, subject, expiry, signature, or state fails the login, and that a session never authenticates `/api/**`. They check that `/profile` ignores Bearer tokens, that logout requires CSRF, and that logout redirects to the end-session endpoint. Further negative paths cover missing ID-token claims, `azp` and multiple-audience rules, unsigned (`alg: none`) and HS256 ID tokens, a token response without an ID token, a userinfo subject different from the ID token subject, token-endpoint and authorization-server errors, callback replay, and session-ID rotation on login; each failure asserts the specific OAuth2 error code. `TestJwksServer` serves each configured token response to exactly one exchange and binds userinfo to the access token it issued, and the test class resets that state before every test. A log-capture test verifies that login and logout write no token, code, verifier, or secret to the application output. `RsaProfileIsolationTests` and `AccountServiceApplicationTests` confirm that no OIDC client exists outside `keycloak`.

The realm import, PKCE login, and Docker networking were verified manually against a live Keycloak 26.8.2. The OIDC browser login was also verified live against 26.8.2, with Account Service both on the host and in Docker: the realm import substituted the client secret, and login, `/profile`, the API rejecting the session, and RP-initiated logout back to `/login` all worked.

See [README.md](../README.md) for IntelliJ profile setup, runnable HTTP Client requests, expected response codes, and Docker instructions.
