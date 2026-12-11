package example.services;

import io.github.acwilan.laravel4j.core.Application;
import io.github.acwilan.laravel4j.core.Json;
import io.github.acwilan.laravel4j.core.Validation;
import io.github.acwilan.laravel4j.core.cache.MemoryCacheStore;
import io.github.acwilan.laravel4j.messaging.Notification;
import io.github.acwilan.laravel4j.messaging.NotificationFake;
import io.github.acwilan.laravel4j.storage.LocalStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

class NoteApplicationTest {
    @TempDir
    Path disk;

    @Test
    void storesUtf8ContentCachesItsSizeAndRecordsOneDelivery() throws Exception {
        // Given
        var cache = new MemoryCacheStore();
        var notifications = new NotificationFake();
        try (var validation = new Validation();
             var app = NoteApplication.start(0, new LocalStorage(disk), cache, notifications, validation);
             var client = HttpClient.newHttpClient()) {
            // When
            var created = client.send(create(app, """
                    {"content":"Café","recipient":"reader@example.test"}
                    """), HttpResponse.BodyHandlers.ofString());
            var location = created.headers().firstValue("Location").orElseThrow();
            var first = client.send(request(app, location).build(), HttpResponse.BodyHandlers.ofString());
            var second = client.send(request(app, location).build(), HttpResponse.BodyHandlers.ofString());
            var outbox = client.send(request(app, "/api/outbox").build(), HttpResponse.BodyHandlers.ofString());

            // Then
            assertThat(created.statusCode()).isEqualTo(201);
            var id = UUID.fromString(location.substring("/api/notes/".length()));
            assertThat(disk.resolve("notes").resolve(id + ".txt")).hasBinaryContent("Café".getBytes(UTF_8));
            assertThat(first.statusCode()).isEqualTo(200);
            assertThat(first.headers().firstValue("X-Cache")).contains("MISS");
            assertThat(Json.read(first.body().getBytes(UTF_8), NoteApplication.Summary.class))
                    .isEqualTo(new NoteApplication.Summary(id, 5));
            assertThat(cache.get("note-size:" + id)).contains("5");
            assertThat(second.statusCode()).isEqualTo(200);
            assertThat(second.headers().firstValue("X-Cache")).contains("HIT");
            assertThat(second.body()).isEqualTo(first.body());
            assertThat(outbox.statusCode()).isEqualTo(200);
            assertThat(Json.read(outbox.body().getBytes(UTF_8), Notification[].class))
                    .containsExactly(new Notification("mail", "reader@example.test", "Note saved",
                            "Your note " + id + " is ready."));
        }
    }

    @Test
    void rejectsInvalidNotesBeforeStoringOrNotifying() throws Exception {
        // Given
        var notifications = new NotificationFake();
        try (var validation = new Validation();
             var app = NoteApplication.start(0, new LocalStorage(disk), new MemoryCacheStore(),
                     notifications, validation);
             var client = HttpClient.newHttpClient()) {
            // When
            var response = client.send(create(app, """
                    {"content":"Hello","recipient":"invalid"}
                    """), HttpResponse.BodyHandlers.ofString());

            // Then
            assertThat(response.statusCode()).isEqualTo(422);
            assertThat(disk).isEmptyDirectory();
            assertThat(notifications.deliveries()).isEmpty();
        }
    }

    @Test
    void missingNoteReturnsNotFound() throws Exception {
        // Given
        try (var validation = new Validation();
             var app = NoteApplication.start(0, new LocalStorage(disk), new MemoryCacheStore(),
                     new NotificationFake(), validation);
             var client = HttpClient.newHttpClient()) {
            // When
            var response = client.send(request(app, "/api/notes/00000000-0000-0000-0000-000000000000").build(),
                    HttpResponse.BodyHandlers.ofString());

            // Then
            assertThat(response.statusCode()).isEqualTo(404);
            assertThat(response.headers().firstValue("X-Cache")).isEmpty();
        }
    }

    private static HttpRequest create(Application app, String body) {
        return request(app, "/api/notes")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    private static HttpRequest.Builder request(Application app, String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + app.port() + path))
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(10));
    }
}
