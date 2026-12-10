# Keycloak User Guide

## Purpose

This guide explains how to run and test the Account Service `keycloak` profile with Keycloak 26.8.2 in Docker. It covers setup, Docker startup, the imported realm, IntelliJ HTTP Client OAuth 2.0 + PKCE testing, expected authorization behavior, shutdown, and troubleshooting.

> **Development only:** this setup uses Keycloak `start-dev`, HTTP, synthetic demo accounts, and local Docker configuration. It is not a production deployment model.

## Quick Start

Use this section when the Keycloak integration is already configured and you just want to start the environment and test it. Run all commands from the Account Service project root.

### 1. Create the local environment file once

If `docker/.env` does not already exist:

```powershell
Copy-Item docker\keycloak.env.template docker\.env
```

Edit `docker/.env` and replace the placeholders with synthetic local-only Keycloak bootstrap values. Never commit this file.

Verify that Git ignores it:

```powershell
git check-ignore -v docker/.env
```

### 2. Start Keycloak and Account Service

```powershell
docker compose `
  --env-file docker/.env `
  -f docker/compose.yaml `
  -f docker/compose.keycloak.yaml `
  up -d --build
```

Check status:

```powershell
docker compose `
  --env-file docker/.env `
  -f docker/compose.yaml `
  -f docker/compose.keycloak.yaml `
  ps
```

Expected:

- Keycloak is running and healthy on `http://localhost:8180`.
- Account Service is running on `http://localhost:8080`.

### 3. Run basic checks

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
Invoke-RestMethod http://localhost:8080/api/public
```

Expected: both requests succeed.

Verify the protected API rejects a request without a token:

```powershell
try {
    Invoke-WebRequest http://localhost:8080/api/accounts
} catch {
    $_.Exception.Response.StatusCode
}
```

Expected: `Unauthorized` / HTTP `401`.

### 4. Test Ajay through IntelliJ HTTP Client

Configure the `keycloak-ajay` OAuth entry described later in this guide, then run:

```text
GET http://localhost:8080/api/accounts/10001
Authorization: Bearer {{$auth.token("keycloak-ajay")}}
```

Sign in to Keycloak as the synthetic `ajay` user when prompted. Expected: HTTP `200`.

Ownership check:

```text
GET http://localhost:8080/api/accounts/20001
Authorization: Bearer {{$auth.token("keycloak-ajay")}}
```

Expected: HTTP `403` because account `20001` belongs to `john`.

Admin-boundary check:

```text
GET http://localhost:8080/api/admin
Authorization: Bearer {{$auth.token("keycloak-ajay")}}
```

Expected: HTTP `403`.

### 5. Test the demo admin user

Use a separate `keycloak-admin` OAuth configuration so IntelliJ does not reuse Ajay's token. Sign in as the synthetic realm user `admin`, not the Keycloak bootstrap administrator.

```text
GET http://localhost:8080/api/admin
Authorization: Bearer {{$auth.token("keycloak-admin")}}
```

Expected: HTTP `200`.

Then verify that ADMIN does not bypass account ownership:

```text
GET http://localhost:8080/api/accounts/10001
Authorization: Bearer {{$auth.token("keycloak-admin")}}
```

Expected: HTTP `403`.

### 6. Stop the environment

```powershell
docker compose `
  --env-file docker/.env `
  -f docker/compose.yaml `
  -f docker/compose.keycloak.yaml `
  down
