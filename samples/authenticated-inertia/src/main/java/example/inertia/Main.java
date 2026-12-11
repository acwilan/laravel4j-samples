package example.inertia;

import io.github.acwilan.laravel4j.core.Application;
import io.github.acwilan.laravel4j.core.Authorization;
import io.github.acwilan.laravel4j.core.HttpException;
import io.github.acwilan.laravel4j.core.PasswordHasher;
import io.github.acwilan.laravel4j.core.Request;
import io.github.acwilan.laravel4j.core.Response;
import io.github.acwilan.laravel4j.core.Router;
import io.github.acwilan.laravel4j.core.Session;
import io.github.acwilan.laravel4j.core.Validation;
import io.github.acwilan.laravel4j.inertia.Inertia;
import io.github.acwilan.laravel4j.inertia.ViteAssets;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;
import java.util.Optional;

public final class Main {
    private static final String ACCOUNT = "demo.account";
    private static final String TITLE = "demo.title";
    private static final String DEMO_PASSWORD_HASH = PasswordHasher.hash("demo-password".toCharArray());
    private static final Map<String, Account> ACCOUNTS = Map.of(
            "editor@example.test", new Account("editor@example.test", true),
            "viewer@example.test", new Account("viewer@example.test", false));

    private final Inertia inertia;
    private final Validation validation;
    private final Authorization<Account, Ability> authorization = new Authorization<>();

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("HTTP_PORT", "8080"));
        var assets = ViteAssets.load(Main.class.getClassLoader(), "web", "frontend/main.tsx");
        var router = new Router();
        assets.mount(router);
        try (var validation = new Validation()) {
            new Main(new Inertia(assets, "Reading list"), validation).register(router);
            try (var app = Application.start("127.0.0.1", port, router)) {
                System.out.println("Reading list listening on http://127.0.0.1:" + app.port());
                app.join();
            }
        }
    }

    private Main(Inertia inertia, Validation validation) {
        this.inertia = inertia;
        this.validation = validation;
        authorization.register(ReadingList.class, (account, ability, list) -> account.editor());
    }

    private void register(Router router) {
        router.group("/", inertia.middleware(), routes -> {
            routes.get("/", request -> inertia.redirect(request, "/reading-list"));
            routes.get("/sign-in", inertia.render("SignIn", Map.of()));
            routes.post("/sign-in", this::signIn);
            routes.post("/sign-out", this::signOut);
            routes.get("/reading-list", this::show);
            routes.post("/reading-list", this::save);
        });
    }

    private Response signIn(Request request) {
        if (currentAccount(request).isPresent()) {
            return inertia.redirect(request, "/reading-list");
        }
        var input = request.json(Credentials.class);
        var account = ACCOUNTS.get(input.email() == null ? "" : input.email().strip());
        var password = input.password() == null ? "" : input.password();
        if (!PasswordHasher.verify(password.toCharArray(), DEMO_PASSWORD_HASH) || account == null) {
            return inertia.invalid(request, "/sign-in", Map.of("email", "The email or password is incorrect."));
        }
        request.renewSessionId();
        request.session().put(ACCOUNT, account);
        return inertia.redirect(request, "/reading-list");
    }

    private Response signOut(Request request) {
        request.existingSession().ifPresent(Session::invalidate);
        return inertia.redirect(request, "/sign-in");
    }

    private Response show(Request request) {
        var account = currentAccount(request);
        if (account.isEmpty()) {
            return inertia.redirect(request, "/sign-in");
        }
        var list = readingList(request);
        return inertia.render(request, "ReadingList", Map.of(
                "email", account.orElseThrow().email(),
                "title", list.title(),
                "canEdit", authorization.allows(account, Ability.SAVE_TITLE, list)));
    }

    private Response save(Request request) {
        var account = currentAccount(request);
        if (account.isEmpty()) {
            throw new HttpException(401, "Sign in required.");
        }
        if (!authorization.allows(account, Ability.SAVE_TITLE, readingList(request))) {
            throw new HttpException(403, "Only editors can save a title.");
        }
        var input = request.json(TitleInput.class);
        var errors = validation.errors(input);
        if (!errors.isEmpty()) {
            return inertia.invalid(request, "/reading-list", errors);
        }
        request.session().put(TITLE, input.title().strip());
        return inertia.redirect(request, "/reading-list");
    }

    private static Optional<Account> currentAccount(Request request) {
        return request.existingSession().flatMap(session -> session.get(ACCOUNT, Account.class));
    }

    private static ReadingList readingList(Request request) {
        return new ReadingList(request.session().get(TITLE, String.class).orElse(""));
    }

    private enum Ability { SAVE_TITLE }
    private record Account(String email, boolean editor) {}
    private record ReadingList(String title) {}
    private record Credentials(String email, String password) {}
    private record TitleInput(
            @NotBlank(message = "Enter a book title.")
            @Size(max = 120, message = "Use at most 120 characters.")
            String title) {}
}
