# Account Service - CIAM/API Gateway Interview Demo

Java 17 + Maven + Spring Boot resource-service project designed for IntelliJ and Docker testing.

See [DESIGN.md](docs/DESIGN.md) for architecture, authentication flows, profile selection, JWT validation, and authorization decisions.

## AI-assisted development

See the [AI development workflow](docs/workflows/AI-DEVELOPMENT-WORKFLOW.md) for the
tool-neutral process: implementation, automated testing, code review, security
assessment, deployment readiness, documentation synchronization, and human
review and delivery.
[Copilot workflow](docs/workflows/COPILOT-WORKFLOW.md) and
[Claude workflow](docs/workflows/CLAUDE-WORKFLOW.md).
Copilot configuration is stored inside `account-service/.github`. See the
Copilot workflow for discovery limitations in the parent Git repository.

## What it demonstrates
- JWT bearer-token authentication in the microservice
- `accounts.read` scope enforcement with Spring Security
- Object-level authorization: the verified owner identity must match the account's `customerId`
  (JWT `sub` in the `local`/`rsa` profiles, the `customer_id` claim in the `keycloak` profile)
- OAuth2 resource server for access tokens issued by a local Keycloak realm (`keycloak` profile)
- OpenID Connect browser login (Authorization Code + PKCE, ID token, logout) through the same
  Keycloak realm, kept separate from the Bearer-token API (`keycloak` profile, `GET /profile`)
- Dockerized Spring Boot service

## Sample accounts
- 10001 -> ajay
- 10002 -> ajay
- 20001 -> john

## Run locally in IntelliJ

1. Open the `account-service` folder or its `pom.xml` in IntelliJ and import it as a Maven project. Set **Project SDK** and the Maven runner JRE to **JDK 17**, then reload the Maven project.
2. Open `AccountServiceApplication.java` and use the gutter Run action to create a run configuration. Under **Run > Edit Configurations**, select `AccountServiceApplication`.
3. Set **Active profiles** to `local` (use **Modify options** if the field is hidden). Alternatively, add the environment variable `SPRING_PROFILES_ACTIVE=local`. Creating `application-local.yml` alone does not activate the profile.
4. Apply the configuration and run the application. Confirm the console reports that the `local` profile is active and Tomcat has started on port `8080`. If the port is occupied, stop the other application before retrying.

The local profile loads `src/main/resources/application-local.yml`, which configures the token issuer and the 900-second (15-minute) lifetime. Signing and validation use the same `security.jwt.secret` from `application.yml`; `JWT_SECRET` can override it.

## Test with IntelliJ Endpoints and HTTP Client

Open **View > Tool Windows > Endpoints**, select this application's endpoint, and choose **Open in HTTP Client** (the action name can vary by IntelliJ version). You can also create an HTTP Request scratch file using **File > New > Scratch File > HTTP Request**, or create an `endpoints.http` file in the project.

Paste the following into the HTTP Client editor. Run each request separately using its gutter Run icon, in the order shown. Keep the blank line between headers and the JSON body.

```http
@baseUrl = http://localhost:8080

### 1. Check health (no authentication required)
GET {{baseUrl}}/actuator/health

### 2. Generate an ajay token (no Authorization header required)
POST {{baseUrl}}/api/auth/token
Content-Type: application/json

{
  "username": "ajay"
}

> {%
    client.test("Token issued", function () {
        client.assert(response.status === 200, "Expected HTTP 200");
        client.assert(!!response.body.accessToken, "Expected accessToken");
    });
    if (response.status === 200 && response.body.accessToken) {
        client.global.set("accessToken", response.body.accessToken);
    }
%}

### 3. Read ajay's checking account
GET {{baseUrl}}/api/accounts/10001
Authorization: Bearer {{accessToken}}

### 4. Read ajay's savings account
GET {{baseUrl}}/api/accounts/10002
Authorization: Bearer {{accessToken}}

### 5. Try john's account with ajay's token (expected 403)
GET {{baseUrl}}/api/accounts/20001
Authorization: Bearer {{accessToken}}

### 6. Try an account without a token (expected 401)
GET {{baseUrl}}/api/accounts/10001

### 7. List the token subject's accounts (ajay: 10001 and 10002)
GET {{baseUrl}}/api/accounts
Authorization: Bearer {{accessToken}}
```