```

For first-time setup details, realm verification, IntelliJ OAuth configuration, and common errors, continue with the full guide below.

## Command Reference

Run these commands from the Account Service project root unless noted otherwise.

| Task | Command | Expected result / purpose |
|---|---|---|
| Check Docker | `docker version` | Shows Docker client and server information. |
| Check Compose | `docker compose version` | Shows the installed Docker Compose version. |
| Create local Keycloak env file | `Copy-Item docker\keycloak.env.template docker\.env` | Creates the local, Git-ignored environment file from the committed template. |
| Verify `.env` is ignored | `git check-ignore -v docker/.env` | Shows the `.gitignore` rule protecting `docker/.env`. |
| Validate Keycloak Compose configuration | `docker compose --env-file docker/.env -f docker/compose.yaml -f docker/compose.keycloak.yaml config --quiet` | Exits successfully when the merged Compose configuration is valid. |
| Start Keycloak only | `docker compose --env-file docker/.env -f docker/compose.yaml -f docker/compose.keycloak.yaml up -d keycloak` | Starts Keycloak in the background. |
| Start full Keycloak stack | `docker compose --env-file docker/.env -f docker/compose.yaml -f docker/compose.keycloak.yaml up -d --build` | Builds/starts Account Service and starts Keycloak. |
| Start/rebuild Account Service only | `docker compose --env-file docker/.env -f docker/compose.yaml -f docker/compose.keycloak.yaml up -d --build account-service` | Builds and starts Account Service; Keycloak dependency must be healthy. |
| Show stack status | `docker compose --env-file docker/.env -f docker/compose.yaml -f docker/compose.keycloak.yaml ps` | Shows Account Service and Keycloak status; Keycloak should become healthy. |
| Show Keycloak logs | `docker compose --env-file docker/.env -f docker/compose.yaml -f docker/compose.keycloak.yaml logs keycloak` | Displays Keycloak startup/import/health-related logs. |
| Follow Keycloak logs | `docker compose --env-file docker/.env -f docker/compose.yaml -f docker/compose.keycloak.yaml logs -f keycloak` | Streams Keycloak logs until stopped with `Ctrl+C`. |
| Show Account Service logs | `docker compose --env-file docker/.env -f docker/compose.yaml -f docker/compose.keycloak.yaml logs account-service` | Displays Account Service logs. |
| List all running containers | `docker ps` | Shows all running Docker containers, including unrelated projects. |
| Compact running-container view | `docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Image}}"` | Shows container names, status, and images. |
| Test Account Service health | `Invoke-RestMethod http://localhost:8080/actuator/health` | Expected `UP`. |
| Test public endpoint | `Invoke-RestMethod http://localhost:8080/api/public` | Expected HTTP `200` without authentication. |
| Test protected endpoint without token | `try { Invoke-WebRequest http://localhost:8080/api/accounts } catch { $_.Exception.Response.StatusCode }` | Expected `Unauthorized` / HTTP `401`. |
| Open Keycloak Admin Console | `http://localhost:8180` | Browser URL for the local Keycloak Admin Console. |
| Stop full stack | `docker compose --env-file docker/.env -f docker/compose.yaml -f docker/compose.keycloak.yaml down` | Stops/removes this Compose project's containers and network. |
| Check Git status | `git status --short` | Confirms local secret files such as `docker/.env` are not tracked/staged. |
| Run full automated verification | `mvn clean verify` | Runs the project's Maven verification and regenerates the JaCoCo report. |

### IntelliJ HTTP Client request references

| Test | Request | Expected |
|---|---|---|
| Ajay owns account `10001` | `GET /api/accounts/10001` using `{{$auth.token("keycloak-ajay")}}` | `200` |
| Ajay tries John's `20001` | `GET /api/accounts/20001` using `{{$auth.token("keycloak-ajay")}}` | `403` |
| Ajay lists accounts | `GET /api/accounts` using `{{$auth.token("keycloak-ajay")}}` | `200`; Ajay's accounts only |
| Ajay tries admin endpoint | `GET /api/admin` using `{{$auth.token("keycloak-ajay")}}` | `403` |
| Admin uses admin endpoint | `GET /api/admin` using `{{$auth.token("keycloak-admin")}}` | `200` |
| Admin lists owned accounts | `GET /api/accounts` using `{{$auth.token("keycloak-admin")}}` | `200` with `[]` |
| Admin tries Ajay's account | `GET /api/accounts/10001` using `{{$auth.token("keycloak-admin")}}` | `403` |

## Architecture

In `keycloak` mode, Keycloak is the external OAuth2/OpenID Connect authorization server and Account Service is the resource server.

1. A user authenticates with Keycloak.
2. Keycloak issues an RS256 access token.
3. The client sends the token to Account Service as a Bearer token.
4. Account Service validates the signature, required expiration, issuer, audience, and `customer_id`.
5. OAuth scopes and selected Keycloak realm roles become Spring Security authorities.
6. Account ownership is based on the verified `customer_id` principal.

The Keycloak profile takes precedence over the existing RSA and local demo profiles.

## Project files

Key files used by this setup:

