package example.scopedtokens;

import io.github.acwilan.laravel4j.core.ApiTokens;
import io.github.acwilan.laravel4j.core.Application;
import io.github.acwilan.laravel4j.core.Environment;
import io.github.acwilan.laravel4j.core.Response;
import io.github.acwilan.laravel4j.core.Router;
import io.github.acwilan.laravel4j.core.SessionAuth;
import io.github.acwilan.laravel4j.database.Database;
import io.github.acwilan.laravel4j.database.DatabaseSettings;
import org.flywaydb.core.Flyway;

import javax.sql.DataSource;
import java.io.PrintStream;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class TokenApp {
    private static final String OWNER_EMAIL = "demo@example.test";
    private static final String READ_REPORTS = "reports:read";
    private static final String WRITE_REPORTS = "reports:write";

    public static void main(String[] args) throws Exception {
        run(Environment.system(), System.out, args);
    }

    static void run(Environment environment, PrintStream out, String... args) throws Exception {
        String usage = "Usage: migrate | serve | issue <reports:read|reports:write> | revoke <token-id>";
        if (args.length == 0 || args.length != switch (args[0]) {
            case "migrate", "serve" -> 1;
            case "issue", "revoke" -> 2;
            default -> 0;
        }) {
            throw new IllegalArgumentException(usage);
        }

        try (var database = openDatabase(environment)) {
            var dataSource = database.dataSource();
            var tokens = new ApiTokens(dataSource);
            switch (args[0]) {
                case "migrate" -> Flyway.configure().dataSource(dataSource).load().migrate();
                case "serve" -> {
                    try (var app = start(8080, tokens)) {
                        out.println("Reports API listening on http://127.0.0.1:" + app.port());
                        app.join();
                    }
                }
                case "issue" -> {
                    String scope = args[1];
                    if (!Set.of(READ_REPORTS, WRITE_REPORTS).contains(scope)) {
                        throw new IllegalArgumentException(usage);
                    }
                    var issued = tokens.issue(owner(dataSource), Set.of(scope));
                    out.println("Token ID: " + issued.id());
                    out.println("Bearer token: " + issued.secret());
                }
                case "revoke" -> {
                    if (!tokens.revoke(owner(dataSource), UUID.fromString(args[1]))) {
                        throw new IllegalArgumentException("Token not found for the demo account.");
                    }
                    out.println("Token revoked.");
                }
            }
        }
    }

    static Database openDatabase(Environment environment) {
        var defaults = new DatabaseSettings("jdbc:postgresql://127.0.0.1:5432/tokens", "tokens", "tokens");
        return new Database(DatabaseSettings.postgres(environment, defaults), 2);
    }

    static Application start(int port, ApiTokens tokens) throws Exception {
        var router = new Router();
        router.get("/api/reports", tokens.requireScopes(Set.of(READ_REPORTS), (request, principal) ->
                Response.json(200, Map.of("report", "Quarterly sales", "account", principal.user().email()))));
        return Application.start("127.0.0.1", port, router);
    }

    private static SessionAuth.User owner(DataSource database) throws SQLException {
        try (var connection = database.getConnection();
             var select = connection.prepareStatement("SELECT id FROM laravel4j_users WHERE email = ?")) {
            select.setString(1, OWNER_EMAIL);
            try (var rows = select.executeQuery()) {
                if (!rows.next()) {
                    throw new IllegalStateException("Demo account missing. Run migrate first.");
                }
                return new SessionAuth.User(rows.getLong("id"), OWNER_EMAIL);
            }
        }
    }
}
