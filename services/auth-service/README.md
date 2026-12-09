# Auth Service

## Local setup

Auth Service listens on `http://localhost:8081` and uses the `auth_db` MySQL database. Start the repository's MySQL instance and initialize its service databases first.

The service requires an RS256 key pair. In PowerShell, generate a development key pair outside the repository and set base64 DER environment values in the same terminal used to launch Maven:

```powershell
$keyDir = Join-Path $env:TEMP 'taskflow-auth-jwt'
New-Item -ItemType Directory -Force $keyDir | Out-Null
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out (Join-Path $keyDir 'private.pem')
openssl pkcs8 -topk8 -nocrypt -in (Join-Path $keyDir 'private.pem') -outform DER -out (Join-Path $keyDir 'private.pk8')
openssl pkey -in (Join-Path $keyDir 'private.pem') -pubout -outform DER -out (Join-Path $keyDir 'public.der')
$env:JWT_PRIVATE_KEY_BASE64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes((Join-Path $keyDir 'private.pk8')))
$env:JWT_PUBLIC_KEY_BASE64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes((Join-Path $keyDir 'public.der')))
mvn -pl services/auth-service spring-boot:run
```

Flyway applies versioned schema migrations when the service starts. Production deployments must supply a durable RSA key pair through a secret manager; rotating the key invalidates existing access tokens unless old public keys remain published during the rotation window.

## Google sign-in setup

Google sign-in and registration use the backend OAuth 2.0 authorization-code flow. Docker Compose passes these values from the root `.env` file:

```dotenv
GOOGLE_CLIENT_ID=your-google-client-id.apps.googleusercontent.com
GOOGLE_CLIENT_SECRET=your-google-client-secret
GOOGLE_REDIRECT_URI=http://localhost:8080/login/oauth2/code/google
TASKFLOW_FRONTEND_URL=http://localhost:5173
```

For a direct `mvn spring-boot:run`, set the same environment variables in the launch terminal. In Google Cloud Console, create a **Web application** OAuth client and add this authorized redirect URI for local development:

```text
http://localhost:8080/login/oauth2/code/google
```

For deployment, set `GOOGLE_REDIRECT_URI` to the public gateway callback URL and `TASKFLOW_FRONTEND_URL` to the public frontend origin. Keep the client secret in the backend environment; do not add it to the Vite frontend environment. The first successful Google sign-in creates a TaskFlow account. A verified Google email that already belongs to a TaskFlow account links Google sign-in to that account.

## API

| Method | Path | Result |
|---|---|---|
| POST | `/api/v1/auth/register` | Create account and issue access/refresh tokens |
| POST | `/api/v1/auth/login` | Verify credentials and issue tokens |
| GET | `/api/v1/auth/google` | Start Google sign-in or registration |
| POST | `/api/v1/auth/google/exchange` | Exchange the short-lived Google login code for TaskFlow tokens |
| POST | `/api/v1/auth/refresh` | Revoke old refresh token and rotate token pair |
| POST | `/api/v1/auth/logout` | Revoke refresh token; returns 204 |
| GET | `/api/v1/users/me` | Return current user's profile; requires Bearer access token |
| PUT | `/api/v1/users/me` | Update current user's full name |
| GET | `/api/v1/auth/.well-known/jwks.json` | Publish the public key used by other services |
| GET | `/api/v1/admin/ping` | Verify platform administrator access |
| GET | `/api/v1/admin/users` | Search and page through account metadata |
| GET | `/api/v1/admin/users/{id}` | View account metadata and active refresh-token count |
| POST | `/api/v1/admin/users/{id}/lock` | Lock an account, revoke refresh tokens, and audit |
| POST | `/api/v1/admin/users/{id}/unlock` | Unlock an account and audit |
| GET | `/api/v1/admin/audit-logs` | Read paginated administrator audit history |
| GET | `/api/v1/admin/stats/users` | Read aggregated account statistics |

Admin bootstrap and lock behavior are documented in [`docs/architecture/admin.md`](../../docs/architecture/admin.md).
The OpenAPI controllers are tagged `Admin`; import [`docs/api/admin-auth.postman_collection.json`](../../docs/api/admin-auth.postman_collection.json) for example requests.

Passwords require at least 8 characters and are stored as BCrypt hashes. Refresh tokens are random opaque values; only their SHA-256 hashes are stored. Access JWTs use RS256 and contain `userId`, `email`, `iat`, and `exp`; no global role is included.

## Postman

Import [`postman/TaskFlow Auth Service.postman_collection.json`](postman/TaskFlow%20Auth%20Service.postman_collection.json), then run the requests in order. The collection checks duplicate email and wrong-password responses, captures access/refresh tokens, exercises `/users/me` and token rotation, and logs out. Set `baseUrl` if the service uses a different host or port.

Run the Auth Service unit tests from the repository root with:

```powershell
mvn -pl services/auth-service test
```
