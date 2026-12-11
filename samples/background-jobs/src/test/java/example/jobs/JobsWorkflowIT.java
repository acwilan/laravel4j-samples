package example.jobs;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.acwilan.laravel4j.core.Json;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

class JobsWorkflowIT {
    @TempDir
    Path logs;

    @Test
    void dispatchesFailsRetriesAndProcessesScheduledWork() throws Exception {
        // Given
        run("migrate", "migrate");
        var web = start("web", false, "web");
        try (var client = HttpClient.newHttpClient()) {
            String address = awaitLine(web, "web", "Listening on ").substring("Listening on ".length());
            var response = send(client, "POST", address + "/reports");
            assertThat(response.statusCode()).isEqualTo(202);
            String id = json(response).get("id").asText();
            String reportUrl = address + response.headers().firstValue("Location").orElseThrow();
            assertThat(reportUrl).isEqualTo(address + "/reports/" + id);
            assertThat(send(client, "GET", reportUrl).statusCode()).isEqualTo(404);

            // When
            var failingWorker = start("failing-worker", true, "queue:work");
            try {
                awaitLine(failingWorker, "failing-worker", "Worker started");
                await(() -> run("failed", "queue:failed"),
                        result -> result.contains(id + " | report.generate | attempts=1")
                                && result.contains("ReportSourceUnavailable"));
            } finally {
                stop(failingWorker);
            }

            // Then
            assertThat(send(client, "GET", reportUrl).statusCode()).isEqualTo(404);
            var worker = start("worker", false, "queue:work");
            try {
                // When
                assertThat(run("retry", "queue:retry", id)).contains("Requeued " + id);

                // Then
                assertReport(client, reportUrl, id, "web");
                assertThat(run("cleared", "queue:failed")).contains("No failed jobs.");

                // When
                var created = send(client, "POST", address + "/reports");
                String freshId = json(created).get("id").asText();

                // Then
                assertThat(created.statusCode()).isEqualTo(202);
                assertReport(client, address + "/reports/" + freshId, freshId, "web");

                // When
                String scheduled = run("schedule", "schedule:run");
                String jobId = scheduled.lines().filter(line -> line.startsWith("Scheduled report "))
                        .findFirst().orElseThrow().substring("Scheduled report ".length());

                // Then
                assertReport(client, address + "/reports/" + jobId, jobId, "schedule");
            } finally {
                stop(worker);
            }
        } finally {
            stop(web);
        }
    }

    private Process start(String label, boolean failReports, String... args) throws Exception {
        var command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar", System.getProperty("app.jar")));
        command.addAll(List.of(args));
        var process = new ProcessBuilder(command);
        process.environment().put("PORT", "0");
        process.environment().put("DEMO_FAIL_REPORTS", Boolean.toString(failReports));
        return process.redirectErrorStream(true).redirectOutput(logs.resolve(label).toFile()).start();
    }

    private String run(String label, String... args) throws Exception {
        var process = start(label, false, args);
        try {
            assertThat(process.waitFor(30, TimeUnit.SECONDS)).as(label + " finished").isTrue();
            String output = Files.readString(logs.resolve(label));
            assertThat(process.exitValue()).as(output).isZero();
            return output;
        } finally {
            stop(process);
        }
    }

    private String awaitLine(Process process, String label, String prefix) throws Exception {
        String output = await(() -> {
            var log = Files.readString(logs.resolve(label));
            assertThat(process.isAlive()).as(log).isTrue();
            return log;
        }, log -> log.lines().anyMatch(line -> line.startsWith(prefix)));
        return output.lines().filter(line -> line.startsWith(prefix)).findFirst().orElseThrow();
    }

    private static void stop(Process process) throws InterruptedException {
        if (process.isAlive()) {
            process.destroy();
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                assertThat(process.waitFor(10, TimeUnit.SECONDS)).isTrue();
            }
        }
    }

    private static HttpResponse<String> send(HttpClient client, String method, String url) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(5))
                .method(method, HttpRequest.BodyPublishers.noBody()).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static JsonNode json(HttpResponse<String> response) throws Exception {
        return Json.read(response.body().getBytes(java.nio.charset.StandardCharsets.UTF_8), JsonNode.class);
    }

    private static void assertReport(HttpClient client, String url, String id, String source) throws Exception {
        var response = await(() -> send(client, "GET", url), result -> result.statusCode() == 200);
        var report = json(response);
        assertThat(report.get("id").asText()).isEqualTo(id);
        assertThat(report.get("source").asText()).isEqualTo(source);
        assertThat(report.get("summary").asText()).isEqualTo("Daily report generated");
    }

    private static <T> T await(Probe<T> probe, Predicate<T> ready) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        T result;
        do {
            result = probe.read();
            if (ready.test(result)) {
                return result;
            }
            Thread.sleep(100);
        } while (System.nanoTime() < deadline);
        throw new AssertionError("Timed out waiting for expected result. Last observed: " + result);
    }

    @FunctionalInterface
    private interface Probe<T> {
        T read() throws Exception;
    }
}
