# Local development with Docker Compose

## Prerequisites

- Docker Desktop or Docker Engine with Docker Compose v2.20 or newer (the root Compose file uses `include`).
- A root `.env` file with the database credentials, JWT key values, and `INTERNAL_API_TOKEN` configured.
- `private.pem` and `public.pem` in the repository root. The Base64 JWT values in `.env` must represent the same RSA key pair.

Copy `.env.example` to `.env` if needed, then set the required values. The four database usernames and passwords must match `infrastructure/mysql/init/01-create-databases.sql`. Compose uses the service names and port 3306 for database connections; the `localhost:3307` URLs in `.env` are for running an application directly on the host.

## Start the system

Run from the repository root:

```sh
docker compose up --build
```

To run in the background, add `-d`. Compose starts MySQL first and waits for its healthcheck. Organization and auth wait for MySQL; project waits for organization; task waits for organization and project; the gateway waits for all four services.

Only the gateway is published to the host, on `http://localhost:${GATEWAY_PORT:-8080}`. MySQL and the backend services stay on the `taskflow-net` network. The public key is mounted read-only into the gateway and resource services. The private key file is mounted only into auth-service; auth-service also reads its configured Base64 key material from `.env`.

Auth-service has no Actuator dependency, so its Compose healthcheck requests the public JWKS endpoint. The remaining application healthchecks use `/actuator/health`.

### Debugging individual services (optional host ports)

By default, backend services are isolated inside `taskflow-net`. To publish individual service ports (MySQL: 3307, Auth: 8081, Org: 8082, Project: 8083, Task: 8084) to host for debugging:

```sh
docker compose -f docker-compose.yml -f infrastructure/docker-compose.dev.yml up
```

## Verify

Check that each service reports `healthy`:

```sh
docker compose ps
```

Then call the auth JWKS endpoint through the gateway:

```sh
curl -i http://localhost:8080/api/v1/auth/.well-known/jwks.json
```

The response should be HTTP 200 with the public signing key set. To inspect startup logs, use `docker compose logs -f auth-service organization-service project-service task-service api-gateway`.

Stop the stack with `docker compose down`. The MySQL volume is retained between runs.
