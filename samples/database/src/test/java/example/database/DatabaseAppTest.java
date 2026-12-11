package example.database;

import io.github.acwilan.laravel4j.core.Environment;
import io.github.acwilan.laravel4j.database.Database;
import io.github.acwilan.laravel4j.database.DatabaseSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import static org.jooq.impl.DSL.name;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseAppTest {
    private final String schema = "test_" + UUID.randomUUID().toString().replace("-", "");
    private Database database;
    private Environment environment;

    @BeforeEach
    void migrateAndSeed() {
        var defaults = new DatabaseSettings("jdbc:postgresql://127.0.0.1:5432/orders", "orders", "orders");
        var settings = DatabaseSettings.postgres(Environment.system(), defaults);
        database = new Database(settings, 1);
        database.sql().createSchema(name(schema)).execute();
        String separator = settings.jdbcUrl().contains("?") ? "&" : "?";
        environment = new Environment(Map.of(
                "DB_URL", settings.jdbcUrl() + separator + "currentSchema=" + schema,
                "DB_USER", settings.user(),
                "DB_PASSWORD", settings.password()));
        command("migrate");
        command("seed");
        command("seed");
    }

    @AfterEach
    void dropTestSchema() {
        if (database != null) {
            try (var connection = database) {
                connection.sql().dropSchemaIfExists(name(schema)).cascade().execute();
            }
        }
    }

    @Test
    void listsTheSeededOrderWithItsRelatedProduct() {
        // Given the migrations and seed ran in the test setup.

        // When
        String listing = command("list");

        // Then
        assertThat(listing.lines().filter(line -> line.startsWith("seed-order |")).toList())
                .containsExactly("seed-order | Pencil (PENCIL) | quantity=1 | stock=5");
    }

    @Test
    void commitsTheOrderLineAndStockChange() {
        // Given
        String reference = "customer-order";

        // When
        String result = command("checkout", reference, "PENCIL", "2");

        // Then
        assertThat(result).contains("Committed customer-order");
        assertThat(command("list").lines().toList())
                .contains("customer-order | Pencil (PENCIL) | quantity=2 | stock=3");
    }

    @Test
    void rollsBackTheOrderWhenThereIsInsufficientStock() {
        // Given
        String before = command("list");

        // When
        assertThatThrownBy(() -> command("checkout", "retry-order", "PENCIL", "99"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Insufficient stock for PENCIL");

        // Then
        assertThat(command("list")).isEqualTo(before);
        // Reusing the primary key proves the failed transaction left no parent order behind.
        assertThat(command("checkout", "retry-order", "PENCIL", "1")).contains("Committed retry-order");
    }

    private String command(String... args) {
        var bytes = new ByteArrayOutputStream();
        try (var output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            DatabaseApp.run(environment, output, args);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
