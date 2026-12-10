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

### Startup and profile selection

```mermaid
sequenceDiagram
    participant IDE as IntelliJ / Docker
    participant Boot as Spring Boot
    participant Config as Security configuration
    participant Keys as Signing / verification keys

    IDE->>Boot: Start with active profiles
    Boot->>Boot: Load application.yml and active profile YAML
    alt rsa is active (including local,rsa)
        Boot->>Config: Activate RsaSecurityConfig and RSA controllers/services
        Note over Boot,Config: HMAC configuration and local token issuance disabled
        Config->>Keys: Generate 2048-bit RSA key pair
        Keys-->>Config: Private key for signing, public key for verification
        Config->>Config: Register BCrypt users and AuthenticationManager
        Config->>Config: Configure stateless JWT filter chain and authority converter
    else local is active without rsa
        Boot->>Config: Activate SecurityConfig and local token controller/service
        Config->>Keys: Read shared secret (JWT_SECRET override supported)
        Keys-->>Config: Same HMAC key for signing and verification
        Config->>Config: Configure JWT filter chain and default scope converter
    else Neither local nor rsa is active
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
| `GET /api/accounts` | Requires `SCOPE_accounts.read`; returns only the subject's accounts | Same |
| `GET /api/accounts/{accountId}` | Requires `SCOPE_accounts.read` and ownership | Same |
| Other requests | Authentication required | Authentication required |

Account authorization has two layers: the filter chain requires `SCOPE_accounts.read`, then ownership is enforced against the verified JWT `sub`. For a single account, `AccountController` requires `sub` to equal the account's `customerId`. Both an unknown account ID and an account owned by another user produce **403**. For the account list, `AccountService.getAccountsForCustomer` returns only accounts whose `customerId` equals `sub`, sorted by `accountId`. The owner is never taken from a request parameter, and a subject with no accounts (or a token without `sub`) receives **200** with `[]`. `ADMIN` does not bypass ownership in either case.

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

RSA mode permits `DispatcherType.ERROR` so error dispatches can render their original status without a second authentication failure. HMAC mode does not have that exemption: validation or request-body errors dispatched to `/error` can appear as **401** rather than the controller's original error status.

## Demo limitations and production direction

Neither custom token endpoint implements a standard OAuth2 grant or OIDC flow. There are no refresh tokens, logout/revocation mechanism, registration, MFA, or persistent users. With no revocation mechanism, issued tokens normally remain usable until expiry unless the relevant signing key changes.

A production design should delegate authentication and token issuance to a trusted OAuth2/OIDC provider, such as Keycloak, Okta, or Microsoft Entra ID, or use a separately designed Spring Authorization Server deployment. Account Service would retain its resource-server and ownership checks, validate the trusted issuer and audience, and obtain verification keys through managed configuration/JWKS.

Other necessary production changes include HTTPS, managed signing secrets/keys and rotation, persistent user/account storage, secure credential provisioning, login abuse controls, and an explicit token lifecycle policy. Current Spring Security DEBUG logging is for local diagnostics and should be reviewed before deployment.

## Verification and local usage

JUnit 5 unit tests under the `controller` and `service` test packages exercise account lookup, ownership decisions, token claim construction, authentication failures, and response mapping without starting Spring. Mockito isolates collaborators; signed-token integration tests separately verify the security filter chain and cryptographic behavior.

`TokenControllerTest` and `TokenControllerMvcTests` cover local token issuance and account access. `RsaAuthenticationTests` covers RSA login, claims, account/admin authorization, malformed login requests, and missing/invalid/expired tokens. `RsaProfileIsolationTests` checks RSA bean isolation when both profiles are active.

See [README.md](../README.md) for IntelliJ profile setup, runnable HTTP Client requests, expected response codes, and Docker instructions.
