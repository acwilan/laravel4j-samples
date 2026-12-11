package example.jsonapi;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.acwilan.laravel4j.core.Application;
import io.github.acwilan.laravel4j.core.Json;
import io.github.acwilan.laravel4j.core.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

class BookApiTest {
    @Test
    void createsABookAndRetrievesItAtTheReturnedLocation() throws Exception {
        // Given
        try (var validation = new Validation();
             var app = BookApi.start(0, validation);
             var client = HttpClient.newHttpClient()) {
            // When
            var created = client.send(createRequest(app, """
                    {"title":"The Left Hand of Darkness"}
                    """), HttpResponse.BodyHandlers.ofString());
            var location = created.headers().firstValue("Location").orElseThrow();
            var retrieved = client.send(request(app, location).GET().build(), HttpResponse.BodyHandlers.ofString());

            // Then
            assertThat(location).isEqualTo("/api/books/1");
            assertThat(created.statusCode()).isEqualTo(201);
            assertThat(retrieved.statusCode()).isEqualTo(200);
            String book = """
                    {"id":1,"title":"The Left Hand of Darkness"}
                    """;
            assertJson(created, book);
            assertJson(retrieved, book);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"title\":\"  \"}"})
    void returnsFieldErrorsForInvalidInput(String input) throws Exception {
        // Given
        try (var validation = new Validation();
             var app = BookApi.start(0, validation);
             var client = HttpClient.newHttpClient()) {
            // When
            var response = client.send(createRequest(app, input), HttpResponse.BodyHandlers.ofString());

            // Then
            assertThat(response.statusCode()).isEqualTo(422);
            assertThat(response.headers().firstValue("Location")).isEmpty();
            assertJson(response, """
                    {"message":"The given data was invalid.","errors":{"title":["Enter a title."]}}
                    """);
        }
    }

    @Test
    void returnsJsonForMalformedInput() throws Exception {
        // Given
        try (var validation = new Validation();
             var app = BookApi.start(0, validation);
             var client = HttpClient.newHttpClient()) {
            // When
            var response = client.send(createRequest(app, "{"), HttpResponse.BodyHandlers.ofString());

            // Then
            assertThat(response.statusCode()).isEqualTo(400);
            assertJson(response, """
                    {"message":"Malformed JSON request body"}
                    """);
        }
    }

    @Test
    void returnsJsonForAMissingBook() throws Exception {
        // Given
        try (var validation = new Validation();
             var app = BookApi.start(0, validation);
             var client = HttpClient.newHttpClient()) {
            // When
            var response = client.send(request(app, "/api/books/1").GET().build(),
                    HttpResponse.BodyHandlers.ofString());

            // Then
            assertThat(response.statusCode()).isEqualTo(404);
            assertJson(response, """
                    {"message":"Book not found."}
                    """);
        }
    }

    private static HttpRequest createRequest(Application app, String body) {
        return request(app, "/api/books")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    private static HttpRequest.Builder request(Application app, String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + app.port() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json");
    }

    private static void assertJson(HttpResponse<String> response, String expected) throws Exception {
        assertThat(response.headers().firstValue("Content-Type")).contains("application/json");
        assertThat(Json.read(response.body().getBytes(UTF_8), JsonNode.class))
                .isEqualTo(Json.read(expected.getBytes(UTF_8), JsonNode.class));
    }
}
