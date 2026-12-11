package example.services;

import io.github.acwilan.laravel4j.core.Application;
import io.github.acwilan.laravel4j.core.Request;
import io.github.acwilan.laravel4j.core.Response;
import io.github.acwilan.laravel4j.core.Router;
import io.github.acwilan.laravel4j.core.Validation;
import io.github.acwilan.laravel4j.core.cache.CacheStore;
import io.github.acwilan.laravel4j.core.cache.MemoryCacheStore;
import io.github.acwilan.laravel4j.messaging.Notification;
import io.github.acwilan.laravel4j.messaging.NotificationFake;
import io.github.acwilan.laravel4j.storage.FileStorage;
import io.github.acwilan.laravel4j.storage.LocalStorage;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;

public final class NoteApplication {
    private static final String NOTES = "/api/notes";
    private static final Duration SUMMARY_TTL = Duration.ofMinutes(5);

    private final FileStorage storage;
    private final CacheStore cache;
    private final NotificationFake notifications;
    private final Validation validation;

    public static void main(String[] args) throws Exception {
        var storage = new LocalStorage(Path.of("target/note-storage"));
        try (var validation = new Validation();
             var app = start(8080, storage, new MemoryCacheStore(), new NotificationFake(), validation)) {
            System.out.println("Notes listening on http://127.0.0.1:" + app.port());
            app.join();
        }
    }

    static Application start(int port, FileStorage storage, CacheStore cache,
                             NotificationFake notifications, Validation validation) throws Exception {
        var notes = new NoteApplication(storage, cache, notifications, validation);
        var router = new Router();
        router.post(NOTES, notes::create);
        router.get(NOTES + "/{id}", notes::summary);
        router.get("/api/outbox", request -> Response.json(200, notifications.deliveries()));
        return Application.start("127.0.0.1", port, router);
    }

    private NoteApplication(FileStorage storage, CacheStore cache, NotificationFake notifications,
                            Validation validation) {
        this.storage = storage;
        this.cache = cache;
        this.notifications = notifications;
        this.validation = validation;
    }

    private Response create(Request request) throws IOException {
        var note = request.json(CreateNote.class);
        validation.validate(note);

        UUID id = UUID.randomUUID();
        storage.put(fileKey(id), note.content().getBytes(UTF_8), "text/plain; charset=utf-8");
        notifications.send(new Notification("mail", note.recipient(), "Note saved",
                "Your note " + id + " is ready."));

        return Response.json(201, Map.of("id", id)).withHeader("Location", NOTES + "/" + id);
    }

    private Response summary(Request request) throws IOException {
        UUID id = request.pathParam("id", UUID::fromString);
        String key = "note-size:" + id;
        var cached = cache.get(key);
        if (cached.isPresent()) {
            return Response.json(200, new Summary(id, Long.parseLong(cached.get())))
                    .withHeader("X-Cache", "HIT");
        }

        try (var file = storage.open(fileKey(id))) {
            long bytes = file.transferTo(OutputStream.nullOutputStream());
            cache.put(key, Long.toString(bytes), SUMMARY_TTL);
            return Response.json(200, new Summary(id, bytes)).withHeader("X-Cache", "MISS");
        } catch (NoSuchFileException missing) {
            return Response.json(404, Map.of("message", "Note not found."));
        }
    }

    private static String fileKey(UUID id) {
        return "notes/" + id + ".txt";
    }

    record CreateNote(@NotBlank @Size(max = 4096) String content,
                      @NotBlank @Email @Size(max = 254) String recipient) {}

    record Summary(UUID id, long bytes) {}
}