The health request should return **200** with `"status": "UP"`. Token generation should return **200** with this response shape:

```json
{
  "accessToken": "<signed JWT>",
  "tokenType": "Bearer",
  "expiresIn": 900
}
```

The response handler saves the token as the HTTP Client global variable `accessToken`. Run the POST successfully before running the authenticated GET requests. Alternatively, copy the returned token manually and replace `{{accessToken}}` with it; do not include quotes or angle brackets.

Requests 3 and 4 should return **200** with the corresponding account JSON. GET requests do not need a body. The token grants `accounts.read`, and its `sub` must match the account's `customerId`.

Request 7 returns **200** with a JSON array of only the accounts whose `customerId` equals the token's `sub`, sorted by `accountId`. The owner comes from the verified token, not a request parameter. A subject that owns no accounts receives an empty array (`[]`).

To test as `john`, change the POST body to `{"username":"john"}` and run it again. The saved token is replaced: account `20001` should now return **200**, while `10001` and `10002` should return **403**, and the account list contains only `20001`. Re-run token generation whenever the token expires.

### Troubleshooting

| Symptom | What to check |
|---|---|
| Connection refused | Start the application and confirm port `8080` in the console. |
| Token POST returns 401 | Confirm the `local` profile is active, send `Content-Type: application/json` and the complete JSON body, and remove any stale `Authorization` header. A missing body can cause an error dispatch that is reported as 401 by the current security configuration. |
| Token POST rejects the username | Only `ajay` and `john` are supported; usernames are case-sensitive. An unknown username is rejected with 400 by the controller, though the secured error dispatch can mask that status as 401 over HTTP. |
| Account GET returns 401 | Send `Authorization: Bearer <accessToken>`. Generate a fresh token if it expired, or if you restarted with a different signing secret. |
| Account GET returns 403 | Confirm the token's user owns that account and the token has `accounts.read`. |
| HTTP Client cannot resolve `accessToken` | Run the token POST successfully, including its response handler, in the same HTTP Client environment. |
| Changes are not reflected | Rebuild and restart the application using the updated run configuration. |

Preserved `JSESSIONID` cookies do not replace the required bearer token. Do not commit generated tokens or HTTP Client response files.

If running on a newer JDK produces the Tomcat native-access warning, prefer the project's JDK 17. On JDKs that support it, `--enable-native-access=ALL-UNNAMED` can be added under the run configuration's **VM options**; it is unrelated to JWT authentication.

## RSA JWT demo (separate configuration)

To try username/password authentication instead of the local HMAC token endpoint, set IntelliJ's **Active profiles** to `rsa` (or `SPRING_PROFILES_ACTIVE=rsa`), then restart. `RsaSecurityConfig` replaces `SecurityConfig`; the existing `local` flow is unchanged when `rsa` is inactive. If both profiles are active, RSA takes precedence and `/api/auth/token` is disabled.

This demo uses BCrypt-backed in-memory users: `ajay` / `password123` with `USER` authority, and `admin` / `admin123` with `USER` and `ADMIN` authorities. These are demo credentials, not production accounts.

Paste these requests into IntelliJ's HTTP Client and run them individually in order:

```http
@baseUrl = http://localhost:8080

### Public endpoint: 200 without a token
GET {{baseUrl}}/api/public

### Login: 200 with a 15-minute RS256 token
POST {{baseUrl}}/auth/login
Content-Type: application/json

{
  "username": "ajay",
  "password": "password123"
}

> {%
    client.test("Login succeeded", function () {
        client.assert(response.status === 200, "Expected HTTP 200");
        client.assert(!!response.body.accessToken, "Expected accessToken");
    });
    if (response.status === 200 && response.body.accessToken) {
        client.global.set("rsaAccessToken", response.body.accessToken);
    }
%}

### Owned account: 200 after ajay login
GET {{baseUrl}}/api/accounts/10001
Authorization: Bearer {{rsaAccessToken}}

### Account list: ajay's accounts after ajay login, [] after admin login
GET {{baseUrl}}/api/accounts
Authorization: Bearer {{rsaAccessToken}}

### Admin endpoint: 403 for ajay, 200 after admin login
GET {{baseUrl}}/api/admin
Authorization: Bearer {{rsaAccessToken}}
```