- `docker/compose.yaml` - existing Account Service Docker configuration.
- `docker/compose.keycloak.yaml` - Keycloak override and Keycloak-mode Account Service settings.
- `docker/keycloak.env.template` - committed placeholder template for local bootstrap values.
- `docker/.env` - local values; ignored by Git and excluded from the Docker build context.
- `docker/keycloak/account-demo-realm.json` - sanitized, reproducible realm import.
- `src/main/resources/application-keycloak.yml` - Keycloak resource-server settings.

## Prerequisites

Before starting:

- Docker Desktop must be running.
- Docker Compose must be available.
- Ports `8080` and `8180` must be free.
- Run commands from the Account Service project root.

Verify Docker:

```powershell
docker version
docker compose version
```

## 1. Create the local Docker environment file

The repository contains a placeholder-only template:

```text
docker/keycloak.env.template
```

Copy it to the local environment file:

```powershell
Copy-Item docker\keycloak.env.template docker\.env
```

Edit `docker/.env` and replace the placeholders with synthetic local-only Keycloak bootstrap values.

Do not commit `docker/.env`.

Verify Git ignores it:

```powershell
git check-ignore -v docker/.env
git status --short -- docker/.env
```

The second command should produce no output.

## 2. Validate the combined Compose configuration

```powershell
docker compose `
  --env-file docker/.env `
  -f docker/compose.yaml `
  -f docker/compose.keycloak.yaml `
  config --quiet
```

Check the exit code if needed:

```powershell
$LASTEXITCODE
```

Expected: `0`.

## 3. Start Keycloak only

Starting Keycloak separately makes it easier to verify the realm before starting Account Service.

```powershell
docker compose `
  --env-file docker/.env `
  -f docker/compose.yaml `
  -f docker/compose.keycloak.yaml `
  up -d keycloak
```

Check status:

```powershell
docker compose `
  --env-file docker/.env `
  -f docker/compose.yaml `
  -f docker/compose.keycloak.yaml `
  ps
```

Wait until Keycloak reports `healthy`.

If it does not become healthy, inspect its logs:

```powershell
docker compose `
  --env-file docker/.env `
  -f docker/compose.yaml `
  -f docker/compose.keycloak.yaml `
  logs keycloak
```

The Compose health check uses Keycloak's readiness endpoint on management port `9000`.

## 4. Verify the imported realm

Open the Keycloak Admin Console:

```text
http://localhost:8180
```

Sign in with the bootstrap administrator values from your local `docker/.env`.

Do not confuse the bootstrap administrator with the demo `admin` user inside the `account-demo` realm. They serve different purposes.

### Realm

Verify the realm selector contains:

```text
account-demo
```

Select it.

### Users

Under **Users**, verify these synthetic demo users exist:

- `ajay`
- `john`
- `admin`

For each user, verify the managed `customer_id` value matches the application customer identity:

- `ajay` -> `customer_id=ajay`
- `john` -> `customer_id=john`
- `admin` -> `customer_id=admin`

The Keycloak internal user ID is not used as the Account Service customer ID.

### Roles

Verify:

- `ajay` has `USER`.
- `john` has `USER`.
- `admin` has `ADMIN` and the expected demo user role configuration.

Account Service maps only the intended `USER` and `ADMIN` realm roles. Keycloak built-in roles are ignored by the application.

### Client

Under **Clients**, open:

```text
account-service-cli
```

Verify the imported client configuration:

- client is public (`Client authentication` off)
- standard flow on
- direct-access/password grant off
- implicit flow off
- service accounts off
- PKCE required
- PKCE method `S256`
- exact redirect URI `http://127.0.0.1:8765/callback`

### Client scopes

Verify:

- `account-service` is a default scope
- `accounts.read` is optional
- required built-in scopes used by the realm are present

Keeping `accounts.read` optional allows a valid token without that scope to reach Account Service and receive `403` for insufficient authorization while retaining the API audience.

## 5. Start Account Service in Docker

With Keycloak healthy:

```powershell
docker compose `
  --env-file docker/.env `
  -f docker/compose.yaml `
  -f docker/compose.keycloak.yaml `
  up -d --build account-service
```

Check both services:

```powershell
docker compose `
  --env-file docker/.env `
  -f docker/compose.yaml `
  -f docker/compose.keycloak.yaml `
  ps
```

Expected:

- Keycloak running and healthy on host port `8180`.
- Account Service running on host port `8080`.

## 6. Basic unauthenticated checks

