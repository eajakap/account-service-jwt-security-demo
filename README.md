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

Run `AccountServiceApplication`.

Health endpoint:
`http://localhost:8080/actuator/health`

## Docker
From the project root:

    docker compose up --build

Health check:

    curl http://localhost:8080/actuator/health

Stop:

    docker compose down

## Security note
The included HMAC JWT secret is ONLY for a local interview/demo environment. The account API is secured and requires a JWT with `scope: accounts.read`. A production/CIAM version should replace the local shared-secret decoder with trusted issuer/JWKS configuration and appropriate audience validation.
