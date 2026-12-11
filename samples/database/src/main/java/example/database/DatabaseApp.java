package example.database;

import io.github.acwilan.laravel4j.core.Environment;
import io.github.acwilan.laravel4j.database.Database;
import io.github.acwilan.laravel4j.database.DatabaseSettings;
import org.flywaydb.core.Flyway;

import java.io.PrintStream;

public final class DatabaseApp {
    public static void main(String[] args) {
        run(Environment.system(), System.out, args);
    }

    static void run(Environment environment, PrintStream out, String... args) {
        String usage = "Usage: migrate | seed | list | checkout <order-ref> <sku> <quantity>";
        if (args.length == 0 || args.length != (args[0].equals("checkout") ? 4 : 1)) {
            throw new IllegalArgumentException(usage);
        }

        var defaults = new DatabaseSettings("jdbc:postgresql://127.0.0.1:5432/orders", "orders", "orders");
        var settings = DatabaseSettings.postgres(environment, defaults);
        try (var database = new Database(settings, 2)) {
            var orders = new Orders(database);
            switch (args[0]) {
                case "migrate" -> Flyway.configure().dataSource(database.dataSource()).load().migrate();
                case "seed" -> orders.seed();
                case "list" -> orders.lines().forEach(line -> out.printf("%s | %s (%s) | quantity=%d | stock=%d%n",
                        line.reference(), line.product(), line.sku(), line.quantity(), line.stock()));
                case "checkout" -> {
                    orders.checkout(args[1], args[2], Integer.parseInt(args[3]));
                    out.println("Committed " + args[1]);
                }
                default -> throw new IllegalArgumentException(usage);
            }
        }
    }
}