### Health

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
```

Expected: `UP`.

### Public endpoint

```powershell
Invoke-RestMethod http://localhost:8080/api/public
```

Expected: HTTP `200`.

### Protected endpoint without a token

```powershell
try {
    Invoke-WebRequest http://localhost:8080/api/accounts
} catch {
    $_.Exception.Response.StatusCode
}
```

Expected: `Unauthorized` / HTTP `401`.

## 7. Configure IntelliJ HTTP Client OAuth + PKCE

IntelliJ HTTP Client can acquire OAuth2 access tokens and reference named authentication configurations with `$auth.token(...)`.

A development environment configuration can contain separate named entries for Ajay and admin. Do not place user passwords or literal access tokens in the file.

Example `http-client.env.json`:

```json
{
  "dev": {
    "name": "localhost",
    "Security": {
      "Auth": {
        "keycloak-ajay": {
          "Type": "OAuth2",
          "Grant Type": "Authorization Code",
          "Auth URL": "http://localhost:8180/realms/account-demo/protocol/openid-connect/auth",
          "Token URL": "http://localhost:8180/realms/account-demo/protocol/openid-connect/token",
          "Redirect URL": "http://127.0.0.1:8765/callback",
          "Client ID": "account-service-cli",
          "Client Credentials": "none",
          "PKCE": true,
          "Scope": "openid profile email accounts.read"
        },
        "keycloak-admin": {
          "Type": "OAuth2",
          "Grant Type": "Authorization Code",
          "Auth URL": "http://localhost:8180/realms/account-demo/protocol/openid-connect/auth",
          "Token URL": "http://localhost:8180/realms/account-demo/protocol/openid-connect/token",
          "Redirect URL": "http://127.0.0.1:8765/callback",
          "Client ID": "account-service-cli",
          "Client Credentials": "none",
          "PKCE": true,
          "Scope": "openid profile email accounts.read",
          "Custom Request Parameters": {
            "prompt": {
              "Value": "login",
              "Use": "In Auth Request"
            }
          }
        }
      }
    }
  }
}
```

Select the `dev` environment in the HTTP Client.

### Ajay request

```text
### Keycloak - Ajay - Account 10001
GET http://localhost:8080/api/accounts/10001
Authorization: Bearer {{$auth.token("keycloak-ajay")}}
```

Run the request and sign in to Keycloak as the demo `ajay` user when prompted.

Expected: HTTP `200` and account `10001`.

Never copy the literal bearer token into the `.http` request. Keep using `$auth.token(...)`.

## 8. Recommended live authorization tests

### Ajay's own account

```text
GET http://localhost:8080/api/accounts/10001
Authorization: Bearer {{$auth.token("keycloak-ajay")}}
```

Expected: `200`.

### Ajay attempts John's account

```text
GET http://localhost:8080/api/accounts/20001
Authorization: Bearer {{$auth.token("keycloak-ajay")}}
```

Expected: `403`.

### Ajay's account list

```text
GET http://localhost:8080/api/accounts
Authorization: Bearer {{$auth.token("keycloak-ajay")}}
```

Expected: only Ajay's accounts, `10001` and `10002`.

### Ajay attempts admin endpoint

```text
GET http://localhost:8080/api/admin
Authorization: Bearer {{$auth.token("keycloak-ajay")}}
```

Expected: `403`.

### Admin endpoint

```text
GET http://localhost:8080/api/admin
Authorization: Bearer {{$auth.token("keycloak-admin")}}
```

Sign in as the synthetic realm user `admin`, not the Keycloak bootstrap administrator.

Expected: `200`.

### Admin account list

```text
GET http://localhost:8080/api/accounts
Authorization: Bearer {{$auth.token("keycloak-admin")}}
```

Expected: HTTP `200` with an empty list because the demo admin user owns no sample accounts.

### Admin attempts Ajay's account

```text
GET http://localhost:8080/api/accounts/10001
Authorization: Bearer {{$auth.token("keycloak-admin")}}
```

Expected: `403`. The `ADMIN` authority does not bypass account ownership.

## 9. Stop the environment

Use the same Compose files used to start the stack:

```powershell
docker compose `
  --env-file docker/.env `
  -f docker/compose.yaml `
  -f docker/compose.keycloak.yaml `
  down
