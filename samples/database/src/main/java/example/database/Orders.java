package example.database;

import io.github.acwilan.laravel4j.database.Database;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;

import java.util.List;

import static org.jooq.Records.mapping;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;

final class Orders {
    private static final Table<Record> PRODUCTS = table(name("products"));
    private static final Table<Record> ORDERS = table(name("orders"));
    private static final Table<Record> LINES = table(name("order_lines"));
    private static final Field<String> SKU = field(name("products", "sku"), String.class);
    private static final Field<String> PRODUCT_NAME = field(name("products", "product_name"), String.class);
    private static final Field<Integer> STOCK = field(name("products", "stock"), Integer.class);
    private static final Field<String> ORDER_REF = field(name("orders", "order_ref"), String.class);
    private static final Field<String> LINE_ORDER = field(name("order_lines", "order_ref"), String.class);
    private static final Field<String> LINE_SKU = field(name("order_lines", "sku"), String.class);
    private static final Field<Integer> QUANTITY = field(name("order_lines", "quantity"), Integer.class);

    private final Database database;

    Orders(Database database) {
        this.database = database;
    }

    void seed() {
        database.transaction(sql -> {
            sql.insertInto(PRODUCTS, SKU, PRODUCT_NAME, STOCK).values("PENCIL", "Pencil", 5)
                    .onConflict(SKU).doNothing().execute();
            sql.insertInto(ORDERS, ORDER_REF).values("seed-order")
                    .onConflict(ORDER_REF).doNothing().execute();
            sql.insertInto(LINES, LINE_ORDER, LINE_SKU, QUANTITY).values("seed-order", "PENCIL", 1)
                    .onConflict(LINE_ORDER, LINE_SKU).doNothing().execute();
        });
    }

    List<OrderLine> lines() {
        return database.sql().select(ORDER_REF, SKU, PRODUCT_NAME, QUANTITY, STOCK)
                .from(ORDERS)
                .join(LINES).on(LINE_ORDER.eq(ORDER_REF))
                .join(PRODUCTS).on(SKU.eq(LINE_SKU))
                .orderBy(ORDER_REF, SKU)
                .fetch(mapping(OrderLine::new));
    }

    void checkout(String reference, String sku, int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        database.transaction(sql -> {
            sql.insertInto(ORDERS, ORDER_REF).values(reference).execute();
            // PostgreSQL checks the stock predicate as part of the update, including concurrent checkouts.
            int updated = sql.update(PRODUCTS).set(STOCK, STOCK.minus(quantity))
                    .where(SKU.eq(sku).and(STOCK.ge(quantity))).execute();
            if (updated == 0) {
                throw new IllegalArgumentException("Insufficient stock for " + sku);
            }
            sql.insertInto(LINES, LINE_ORDER, LINE_SKU, QUANTITY).values(reference, sku, quantity).execute();
        });
    }

    record OrderLine(String reference, String sku, String product, int quantity, int stock) {}
}