Change the login body to `{"username":"admin","password":"admin123"}` and run it again to test the admin endpoint. Admin authority does not bypass account ownership: `admin` owns none of the sample accounts. Login returns `accessToken`, `tokenType`, and `expiresIn`, just like the HMAC demo. Invalid credentials return **401**; missing/blank fields or a missing JSON body return **400**.

RSA mode is stateless and uses a generated 2048-bit RSA key pair. Restarting generates new keys and invalidates previously issued RSA tokens; HMAC tokens cannot be used in RSA mode. Tokens contain `accounts.read` and the authenticated user's authorities; scope and ownership checks still apply to account requests.

This profile is for local demonstration only: its credentials are fixed and keys are ephemeral. Production requires secure user provisioning, managed/persistent signing keys and rotation, HTTPS, and appropriate issuer/audience validation. The default Docker Compose configuration still uses `local`, not `rsa`.

## Keycloak resource-server mode (separate configuration)

With the `keycloak` profile, Keycloak authenticates users and issues access tokens; Account Service only validates them. It registers no token endpoint, encoder, or user store. This is a local-development setup, not a production identity deployment.

### Start Keycloak

1. Copy `docker\keycloak.env.template` to `docker\.env` and replace the placeholders with local-only admin credentials and a long random `KEYCLOAK_WEB_CLIENT_SECRET` (the OIDC browser-login client secret; see [OIDC browser login](#oidc-browser-login-keycloak-profile)):

       Copy-Item docker\keycloak.env.template docker\.env

   - `docker\keycloak.env.template` is committed and contains placeholders only.
   - `docker\.env` holds your actual local Keycloak bootstrap values. Never commit it: it is excluded by `.gitignore` and from the Account Service Docker build context by `docker\Dockerfile.dockerignore`.
   - The template is not needed inside the Account Service build context either, so the same ignore file excludes it; it stays in the repository.
2. Start Keycloak 26.8.2 on host port 8180. It imports `docker\keycloak\account-demo-realm.json`:

       docker compose -f docker\compose.yaml -f docker\compose.keycloak.yaml up -d keycloak

3. Run Account Service on the host with **Active profiles** `keycloak` (or `mvn spring-boot:run "-Dspring-boot.run.profiles=keycloak"`). The `keycloak` profile requires the environment variable `KEYCLOAK_WEB_CLIENT_SECRET`, set to the same value as in `docker\.env`; without it, startup fails with `Could not resolve placeholder 'KEYCLOAK_WEB_CLIENT_SECRET'`.

To run both in Docker instead, use `docker compose -f docker\compose.yaml -f docker\compose.keycloak.yaml up --build`. Account Service then fetches signing keys from `http://keycloak:8080` while still expecting the same issuer. Stop with `docker compose -f docker\compose.yaml -f docker\compose.keycloak.yaml down`. The plain `docker\compose.yaml` workflow is unchanged and still uses `local`.

| Purpose | URL |
|---|---|
| Admin Console (bootstrap admin from `docker\.env`) | `http://localhost:8180/admin/` |
| Authorization endpoint | `http://localhost:8180/realms/account-demo/protocol/openid-connect/auth` |
| Token endpoint | `http://localhost:8180/realms/account-demo/protocol/openid-connect/token` |
| Required token issuer (`iss`) | `http://localhost:8180/realms/account-demo` |
| JWKS for Account Service on the host | `http://localhost:8180/realms/account-demo/protocol/openid-connect/certs` |
| JWKS for Account Service in Docker | `http://keycloak:8080/realms/account-demo/protocol/openid-connect/certs` |

### Realm contents

| Item | Value |
|---|---|
| Realm | `account-demo` (access tokens live 300 seconds) |
| Client | `account-service-cli`: public, Authorization Code + PKCE (S256) only; password, implicit, client-credentials, and device grants are disabled |
| Client | `account-service-web`: confidential OIDC browser-login client for Account Service itself; see [OIDC browser login](#oidc-browser-login-keycloak-profile) |
| Redirect URI | exactly `http://127.0.0.1:8765/callback` (no wildcards) |
| Optional scope | `accounts.read`: request it to receive `SCOPE_accounts.read` |
| Default scope `account-service` | adds `aud: account-service` and the `customer_id` claim, independent of `accounts.read` |
| Realm roles | `USER`, `ADMIN`; the client has `fullScopeAllowed=false`, so only these roles appear in `realm_access.roles` |
| Users | `ajay` (USER, `customer_id=ajay`), `john` (USER, `customer_id=john`), `admin` (USER and ADMIN, `customer_id=admin`, owns no accounts) |
| Passwords | synthetic, local-demo-only values `<username>-local-demo-only` (for example `ajay-local-demo-only`) |

`customer_id` is a managed user-profile attribute. Users can view it but only administrators can edit it, and it is not shown at registration (registration is disabled). Keycloak generates user IDs, so `sub` is a UUID and is not used for ownership.

The realm file includes Keycloak's built-in client scopes (`basic`, `roles`, `profile`, `email`, `web-origins`, `acr`). During live verification, an import that listed only the custom scopes produced tokens without `sub`, `preferred_username`, and `realm_access`; keep the built-in scopes when editing the file. If you change the realm and export it again, stop Keycloak first (the dev-file database is locked while running). Remove generated IDs, keys, client secrets, and password hashes before committing.

### Get a token with PKCE (IntelliJ HTTP Client)

The IntelliJ HTTP Client supports OAuth 2.0 Authorization Code with PKCE through an environment file. Exact option names depend on your IntelliJ version. Create `http-client.env.json` next to your `.http` file; it contains no secret because the client is public:

```json
{
  "keycloak": {
    "Security": {
      "Auth": {
        "account-demo": {
          "Type": "OAuth2",
          "Grant Type": "Authorization Code",
          "Auth URL": "http://localhost:8180/realms/account-demo/protocol/openid-connect/auth",
          "Token URL": "http://localhost:8180/realms/account-demo/protocol/openid-connect/token",
          "Client ID": "account-service-cli",
          "Redirect URL": "http://127.0.0.1:8765/callback",
          "Scope": "openid accounts.read",
          "PKCE": true
        }
      }
    }
  }
}
```

Select the `keycloak` environment and send requests such as:

```http
### Keycloak: list the signed-in user's accounts
GET http://localhost:8080/api/accounts
Authorization: Bearer {{$auth.token("account-demo")}}
```

IntelliJ opens a browser window to sign in. Use `Scope: openid` (without `accounts.read`) to see the 403 path. Do not save or commit access tokens, and clear HTTP Client response history after testing.

### Token claims and authorization

A verified access token for `ajay` looks like this (values abbreviated):

```json
{
  "iss": "http://localhost:8180/realms/account-demo",
  "sub": "<keycloak-user-uuid>",
  "preferred_username": "ajay",
  "customer_id": "ajay",
  "aud": "account-service",
  "azp": "account-service-cli",
  "scope": "openid accounts.read profile email",
  "realm_access": { "roles": ["USER"] }
}
```

`aud` may be a string or an array; it must contain `account-service`. Account Service:

- Verifies the RS256 signature using Keycloak's JWKS, the exact issuer, and the audience, and requires an `exp` claim. `exp` and an optional `nbf` are checked with 60 seconds of clock skew; a token without `exp` is rejected with **401**. Audience and issuer are fixed in `application-keycloak.yml`; only the JWKS location is environment-specific.
- Requires `customer_id` to be a single string matching `[A-Za-z0-9_-]{1,64}`. A missing, blank, non-string, or malformed `customer_id` makes the token invalid: **401** with `WWW-Authenticate: Bearer error="invalid_token"`. There is no fallback to `sub`, `preferred_username`, a request parameter, or a header.
- Maps `scope` to `SCOPE_*` authorities and only the realm roles `USER` and `ADMIN` (from `realm_access.roles`) to unprefixed authorities. Other realm roles, client roles under `resource_access`, and an RSA-style `authorities` claim are ignored.
- Uses `customer_id` as the account owner. `ADMIN` bypasses neither `SCOPE_accounts.read` nor ownership.

If Keycloak's JWKS endpoint cannot be reached, tokens cannot be verified and there is no fallback to HMAC or RSA validation. In live testing, a request with a fresh Account Service (no cached keys) returned **500**. An already running instance continued to accept unexpired tokens signed with keys it had already cached.

## OIDC browser login (keycloak profile)

The `keycloak` profile also makes Account Service an **OpenID Connect client**, with Spring Security `oauth2Login`, so a person can sign in with a browser. This is separate from the resource-server role:

| | OAuth2 resource server | OIDC client (browser login) |
|---|---|---|
| Paths | `/api/**` and everything not listed on the right | `/oauth2/**`, `/login/**`, `/profile`, `/logout` |
| Credential | `Authorization: Bearer <access token>` on every request | HTTP session cookie, created after the login flow |
| Keycloak client | `account-service-cli` (public, PKCE), used by HTTP Client | `account-service-web` (confidential + PKCE), used by Account Service |
| Token used | Access token (`aud=account-service`, `customer_id`) | ID token (identity) |
| Session / CSRF | Stateless; CSRF disabled | Session; CSRF enabled (logout is a POST) |

A browser session never authenticates `/api/**` (still **401** without a Bearer token), and a Bearer token never authenticates `/profile`.

| Endpoint | Purpose |
|---|---|
| `GET /profile` | Signed-in user's `subject`, `preferredUsername`, `email`, `givenName`, `familyName`. Unauthenticated → **302** into the login flow. Never returns tokens |
| `GET /oauth2/authorization/keycloak` | Starts Authorization Code + PKCE (S256) with `state` and `nonce` (Spring Security) |
| `GET /login/oauth2/code/keycloak` | Redirect URI: Keycloak returns the code; Spring exchanges it and validates the ID token |
| `GET /login` | Spring's default login page (link to Keycloak); also the post-logout landing page |
| `GET /logout` → `POST /logout` | Confirmation page with CSRF token; the POST ends the local session and redirects to Keycloak's end-session endpoint with `id_token_hint`, which returns to `/login` |

Environment variables (keycloak profile):

| Variable | Required | Host default | Docker value (`compose.keycloak.yaml`) |
|---|---|---|---|
| `KEYCLOAK_WEB_CLIENT_SECRET` | **Yes**, in `docker\.env` and in the host run configuration | none | from `docker\.env` (Keycloak imports the same value into the realm) |
| `KEYCLOAK_JWK_SET_URI` | No | `http://localhost:8180/.../certs` | `http://keycloak:8080/.../certs` |
| `KEYCLOAK_TOKEN_URI` | No | `http://localhost:8180/.../token` | `http://keycloak:8080/.../token` |
| `KEYCLOAK_USER_INFO_URI` | No | `http://localhost:8180/.../userinfo` | `http://keycloak:8080/.../userinfo` |

Try it: start the Keycloak environment as above, open `http://localhost:8080/profile` in a browser, and sign in as `ajay` / `ajay-local-demo-only`. Use `http://localhost:8080`, not `127.0.0.1`: the registered redirect URI is exact. Then open `http://localhost:8080/logout` and confirm. Step-by-step checks, the Keycloak client settings, and troubleshooting are in the [Keycloak User Guide](docs/Keycloak-User-Guide.md#10-test-oidc-browser-login); the design is in [DESIGN.md](docs/DESIGN.md#oidc-browser-login-oauth2-client).

## APIs to test by profile

Set **Run > Edit Configurations > Active profiles** in IntelliJ and restart when switching modes.

| Active profiles | JWT mode | Token endpoint |
|---|---|---|
| `local` | HMAC / HS256 | `POST /api/auth/token` |
| `rsa` | RSA / RS256 | `POST /auth/login` |
| `local,rsa` | RSA takes precedence | `POST /auth/login` |
| `keycloak` (alone or with `local` and/or `rsa`) | Keycloak RS256 via JWKS | None in Account Service; Keycloak issues tokens (PKCE) |

With both `local` and `rsa` active, `application-local.yml` still loads, but the HMAC security configuration and local token controller/service are disabled. The two authentication modes do not run together. Precedence is `keycloak` > `rsa` > `local`: any combination that includes `keycloak` activates only Keycloak security (the resource-server chain for the API plus the OIDC browser-login chain) and disables HMAC validation, the RSA login, and the local token endpoint.

### Local profile: HMAC JWT

| API | Request/authentication | Expected result |
|---|---|---|
| `GET /actuator/health` | No token | 200 |
| `POST /api/auth/token` | JSON: `{"username":"ajay"}`; no token | 200 + token |
| `GET /api/accounts/10001` | Bearer token for `ajay` | 200 |
| `GET /api/accounts/10002` | Bearer token for `ajay` | 200 |
| `GET /api/accounts/20001` | Bearer token for `ajay` | 403 |
| `GET /api/accounts` | Bearer token for `ajay` | 200 + `10001`, `10002` |
| `GET /api/accounts` | Bearer token for `john` | 200 + `20001` |

Generate a token with `{"username":"john"}` to access account `20001`; that token cannot access `10001` or `10002`. The RSA login, public, and admin endpoints are not enabled in this mode.

### RSA or local,rsa profiles: RSA JWT

| API | Request/authentication | Expected result |
|---|---|---|
| `GET /actuator/health` | No token | 200 |
| `GET /api/public` | No token | 200 |
| `POST /auth/login` | JSON: `{"username":"ajay","password":"password123"}`; no token | 200 + token |
| `GET /api/accounts/10001` | Bearer token for `ajay` | 200 |
| `GET /api/accounts/10002` | Bearer token for `ajay` | 200 |
| `GET /api/accounts/20001` | Bearer token for `ajay` | 403 |
| `GET /api/accounts` | Bearer token for `ajay` | 200 + `10001`, `10002` |
| `GET /api/accounts` | Bearer token for `admin` | 200 + `[]` |
| `GET /api/admin` | Bearer token for `ajay` | 403 |
| `GET /api/admin` | Login with `{"username":"admin","password":"admin123"}`, then use its bearer token | 200 |

The RSA demo does not provision `john`. The `admin` user can access `/api/admin` but owns none of the sample accounts. The HMAC token endpoint is disabled in this mode.

### Keycloak profile (alone or combined with local/rsa)

| API | Request/authentication | Expected result |
|---|---|---|
| `GET /actuator/health`, `GET /api/public` | No token | 200 |
| `GET /api/accounts` | Keycloak token for `ajay` with `accounts.read` | 200 + `10001`, `10002` |
| `GET /api/accounts` | Keycloak token for `john` with `accounts.read` | 200 + `20001` |
| `GET /api/accounts` | Keycloak token for `admin` with `accounts.read` | 200 + `[]` |
| `GET /api/accounts/20001` | Keycloak token for `ajay` | 403 |
| `GET /api/accounts` | Keycloak token for `ajay` without `accounts.read` | 403 |
| `GET /api/admin` | Keycloak token for `ajay` / `admin` | 403 / 200 |
| Any account endpoint | Token without a valid `customer_id`, wrong issuer/audience, bad signature, or expired | 401 |
| `POST /api/auth/token`, `POST /auth/login` | Any | Denied (401 without a token, 403 with one) |
| `GET /profile` | Browser without a session / with a Bearer token only | 302 to the OIDC login flow |
| `GET /profile` | Browser after Keycloak login | 200 + identity claims (no tokens) |
| `GET /api/accounts` | Browser session cookie only (no Bearer token) | 401 |
| `GET /logout` | Browser session | 200 + logout confirmation form (session kept) |
| `POST /logout` | Browser session without / with the form's CSRF token | 403 / 302 to Keycloak end-session, then back to `/login` |

In the local and RSA modes, send token/login bodies as `Content-Type: application/json`, then use the returned `accessToken` in the `Authorization` header with the `Bearer` scheme for protected requests. Missing, invalid, or expired tokens return **401** on account endpoints; a valid token without account scope returns **403**, as does a single-account request for an account the subject does not own. The account list never returns 403 for ownership: it contains only the subject's accounts, possibly none. Tokens from one mode cannot be used in the other, and restarting RSA mode invalidates previously issued RSA tokens.

## Docker
From the project root:

    docker compose -f docker\compose.yaml up --build

Docker Compose enables the `local` profile. Once started, use the same HTTP Client requests above. For Keycloak mode, add the `docker\compose.keycloak.yaml` override described in [Keycloak resource-server mode](#keycloak-resource-server-mode-separate-configuration).

Health check:

    curl http://localhost:8080/actuator/health

Compose publishes host ports on the loopback interface only: Account Service at `127.0.0.1:8080` and, with the Keycloak override, Keycloak at `127.0.0.1:8180`. Both are reachable from this machine as `http://localhost:8080` and `http://localhost:8180`, but not from other machines. Inside the Compose network, Account Service reaches Keycloak at `http://keycloak:8080`; browsers always use the `localhost` URLs. Running containers keep their port bindings until they are recreated with `down` and `up`.

Stop:

    docker compose -f docker\compose.yaml down

Docker assets are in `docker`: `Dockerfile`, `compose.yaml`, the Keycloak override `compose.keycloak.yaml`, the realm import `keycloak\account-demo-realm.json`, the committed placeholder template `keycloak.env.template` (copy it to the gitignored `.env`), and the Dockerfile-specific `Dockerfile.dockerignore`. The build context remains the project root so Maven can access `pom.xml` and `src`.

## Security note
The included HMAC JWT secret is ONLY for a local interview/demo environment. The token-issuing endpoint is available only with the `local` Spring profile and must not be enabled in production. The account API is secured and requires a JWT with `scope: accounts.read`. A production/CIAM version should replace the local shared-secret decoder with trusted issuer/JWKS configuration and appropriate audience validation.

The `keycloak` profile shows that direction, but its setup is for local development only:
- Keycloak runs in `start-dev` mode over plain HTTP, with a disposable dev-file database. Realm changes are lost on `down`, and the realm is re-imported on the next start.
- The realm file contains synthetic, local-demo-only user passwords. Admin credentials come from the gitignored `docker\.env`.
- OIDC browser logout ends the Account Service session and the Keycloak SSO session. There is no back-channel logout: signing out elsewhere in Keycloak does not end an existing Account Service session until it expires.
- Access tokens are self-contained JWTs. Logging out does not revoke an issued access token; it remains valid until it expires (300 seconds). Refresh tokens are handled only by the client, and Account Service does no token introspection.
- Keycloak rotates and publishes keys through JWKS. Account Service caches keys and refetches when it sees an unknown key ID.
- Compose binds the Account Service and Keycloak host ports to `127.0.0.1`, so the Keycloak admin console and the API are not reachable from other machines.
- Spring Security logs at DEBUG for local diagnostics. Its redirect logger (`DefaultRedirectStrategy`) is held at INFO because the OIDC logout redirect carries the ID token, so no token is written to the log. DEBUG output still includes signed-in users' identity claims, such as email; use INFO or above outside a local demo.
- Production would need TLS, a production database, `start` instead of `start-dev`, a proper hostname and reverse-proxy configuration, managed admin credentials, and reviewed client and redirect settings.
