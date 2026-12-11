# Scoped API tokens

Issue a bearer token for a demo account, call a report endpoint, and revoke the
token. The sample follows Sanctum's issue, check abilities, and revoke workflow
using Laravel4j's PostgreSQL-backed `ApiTokens` API.
[Laravel Sanctum API token authentication](https://laravel.com/php/docs/13.x/sanctum#api-token-authentication)

## Prerequisites

- Java 25 and the [pinned Laravel4j preview](../../README.md#install-the-pinned-framework-preview).
  Keep the same Maven repository configuration in both terminals.
- PostgreSQL 18 with a dedicated sample database. The commands below use Docker,
  which the verification script also uses.
- `curl` for the HTTP walkthrough.

## Build and run

From the repository root:

```sh
cd samples/scoped-api-tokens
docker run --detach --rm --name scoped-token-db --publish 127.0.0.1:55432:5432 \
  --env POSTGRES_DB=tokens --env POSTGRES_USER=tokens --env POSTGRES_PASSWORD=tokens postgres:18
docker exec scoped-token-db pg_isready -h 127.0.0.1 -U tokens -d tokens
```

Repeat the readiness check until it reports that PostgreSQL accepts connections.
Run the following in the sample directory:

```sh
export DB_URL=jdbc:postgresql://127.0.0.1:55432/tokens DB_USER=tokens DB_PASSWORD=tokens
./mvnw -DskipTests package
./mvnw -Dexec.args=migrate exec:java
./mvnw -Dexec.args=serve exec:java
```

The migration creates the identity tables used by this sample and seeds
`demo@example.test`. The server listens on `127.0.0.1:8080`.

## Walkthrough

In a second terminal in the sample directory, export the same database
settings and issue one token per scope. These are local operator commands for
the seeded account. The database stores token digests and the issue command
prints each plaintext bearer token once.

```sh
./mvnw -q -Dexec.args='issue reports:read' exec:java
./mvnw -q -Dexec.args='issue reports:write' exec:java
```

Copy the read token's ID and both bearer values into these shell variables:

```sh
read_id='paste-read-token-id'
read_token='paste-read-bearer-token'
write_token='paste-write-bearer-token'

curl -i -H "Authorization: Bearer $read_token" http://127.0.0.1:8080/api/reports
curl -i -H "Authorization: Bearer $write_token" http://127.0.0.1:8080/api/reports
```

The `reports:read` token returns `200 OK` and a JSON report with the account
email. The `reports:write` token returns `403 Forbidden` with
`WWW-Authenticate: Bearer error="insufficient_scope"`.

Revoke the read token by ID and retry the same request:

```sh
./mvnw -q -Dexec.args="revoke $read_id" exec:java
curl -i -H "Authorization: Bearer $read_token" http://127.0.0.1:8080/api/reports
```

The command prints `Token revoked.` and the request returns `401 Unauthorized`
with `WWW-Authenticate: Bearer`.

## Verify and clean up

Run `bash verify.sh` from the sample directory. It starts a disposable PostgreSQL
18 container and runs the Maven verification suite. The tests execute the local
issue and revoke commands and make real HTTP requests on an ephemeral loopback
port. They assert the `200`, `403`, and post-revocation `401` responses.

Stop the server with Ctrl+C, then run `docker stop scoped-token-db` and
`./mvnw clean`. The container removal clears the sample database.