```

Verify:

```powershell
docker ps
```

Unrelated containers belong to other Docker/Compose projects and are not removed by this command.

## Troubleshooting

### Keycloak container does not become healthy

Check:

```powershell
docker compose `
  --env-file docker/.env `
  -f docker/compose.yaml `
  -f docker/compose.keycloak.yaml `
  ps
```

Then inspect logs:

```powershell
docker compose `
  --env-file docker/.env `
  -f docker/compose.yaml `
  -f docker/compose.keycloak.yaml `
  logs keycloak
```

Confirm port `8180` is not already in use and `docker/.env` contains local bootstrap values.

### Compose says a Keycloak admin variable is missing

Create `docker/.env` from the committed template and replace its placeholders with local-only values:

```powershell
Copy-Item docker\keycloak.env.template docker\.env
```

Do not commit the resulting `.env`.

### Realm is missing

Confirm the realm import file exists:

```text
docker/keycloak/account-demo-realm.json
```

The Keycloak Compose service mounts `docker/keycloak` into Keycloak's import directory and starts Keycloak with realm import enabled.

Inspect Keycloak logs for import messages if necessary.

### Account Service returns 401

A `401` means authentication failed. Check:

- a Bearer token was actually sent
- the token has not expired
- the token was issued by the expected `account-demo` realm
- the token audience contains `account-service`
- the token contains a valid `customer_id`
- Account Service can reach the configured JWKS endpoint

In IntelliJ, keep the request as `$auth.token(...)` instead of pasting a stale literal token.

### Account Service returns 403

A `403` means authentication succeeded but authorization failed. Common test cases include:

- valid token lacks `accounts.read`
- Ajay tries to access John's account
- Ajay tries `/api/admin`
- admin tries to access an account owned by Ajay or John

`ADMIN` does not bypass account ownership or the account scope requirement.

### Admin request still behaves like Ajay

The IntelliJ OAuth browser can retain a Keycloak login session, and IntelliJ can cache an access token per auth configuration.

Use a separate named configuration such as `keycloak-admin`. If the browser still reuses another user's session, force a new authentication flow. Adding an authorization-request `prompt=login` parameter can make Keycloak request credentials again.

Do not diagnose identity by pasting the bearer token into chat or an online JWT decoder.

### IntelliJ shows red lines in the Compose healthcheck

First validate with Docker itself:

```powershell
docker compose `
  --env-file docker/.env `
  -f docker/compose.yaml `
  -f docker/compose.keycloak.yaml `
  config --quiet
```

If Docker accepts the configuration and the Keycloak container becomes healthy, editor highlighting may be an IDE inspection/schema issue rather than an invalid Compose file. Check IntelliJ's inspection message before changing a working healthcheck.

### Keycloak/JWKS is unavailable

Account Service must not fall back to HMAC or RSA validation in `keycloak` mode. If keys are already cached, previously issued still-valid tokens may continue to validate until normal JWT validation prevents their use. A fresh process that cannot obtain the required keys cannot validate tokens.

### Port conflict

This project uses:

- Account Service: `8080`
- Keycloak: `8180`

Stop the conflicting process/container or change the local development configuration deliberately and update all matching issuer/client settings together.

### Docker starts unrelated containers

Use:

```powershell
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Image}}"
```

An unrelated container belongs to a different Docker/Compose workflow. Stop only that container if it is not needed; do not delete unrelated project resources as part of Keycloak troubleshooting.

## Security notes

- Never commit `docker/.env`.
- Never commit Keycloak bootstrap credentials, real user credentials, access tokens, refresh tokens, private keys, or raw realm exports containing sensitive/generated material.
- `docker/keycloak.env.template` contains placeholders only.
- The committed realm uses synthetic development accounts/passwords only.
- Do not paste complete access tokens into tickets, documentation, chat, or online decoding tools.
- Keycloak `start-dev` and HTTP are for local development, not production deployment.
- Preserve the fixed issuer/audience trust boundary and change only the JWKS location between host and Docker execution.

## Reference behavior

Keycloak's official Docker guide documents the published Keycloak container image, bootstrap administrator variables, development startup, realms, users, and OpenID Connect clients. Keycloak also documents realm JSON import/export and readiness health endpoints. IntelliJ IDEA documents OAuth2 HTTP Client authentication, named auth configurations, `$auth.token(...)`, and its built-in browser login flow.
