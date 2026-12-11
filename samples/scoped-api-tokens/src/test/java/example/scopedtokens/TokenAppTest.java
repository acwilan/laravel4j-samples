package example.scopedtokens;

import io.github.acwilan.laravel4j.core.ApiTokens;
import io.github.acwilan.laravel4j.core.Application;
import io.github.acwilan.laravel4j.core.Environment;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

class TokenAppTest {
    private static final Environment ENVIRONMENT = Environment.system();

    @BeforeAll
    static void migrate() throws Exception {
        command("migrate");
    }

    @Test
    void permitsTheRequiredScopeAndDeniesTheSameTokenAfterRevocation() throws Exception {
        // Given
        var token = issue("reports:read");
        try (var database = TokenApp.openDatabase(ENVIRONMENT);
             var app = TokenApp.start(0, new ApiTokens(database.dataSource()));
             var client = HttpClient.newHttpClient()) {
            // When
            var before = readReport(client, app, token.secret());
            String revoked = command("revoke", token.id());
            var after = readReport(client, app, token.secret());

            // Then
            assertThat(before.statusCode()).isEqualTo(200);
            assertThat(before.body()).contains("Quarterly sales", "demo@example.test");
            assertThat(revoked).isEqualTo("Token revoked.");
            assertThat(after.statusCode()).isEqualTo(401);
            assertThat(after.headers().firstValue("WWW-Authenticate")).contains("Bearer");
        }
    }

    @Test
    void deniesAValidTokenWithAnInsufficientScope() throws Exception {
        // Given
        var token = issue("reports:write");
        try (var database = TokenApp.openDatabase(ENVIRONMENT);
             var app = TokenApp.start(0, new ApiTokens(database.dataSource()));
             var client = HttpClient.newHttpClient()) {
            // When
            var response = readReport(client, app, token.secret());

            // Then
            assertThat(response.statusCode()).isEqualTo(403);
            assertThat(response.headers().firstValue("WWW-Authenticate"))
                    .contains("Bearer error=\"insufficient_scope\"");
        } finally {
            command("revoke", token.id());
        }
    }

    private static HttpResponse<String> readReport(HttpClient client, Application app, String secret)
            throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + app.port() + "/api/reports"))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + secret)
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static Token issue(String scope) throws Exception {
        var lines = command("issue", scope).lines().toList();
        return new Token(lines.get(0).substring("Token ID: ".length()),
                lines.get(1).substring("Bearer token: ".length()));
    }

    private static String command(String... args) throws Exception {
        var output = new ByteArrayOutputStream();
        try (var out = new PrintStream(output, true, UTF_8)) {
            TokenApp.run(ENVIRONMENT, out, args);
        }
        return output.toString(UTF_8).strip();
    }

    private record Token(String id, String secret) {}
}
