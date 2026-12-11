package example.jsonapi;

import io.github.acwilan.laravel4j.core.Application;
import io.github.acwilan.laravel4j.core.HttpException;
import io.github.acwilan.laravel4j.core.Request;
import io.github.acwilan.laravel4j.core.Response;
import io.github.acwilan.laravel4j.core.Router;
import io.github.acwilan.laravel4j.core.Validation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class BookApi {
    private static final String BOOKS = "/api/books";
    private final Validation validation;
    private final Map<Long, Book> books = new ConcurrentHashMap<>();
    private final AtomicLong nextId = new AtomicLong();

    public static void main(String[] args) throws Exception {
        try (var validation = new Validation();
             var app = start(8080, validation)) {
            System.out.println("Book API listening on http://127.0.0.1:" + app.port());
            app.join();
        }
    }

    static Application start(int port, Validation validation) throws Exception {
        var api = new BookApi(validation);
        var router = new Router();
        router.post(BOOKS, api::create);
        router.get(BOOKS + "/{id}", api::show);
        return Application.start("127.0.0.1", port, router);
    }

    private BookApi(Validation validation) {
        this.validation = validation;
    }

    private Response create(Request request) {
        CreateBook input;
        try {
            input = request.json(CreateBook.class);
        } catch (HttpException error) {
            return Response.json(error.status(), Map.of("message", error.getMessage()));
        }
        validation.validate(input);

        long id = nextId.incrementAndGet();
        var book = new Book(id, input.title());
        books.put(id, book);

        return Response.json(201, book).withHeader("Location", BOOKS + "/" + id);
    }

    private Response show(Request request) {
        long id;
        try {
            id = request.pathParam("id", Long::parseLong);
        } catch (HttpException error) {
            return Response.json(error.status(), Map.of("message", error.getMessage()));
        }
        var book = books.get(id);
        if (book == null) {
            return Response.json(404, Map.of("message", "Book not found."));
        }
        return Response.json(200, book);
    }

    record CreateBook(
            @NotBlank(message = "Enter a title.")
            @Size(max = 120, message = "Use at most 120 characters.")
            String title) {}

    record Book(long id, String title) {}
}
