# Background jobs

Submit a report over HTTP, then let a separate worker generate it. Both
processes share a PostgreSQL queue. The walkthrough deliberately makes the
worker fail a job, restarts it with the report source available, and retries
the same job ID. A one-shot scheduler command queues a second report through
the same worker.

The workflow follows Laravel's [worker and failed-job commands](https://laravel.com/php/docs/13.x/queues#retrying-failed-jobs)
and its [one-shot scheduler](https://laravel.com/php/docs/13.x/scheduling#running-the-scheduler).

## Prerequisites and build

Use Java 25, PostgreSQL 18, and the checked-in Maven wrapper. The walkthrough
uses Docker and curl. Verification uses Docker to start a disposable database.

[Install the pinned framework preview](../../README.md#install-the-pinned-framework-preview)
from the repository root. In that shell, build the runnable jar:

```sh
cd samples/background-jobs
./mvnw -B -ntp package
```

## Start PostgreSQL and the web process

Run the following from the sample directory. Use these local example
credentials in each terminal. The commands default to the same values.

```sh
docker run --detach --rm --name laravel4j-jobs --publish 127.0.0.1:5432:5432 \
  --env POSTGRES_DB=jobs --env POSTGRES_USER=jobs --env POSTGRES_PASSWORD=jobs postgres:18
docker exec laravel4j-jobs pg_isready -h 127.0.0.1 -U jobs -d jobs
```

Repeat the readiness check until it reports `accepting connections`. Set
`DB_URL`, `DB_USER`, and `DB_PASSWORD` in each terminal if you are using a
different database. The web process binds to loopback. Set `PORT` if 8080 is
in use and adjust the curl URLs to match.

```sh
export DB_URL=jdbc:postgresql://127.0.0.1:5432/jobs DB_USER=jobs DB_PASSWORD=jobs
java -jar target/background-jobs-1.0-SNAPSHOT.jar migrate
java -jar target/background-jobs-1.0-SNAPSHOT.jar web
```

## Dispatch, observe failure, and retry

1. From another terminal, submit a report while the worker is stopped.

   ```sh
   curl -i -X POST http://127.0.0.1:8080/reports
   ```

   Expect HTTP `202 Accepted`, a JSON job ID, and a `Location` header with
   `/reports/<id>`. Save that ID as `report_id` for the next steps. A GET to
   the location returns `404` until a completed report exists.

2. In a worker terminal, simulate an unavailable report source.

   ```sh
   DEMO_FAIL_REPORTS=true java -jar target/background-jobs-1.0-SNAPSHOT.jar queue:work
   ```

   Wait for `Worker started`. In the terminal where you submitted the report,
   run the following until you see your ID with `attempts=1` and
   `ReportSourceUnavailable`. The sample gives each job one attempt so you
   can observe a terminal failure quickly.

   ```sh
   java -jar target/background-jobs-1.0-SNAPSHOT.jar queue:failed
   ```

3. Press Ctrl+C in the worker terminal. Restart it with the source available.

   ```sh
   DEMO_FAIL_REPORTS=false java -jar target/background-jobs-1.0-SNAPSHOT.jar queue:work
   ```

   In the terminal where you submitted the report, requeue the original ID.

   ```sh
   java -jar target/background-jobs-1.0-SNAPSHOT.jar queue:retry "$report_id"
   curl -i "http://127.0.0.1:8080/reports/$report_id"
   java -jar target/background-jobs-1.0-SNAPSHOT.jar queue:failed
   ```

   Retry prints `Requeued <id>` and gives the job a fresh attempt budget.
   Repeat the GET until it returns HTTP `200 OK` with the same ID,
   `"source":"web"`, and `"summary":"Daily report generated"`. On a fresh
   database the failure list now prints `No failed jobs.`. The worker writes
   the report and consumes its job in one PostgreSQL transaction.

## Run the scheduled command

With both processes running, invoke the scheduler once.

```sh
java -jar target/background-jobs-1.0-SNAPSHOT.jar schedule:run
```

The schedule is due every minute in UTC. Each invocation evaluates the
current minute and prints `Scheduled report <id>` after enqueueing a job.
Fetch `/reports/<id>` with the printed ID. Once the worker finishes, expect
HTTP `200 OK` and `"source":"schedule"`. Each manual invocation queues a
separate report.

## Verify and clean up

From the sample directory, run:

```sh
bash verify.sh
```

The script starts a disposable PostgreSQL 18 container on an available port,
runs Maven verification, and removes the container on exit. The integration
test migrates the database and launches the packaged web and worker commands
in separate JVMs. It checks HTTP dispatch, a recorded failure, successful
retry with the original ID, a fresh successful report, and scheduled
processing. The test stops its Java processes on exit.

For the manual walkthrough, press Ctrl+C in the worker and web terminals.
Then remove the manual database container and its sample data:

```sh
docker stop laravel4j-jobs
```
