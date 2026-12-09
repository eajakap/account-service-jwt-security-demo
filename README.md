# Account Service - CIAM/API Gateway Interview Demo

Java 17 + Maven + Spring Boot resource-service project designed for IntelliJ and Docker testing.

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

The local profile loads `src\main\resources\application-local.yml`, which configures the token issuer and the 900-second (15-minute) lifetime. Signing and validation use the same `security.jwt.secret` from `application.yml`; `JWT_SECRET` can override it.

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

To test as `john`, change the POST body to `{"username":"john"}` and run it again. The saved token is replaced: account `20001` should now return **200**, while `10001` and `10002` should return **403**. Re-run token generation whenever the token expires.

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

## Docker
From the project root:

    docker compose up --build

Docker Compose enables the `local` profile. Once started, use the same HTTP Client requests above.

Health check:

    curl http://localhost:8080/actuator/health

Stop:

    docker compose down

## Security note
The included HMAC JWT secret is ONLY for a local interview/demo environment. The token-issuing endpoint is available only with the `local` Spring profile and must not be enabled in production. The account API is secured and requires a JWT with `scope: accounts.read`. A production/CIAM version should replace the local shared-secret decoder with trusted issuer/JWKS configuration and appropriate audience validation.
