package example.html;

import io.github.acwilan.laravel4j.core.Application;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

class GreetingAppTest {
    @Test
    void rendersTheFormAndServesItsStylesheet() throws Exception {
        // Given
        try (var app = GreetingApp.start(0);
             var client = HttpClient.newHttpClient()) {
            // When
            var page = client.send(request(app, "/").GET().build(), HttpResponse.BodyHandlers.ofString());
            var asset = client.send(request(app, "/assets/greeting.css").GET().build(),
                    HttpResponse.BodyHandlers.ofString());

            // Then
            assertThat(page.statusCode()).isEqualTo(200);
            assertThat(page.headers().firstValue("Content-Type")).contains("text/html;charset=utf-8");
            assertThat(page.body()).contains("<h1>Greeting form</h1>",
                    "<form action=\"/greeting\" method=\"post\">", "name=\"name\"");
            assertThat(page.body()).contains("<link rel=\"stylesheet\" href=\"/assets/greeting.css\">");
            assertThat(asset.statusCode()).isEqualTo(200);
            assertThat(asset.headers().firstValue("Content-Type")).contains("text/css; charset=utf-8");
            assertThat(asset.body()).contains("form {", "display: grid;");
        }
    }

    @Test
    void rendersAnEscapedGreetingAfterFormSubmission() throws Exception {
        // Given
        try (var app = GreetingApp.start(0);
             var client = HttpClient.newHttpClient()) {
            // When
            var page = submit(app, client, "  Léa & <Jo>  ");

            // Then
            assertThat(page.statusCode()).isEqualTo(200);
            assertThat(page.headers().firstValue("Content-Type")).contains("text/html;charset=utf-8");
            assertThat(page.body()).contains("<p>Hello, Léa &amp; &lt;Jo&gt;!</p>")
                    .doesNotContain("<Jo>");
        }
    }

    @Test
    void redisplaysTheFormWithAnErrorForABlankName() throws Exception {
        // Given
        try (var app = GreetingApp.start(0);
             var client = HttpClient.newHttpClient()) {
            // When
            var page = submit(app, client, "  ");

            // Then
            assertThat(page.statusCode()).isEqualTo(422);
            assertThat(page.headers().firstValue("Content-Type")).contains("text/html;charset=utf-8");
            assertThat(page.body()).contains("Enter a name with 1 to 80 characters.",
                            "<form action=\"/greeting\" method=\"post\">")
                    .doesNotContain("Hello,");
        }
    }

    private static HttpResponse<String> submit(Application app, HttpClient client, String name) throws Exception {
        var form = request(app, "/greeting")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("name=" + URLEncoder.encode(name, UTF_8)))
                .build();
        return client.send(form, HttpResponse.BodyHandlers.ofString());
    }

    private static HttpRequest.Builder request(Application app, String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + app.port() + path))
                .timeout(Duration.ofSeconds(10));
    }
}
