package example.html;

import freemarker.template.TemplateException;
import io.github.acwilan.laravel4j.core.Application;
import io.github.acwilan.laravel4j.core.Request;
import io.github.acwilan.laravel4j.core.Response;
import io.github.acwilan.laravel4j.core.Router;
import io.github.acwilan.laravel4j.inertia.Views;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class GreetingApp {
    private static final int MAX_NAME_LENGTH = 80;
    private final Views views;

    public static void main(String[] args) throws Exception {
        try (var app = start(8080)) {
            System.out.println("Greeting form listening on http://127.0.0.1:" + app.port());
            app.join();
        }
    }

    static Application start(int port) throws Exception {
        var resources = GreetingApp.class.getClassLoader();
        var greetings = new GreetingApp(new Views(resources, "views"));
        Response stylesheet;
        try (var css = Objects.requireNonNull(resources.getResourceAsStream("assets/greeting.css"),
                "Missing assets/greeting.css")) {
            stylesheet = Response.bytes(200, "text/css; charset=utf-8", css.readAllBytes())
                    .withHeader("X-Content-Type-Options", "nosniff");
        }

        var router = new Router();
        router.get("/", request -> greetings.render(Map.of()));
        router.get("/assets/greeting.css", request -> stylesheet);
        router.post("/greeting", greetings::submit);
        return Application.start("127.0.0.1", port, router);
    }

    private GreetingApp(Views views) {
        this.views = views;
    }

    private Response submit(Request request) throws IOException, TemplateException {
        var names = request.form().getOrDefault("name", List.of());
        String name = names.size() == 1 ? names.getFirst().strip() : "";
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
            var page = render(Map.of("error", "Enter a name with 1 to 80 characters."));
            return Response.bytes(422, "text/html; charset=utf-8", page.body())
                    .withHeader("X-Content-Type-Options", "nosniff")
                    .withHeader("Cache-Control", "no-store");
        }

        return render(Map.of("name", name));
    }

    private Response render(Map<String, String> model) throws IOException, TemplateException {
        return views.render("greeting.ftlh", model).withHeader("Cache-Control", "no-store");
    }
}
