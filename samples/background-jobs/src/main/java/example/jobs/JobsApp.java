package example.jobs;

import io.github.acwilan.laravel4j.core.Application;
import io.github.acwilan.laravel4j.core.Environment;
import io.github.acwilan.laravel4j.core.Response;
import io.github.acwilan.laravel4j.core.Router;
import io.github.acwilan.laravel4j.core.scheduling.Scheduler;
import io.github.acwilan.laravel4j.database.Database;
import io.github.acwilan.laravel4j.database.DatabaseSettings;
import io.github.acwilan.laravel4j.database.queue.PostgresQueue;
import io.github.acwilan.laravel4j.database.queue.QueueWorker;
import org.flywaydb.core.Flyway;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;

public final class JobsApp {
    private static final String REPORT_JOB = "report.generate";
    private static final String REPORTS = "/reports";
    private final Database database;
    private final PostgresQueue queue;

    public static void main(String[] args) throws Exception {
        if (args.length == 0 || args.length != ("queue:retry".equals(args[0]) ? 2 : 1)) {
            throw new IllegalArgumentException("Usage: migrate | web | queue:work | queue:failed | queue:retry <id> | schedule:run");
        }

        var environment = Environment.system();
        var defaults = new DatabaseSettings("jdbc:postgresql://127.0.0.1:5432/jobs", "jobs", "jobs");
        try (var database = new Database(DatabaseSettings.postgres(environment, defaults), 4)) {
            var app = new JobsApp(database);
            switch (args[0]) {
                case "migrate" -> Flyway.configure().dataSource(database.dataSource()).load().migrate();
                case "web" -> app.serve(environment.getOrDefault("PORT", "8080", Integer::parseInt));
                case "queue:work" -> app.work(environment.getOrDefault("DEMO_FAIL_REPORTS", "false", Boolean::parseBoolean));
                case "queue:failed" -> app.listFailures();
                case "queue:retry" -> app.retry(UUID.fromString(args[1]));
                case "schedule:run" -> app.runSchedule();
                default -> throw new IllegalArgumentException("Unknown command: " + args[0]);
            }
        }
    }

    private JobsApp(Database database) {
        this.database = database;
        this.queue = new PostgresQueue(database.sql());
    }

    private void serve(int port) throws Exception {
        var router = new Router();
        router.post(REPORTS, request -> {
            var id = dispatchReport("web");
            return Response.json(202, Map.of("id", id)).withHeader("Location", REPORTS + "/" + id);
        });
        router.get(REPORTS + "/{id}", request -> {
            var id = request.pathParam("id", UUID::fromString);
            return database.sql().fetchOptional("SELECT source, summary FROM reports WHERE id = ?", id)
                    .map(row -> Response.json(200, Map.of("id", id, "source", row.get("source"),
                            "summary", row.get("summary"))))
                    .orElseGet(() -> Response.json(404, Map.of("message", "No completed report for this ID.")));
        });
        try (var server = Application.start("127.0.0.1", port, router)) {
            System.out.println("Listening on http://127.0.0.1:" + server.port());
            server.join();
        }
    }

    private UUID dispatchReport(String source) {
        return queue.dispatch(REPORT_JOB, source, 1, Duration.ZERO);
    }

    private void work(boolean failReports) throws InterruptedException {
        var handler = queue.transactional((job, transaction) -> {
            if (failReports) {
                throw new ReportSourceUnavailable();
            }
            transaction.execute("INSERT INTO reports (id, source, summary) VALUES (?, ?, ?)",
                    job.id(), job.payload(), "Daily report generated");
        });
        var worker = new QueueWorker(queue, Map.of(REPORT_JOB, handler), Duration.ofSeconds(30));
        var finished = new CountDownLatch(1);
        var runtime = Runtime.getRuntime();
        var shutdown = Thread.ofPlatform().name("queue-shutdown").unstarted(() -> {
            worker.stop();
            try {
                finished.await();
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        });
        runtime.addShutdownHook(shutdown);
        try {
            System.out.println("Worker started");
            worker.run(Duration.ofMillis(200));
        } finally {
            finished.countDown();
            try {
                runtime.removeShutdownHook(shutdown);
            } catch (IllegalStateException ignored) {
                // The JVM is already running its shutdown hooks.
            }
        }
    }

    private void listFailures() {
        var failures = queue.failedJobs(20);
        if (failures.isEmpty()) {
            System.out.println("No failed jobs.");
        }
        failures.forEach(job -> System.out.printf("%s | %s | attempts=%d | %s | %s%n",
                job.id(), job.type(), job.attempts(), job.error(), job.failedAt()));
    }

    private void retry(UUID id) {
        if (!queue.retry(id)) {
            throw new IllegalArgumentException("No failed job with ID " + id);
        }
        System.out.println("Requeued " + id);
    }

    private void runSchedule() throws InterruptedException {
        var scheduler = new Scheduler(Clock.systemUTC());
        scheduler.cron("dispatch-report", "* * * * *", ZoneOffset.UTC,
                () -> System.out.println("Scheduled report " + dispatchReport("schedule")));
        var failures = scheduler.runDue(null);
        if (!failures.isEmpty()) {
            var failure = failures.getFirst();
            throw new IllegalStateException("Schedule failed: " + failure.name(), failure.cause());
        }
    }

    private static final class ReportSourceUnavailable extends RuntimeException {}
}
