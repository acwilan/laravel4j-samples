#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")"

container=$(docker run --detach --rm --publish 127.0.0.1::5432 \
    --env POSTGRES_DB=jobs --env POSTGRES_USER=jobs --env POSTGRES_PASSWORD=jobs postgres:18)
trap 'docker stop "$container" >/dev/null' EXIT

for attempt in {1..60}; do
    if docker exec "$container" pg_isready -h 127.0.0.1 -U jobs -d jobs >/dev/null; then
        port=$(docker port "$container" 5432/tcp)
        export DB_URL="jdbc:postgresql://$port/jobs" DB_USER=jobs DB_PASSWORD=jobs
        ./mvnw -B -ntp verify
        exit
    fi
    sleep 1
done

docker logs "$container" >&2
echo "PostgreSQL did not become ready" >&2
exit 1
