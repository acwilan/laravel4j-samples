# Database application

This command-line sample uses Laravel4j's `Database` to open a PostgreSQL
connection, Flyway to migrate the schema, and typed jOOQ fields to join orders,
order lines, and products. Checkout creates an order, reserves stock, and adds
an order line in a single transaction.

The workflow follows Laravel's documentation on [migrations](https://laravel.com/docs/12.x/migrations),
[seeding](https://laravel.com/docs/12.x/seeding), [related records](https://laravel.com/docs/12.x/eloquent-relationships),
and [transactions](https://laravel.com/docs/12.x/database#database-transactions).

## Prerequisites

Use Java 25 and PostgreSQL 18. The commands below use Docker to run PostgreSQL.
Install the [pinned Laravel4j preview](../../README.md#install-the-pinned-framework-preview)
and keep its `MAVEN_OPTS` in the shell you use here.

## Build and run

From the catalog root, start an empty database and build the application.

```sh
cd samples/database
docker run --detach --rm --name laravel4j-orders --publish 127.0.0.1:5432:5432 \
  --env POSTGRES_DB=orders --env POSTGRES_USER=orders --env POSTGRES_PASSWORD=orders postgres:18
until docker exec laravel4j-orders pg_isready -h 127.0.0.1 -U orders -d orders; do sleep 1; done
export DB_URL=jdbc:postgresql://127.0.0.1:5432/orders DB_USER=orders DB_PASSWORD=orders
./mvnw -B -ntp -DskipTests package
```

The values above are local examples and match the sample defaults. Set
`DB_URL`, `DB_USER`, and `DB_PASSWORD` to use a different empty database.

Apply the migration and seed the catalog with one product and one example
order. Re-running the seed leaves existing rows and stock counts intact.

```sh
./mvnw -q exec:java -Dexec.args=migrate
./mvnw -q exec:java -Dexec.args=seed
./mvnw -q exec:java -Dexec.args=list
```

The joined result includes `seed-order | Pencil (PENCIL) | quantity=1 | stock=5`.
Stock is the current inventory available for new orders.

```sh
./mvnw -q exec:java -Dexec.args='checkout customer-order PENCIL 2'
./mvnw -q exec:java -Dexec.args=list
```

Checkout prints `Committed customer-order`. The list includes
`customer-order | Pencil (PENCIL) | quantity=2 | stock=3`, and both orders show
the new stock count.

```sh
./mvnw -q exec:java -Dexec.args='checkout retry-order PENCIL 99'
./mvnw -q exec:java -Dexec.args=list
```

The checkout exits nonzero with `Insufficient stock for PENCIL`. The list
still contains the same two orders and stock remains at 3. The exception
rolls back the parent order insert, so you can reuse its reference.

```sh
./mvnw -q exec:java -Dexec.args='checkout retry-order PENCIL 1'
```

The retry prints `Committed retry-order` and leaves two pencils in stock.

## Verify and clean up

Run `bash verify.sh` from this directory. It starts a separate PostgreSQL 18
container on an ephemeral port, runs Maven integration checks for the related
query, successful checkout, and rollback, and stops its database on exit.
Each test migrates and seeds its own temporary schema.

Stop the walkthrough database with `docker stop laravel4j-orders`. Docker
removes the container and its database when it stops.
