# Account Service - CIAM/API Gateway Interview Demo

Java 17 + Maven + Spring Boot resource-service project designed for IntelliJ and Docker testing.

See [DESIGN.md](docs/DESIGN.md) for architecture, authentication flows, profile selection, JWT validation, and authorization decisions.

## AI-assisted development

See the [AI development workflow](docs/workflows/AI-DEVELOPMENT-WORKFLOW.md) for the
tool-neutral implementation, testing, AI/human review, and delivery process.
[Copilot workflow](docs/workflows/COPILOT-WORKFLOW.md) and
[Claude workflow](docs/workflows/CLAUDE-WORKFLOW.md).
Copilot configuration is stored inside `account-service/.github`. See the
Copilot workflow for discovery limitations in the parent Git repository.

## What it demonstrates
- JWT bearer-token authentication in the microservice
- `accounts.read` scope enforcement with Spring Security
- Object-level authorization: JWT `sub` must match the account's `customerId`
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

## APIs to test by profile

Set **Run > Edit Configurations > Active profiles** in IntelliJ and restart when switching modes.

| Active profiles | JWT mode | Token endpoint |
|---|---|---|
| `local` | HMAC / HS256 | `POST /api/auth/token` |
| `rsa` | RSA / RS256 | `POST /auth/login` |
| `local,rsa` | RSA takes precedence | `POST /auth/login` |

With both profiles active, `application-local.yml` still loads, but the HMAC security configuration and local token controller/service are disabled. The two authentication modes do not run together.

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

In both modes, send token/login bodies as `Content-Type: application/json`, then use the returned `accessToken` in the `Authorization` header with the `Bearer` scheme for protected requests. Missing, invalid, or expired tokens return **401** on account endpoints; a valid token without account scope returns **403**, as does a single-account request for an account the subject does not own. The account list never returns 403 for ownership: it contains only the subject's accounts, possibly none. Tokens from one mode cannot be used in the other, and restarting RSA mode invalidates previously issued RSA tokens.

## Docker
From the project root:

    docker compose -f docker\compose.yaml up --build

Docker Compose enables the `local` profile. Once started, use the same HTTP Client requests above.

Health check:

    curl http://localhost:8080/actuator/health

Stop:

    docker compose -f docker\compose.yaml down

Docker assets are in `docker`: `Dockerfile`, `compose.yaml`, and the Dockerfile-specific `Dockerfile.dockerignore`. The build context remains the project root so Maven can access `pom.xml` and `src`.

## Security note
The included HMAC JWT secret is ONLY for a local interview/demo environment. The token-issuing endpoint is available only with the `local` Spring profile and must not be enabled in production. The account API is secured and requires a JWT with `scope: accounts.read`. A production/CIAM version should replace the local shared-secret decoder with trusted issuer/JWKS configuration and appropriate audience validation.
