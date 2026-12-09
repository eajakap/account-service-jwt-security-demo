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

## IntelliJ
Open the extracted `account-service` folder or its `pom.xml` in IntelliJ and import as a Maven project. Use JDK 17.

Run `AccountServiceApplication` with the `local` Spring profile to enable the demo token endpoint (for example, set `SPRING_PROFILES_ACTIVE=local` in the run configuration).

Health endpoint:
`http://localhost:8080/actuator/health`

Create a short-lived JWT for a sample user:

    curl -X POST http://localhost:8080/api/auth/token \
      -H "Content-Type: application/json" \
      -d "{\"username\":\"ajay\"}"

Use the returned `accessToken` as a bearer token when calling `/api/accounts/{accountId}`. The local endpoint only issues tokens for `ajay` and `john`, grants `accounts.read`, and expires tokens after 15 minutes.

## Docker
From the project root:

    docker compose up --build

Health check:

    curl http://localhost:8080/actuator/health

Stop:

    docker compose down

## Security note
The included HMAC JWT secret is ONLY for a local interview/demo environment. The token-issuing endpoint is available only with the `local` Spring profile and must not be enabled in production. The account API is secured and requires a JWT with `scope: accounts.read`. A production/CIAM version should replace the local shared-secret decoder with trusted issuer/JWKS configuration and appropriate audience validation.
