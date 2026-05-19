package integration;

import engine.ParsedQuery;
import engine.SqlParser;
import model.response.CommandResponse;
import model.response.ErrorResponse;
import model.response.TableResponse;
import model.result.TableResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import storage.DatabaseManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end tests: SQL string → DatabaseManager → CommandResponse.
 * A temporary "test_data" directory is created before each test and deleted after.
 */
class IntegrationTest {

    private static final String TEST_ROOT = "test_data";
    private static final String DB_NAME = "testdb";

    private SqlParser parser;
    private DatabaseManager manager;

    @BeforeEach void setUp() throws IOException {
        Files.createDirectories(Path.of(TEST_ROOT));
        parser  = new SqlParser();
        manager = new DatabaseManager(TEST_ROOT);
        run("CREATE DATABASE " + DB_NAME);
        run("USE " + DB_NAME);
        run("CREATE TABLE users (id INT PRIMARY KEY, name VARCHAR(100) NOT NULL, age INT)");
    }

    @AfterEach void tearDown() throws IOException {
        try (var stream = Files.walk(Path.of(TEST_ROOT))) {
            stream.sorted(Comparator.reverseOrder()).forEach(p -> {
                try { Files.delete(p); } catch (IOException ignored) { }
            });
        }
    }

    // ---------------------------------------------------------------- helpers
    private CommandResponse run(String sql) {
        try {
            ParsedQuery q = parser.parse(sql);
            return manager.execute(q, sql, parser);
        } catch (Exception e) {
            return CommandResponse.error(e.getMessage(), "");
        }
    }

    private TableResult table(String sql) {
        CommandResponse r = run(sql);
        assertInstanceOf(TableResponse.class, r, "Expected TABLE response for: " + sql);
        return ((TableResponse) r).result();
    }

    private void assertOk(String sql) {
        CommandResponse r = run(sql);
        assertFalse(r instanceof ErrorResponse,
                "Unexpected error for '" + sql + "': " + (r instanceof ErrorResponse e ? e.message() : ""));
    }

    private void assertError(String sql) {
        CommandResponse r = run(sql);
        assertInstanceOf(ErrorResponse.class, r, "Expected error for: " + sql);
    }

    // ---------------------------------------------------------------- INSERT + SELECT
    @Test void insertAndSelectAll() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");

        TableResult result = table("SELECT * FROM users");
        assertEquals(2, result.rows().size());
    }

    @Test void selectWhereEquals() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");

        TableResult result = table("SELECT * FROM users WHERE id = 1");
        assertEquals(1, result.rows().size());
        assertEquals("1", result.rows().getFirst().get(0).toString()); // id column
    }

    @Test void selectWhereGreaterThan() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 17)");
        assertOk("INSERT INTO users VALUES (3, 'Carol', 22)");

        TableResult result = table("SELECT * FROM users WHERE age > 18");
        assertEquals(2, result.rows().size());
    }

    @Test void selectWhereNotEquals() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");

        TableResult result = table("SELECT * FROM users WHERE id != 1");
        assertEquals(1, result.rows().size());
    }

    // ---------------------------------------------------------------- UPDATE + DELETE
    @Test void updateWhere() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("UPDATE users SET name = 'Alicia' WHERE id = 1");

        TableResult result = table("SELECT * FROM users WHERE id = 1");
        assertEquals("Alicia", result.rows().getFirst().get(1));
    }

    @Test void deleteWhere() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");
        assertOk("DELETE FROM users WHERE id = 1");

        assertEquals(1, table("SELECT * FROM users").rows().size());
    }

    // ---------------------------------------------------------------- ORDER BY + LIMIT
    @Test void orderByAsc() {
        assertOk("INSERT INTO users VALUES (1, 'Charlie', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Alice', 25)");
        assertOk("INSERT INTO users VALUES (3, 'Bob', 22)");

        TableResult result = table("SELECT * FROM users ORDER BY name ASC");
        assertEquals("Alice",   result.rows().get(0).get(1));
        assertEquals("Bob",     result.rows().get(1).get(1));
        assertEquals("Charlie", result.rows().get(2).get(1));
    }

    @Test void orderByDesc() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");

        TableResult result = table("SELECT * FROM users ORDER BY age DESC");
        assertEquals("Alice", result.rows().getFirst().get(1));
    }

    @Test void limitResult() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");
        assertOk("INSERT INTO users VALUES (3, 'Carol', 22)");

        assertEquals(2, table("SELECT * FROM users LIMIT 2").rows().size());
    }

    // ---------------------------------------------------------------- validation
    @Test void primaryKeyDuplicateRejected() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertError("INSERT INTO users VALUES (1, 'Bob', 25)");
    }

    @Test void notNullRejected() {
        assertError("INSERT INTO users VALUES (1, null, 30)");
    }

    // ---------------------------------------------------------------- IF EXISTS / IF NOT EXISTS
    @Test void dropTableIfExists() {
        assertOk("DROP TABLE IF EXISTS users");
        assertOk("DROP TABLE IF EXISTS users");  // second time must not error
    }

    @Test void createTableIfNotExists() {
        assertOk("CREATE TABLE IF NOT EXISTS users (id INT)"); // already exists → skip, no error
    }

    // ---------------------------------------------------------------- IS NULL / IS NOT NULL
    @Test void isNullFilter() {
        assertOk("INSERT INTO users (id, name) VALUES (1, 'Alice')"); // age left null
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");
        assertEquals(1, table("SELECT * FROM users WHERE age IS NULL").rows().size());
    }

    @Test void isNotNullFilter() {
        assertOk("INSERT INTO users (id, name) VALUES (1, 'Alice')");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");
        assertEquals(1, table("SELECT * FROM users WHERE age IS NOT NULL").rows().size());
    }

    // ---------------------------------------------------------------- named column INSERT
    @Test void namedInsertDifferentOrder() {
        assertOk("INSERT INTO users (name, id) VALUES ('Alice', 1)");
        TableResult result = table("SELECT * FROM users WHERE id = 1");
        assertEquals(1, result.rows().size());
        assertEquals("Alice", result.rows().getFirst().get(1));
    }

    @Test void namedInsertOmitsNullableColumn() {
        assertOk("INSERT INTO users (id, name) VALUES (1, 'Alice')");
        assertEquals(1, table("SELECT * FROM users WHERE age IS NULL").rows().size());
    }

    @Test void namedInsertUnknownColumnRejected() {
        assertError("INSERT INTO users (id, fake) VALUES (1, 'x')");
    }

    // ---------------------------------------------------------------- COUNT(*)
    @Test void countAll() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");
        TableResult result = table("SELECT COUNT(*) FROM users");
        assertEquals(2, result.rows().getFirst().get(0));
    }

    @Test void countWithWhere() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 17)");
        TableResult result = table("SELECT COUNT(*) FROM users WHERE age > 18");
        assertEquals(1, result.rows().getFirst().get(0));
    }

    // ---------------------------------------------------------------- indexes
    @Test void indexEqualityLookup() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");
        assertOk("CREATE INDEX idx_id ON users (id)");
        assertEquals(1, table("SELECT * FROM users WHERE id = 1").rows().size());
        assertEquals(0, table("SELECT * FROM users WHERE id = 99").rows().size());
    }

    @Test void indexUpdatesOnDelete() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("CREATE INDEX idx_id ON users (id)");
        assertOk("DELETE FROM users WHERE id = 1");
        assertEquals(0, table("SELECT * FROM users WHERE id = 1").rows().size());
    }

    @Test void dropIndexRejectsSecondDrop() {
        assertOk("CREATE INDEX idx_age ON users (age)");
        assertOk("DROP INDEX idx_age ON users");
        assertError("DROP INDEX idx_age ON users");
    }

    // ---------------------------------------------------------------- DESCRIBE
    @Test void describeReturnsAllColumns() {
        TableResult result = table("DESCRIBE users");
        assertEquals(3, result.rows().size()); // id, name, age
        assertEquals("id",   result.rows().get(0).get(0));
        assertEquals("name", result.rows().get(1).get(0));
        assertEquals("age",  result.rows().get(2).get(0));
    }

    // ---------------------------------------------------------------- SHOW CREATE TABLE
    @Test void showCreateTableOutputsSql() {
        TableResult result = table("SHOW CREATE TABLE users");
        assertEquals(1, result.rows().size());
        String sql = result.rows().getFirst().get(1).toString();
        assertTrue(sql.startsWith("CREATE TABLE"));
        assertTrue(sql.contains("id"));
        assertTrue(sql.contains("name"));
    }

    // ---------------------------------------------------------------- SHOW TABLES with row count
    @Test void showTablesIncludesRowCount() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");
        TableResult result = table("SHOW TABLES");
        assertEquals(2, result.columns().size()); // table name + rows columns
        boolean found = false;
        for (List<Object> row : result.rows()) {
            if (row.get(0).equals("users")) {
                assertEquals(2, row.get(1));
                found = true;
            }
        }
        assertTrue(found);
    }

    // ---------------------------------------------------------------- persistence round-trip
    @Test void persistenceRoundTrip() throws Exception {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");

        // Simulate restart: new manager + new parser, USE reloads from disk
        SqlParser p2 = new SqlParser();
        DatabaseManager m2 = new DatabaseManager(TEST_ROOT);
        ParsedQuery useQ = p2.parse("USE " + DB_NAME);
        m2.execute(useQ, "USE " + DB_NAME, p2);

        ParsedQuery selectQ = p2.parse("SELECT * FROM users");
        CommandResponse r = m2.execute(selectQ, "SELECT * FROM users", p2);

        assertInstanceOf(TableResponse.class, r);
        assertEquals(2, ((TableResponse) r).result().rows().size());
    }

    @Test void indexPersistenceRoundTrip() throws Exception {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("CREATE INDEX idx_id ON users (id)");

        // simulate restart
        SqlParser p2 = new SqlParser();
        DatabaseManager m2 = new DatabaseManager(TEST_ROOT);
        m2.execute(p2.parse("USE " + DB_NAME), "USE " + DB_NAME, p2);

        // index should be restored
        CommandResponse r = m2.execute(p2.parse("SHOW INDEXES FROM users"), "SHOW INDEXES FROM users", p2);
        assertInstanceOf(TableResponse.class, r);
        assertEquals(1, ((TableResponse) r).result().rows().size());
    }

    // ---------------------------------------------------------------- transactions
    @Test void commitPersistsData() throws Exception {
        assertOk("BEGIN");
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");
        assertOk("COMMIT");

        // restart and verify data survived
        SqlParser p2 = new SqlParser();
        DatabaseManager m2 = new DatabaseManager(TEST_ROOT);
        m2.execute(p2.parse("USE " + DB_NAME), "USE " + DB_NAME, p2);
        CommandResponse r = m2.execute(p2.parse("SELECT * FROM users"), "SELECT * FROM users", p2);
        assertInstanceOf(TableResponse.class, r);
        assertEquals(2, ((TableResponse) r).result().rows().size());
    }

    @Test void rollbackUndoesChanges() {
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("BEGIN");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");
        assertOk("UPDATE users SET name = 'Alicia' WHERE id = 1");
        assertOk("ROLLBACK");

        TableResult result = table("SELECT * FROM users");
        assertEquals(1, result.rows().size());
        assertEquals("Alice", result.rows().getFirst().get(1));
    }

    @Test void rollbackRemovesNewTable() {
        assertOk("BEGIN");
        assertOk("CREATE TABLE products (id INT PRIMARY KEY, name VARCHAR(100))");
        assertOk("INSERT INTO products VALUES (1, 'Widget')");
        assertOk("ROLLBACK");

        // products table should not exist after rollback
        assertError("SELECT * FROM products");
    }

    @Test void commitThenNoTxnDirOnDisk() {
        assertOk("BEGIN");
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");
        assertOk("COMMIT");

        Path txnDir = Path.of(TEST_ROOT, DB_NAME, ".txn");
        assertFalse(Files.exists(txnDir), ".txn dir should be deleted after COMMIT");
    }

    @Test void crashRecoveryRollsBackOnUse() throws Exception {
        // insert a row before the "crashed" transaction
        assertOk("INSERT INTO users VALUES (1, 'Alice', 30)");

        // simulate crash: begin snapshot manually then do NOT commit
        assertOk("BEGIN");
        assertOk("INSERT INTO users VALUES (2, 'Bob', 25)");
        // do not COMMIT or ROLLBACK — simulate crash by creating a fresh manager

        SqlParser p2 = new SqlParser();
        DatabaseManager m2 = new DatabaseManager(TEST_ROOT);
        CommandResponse useResp = m2.execute(p2.parse("USE " + DB_NAME), "USE " + DB_NAME, p2);

        // USE should warn about crash recovery
        assertFalse(useResp instanceof ErrorResponse);
        String msg = useResp.toString();
        // verify row 2 was rolled back — only Alice should exist
        CommandResponse r = m2.execute(p2.parse("SELECT * FROM users"), "SELECT * FROM users", p2);
        assertInstanceOf(TableResponse.class, r);
        assertEquals(1, ((TableResponse) r).result().rows().size());
    }

    @Test void doubleBeginRejected() {
        assertOk("BEGIN");
        assertError("BEGIN");
        assertOk("ROLLBACK");
    }

    @Test void commitWithoutBeginRejected() {
        assertError("COMMIT");
    }

    @Test void rollbackWithoutBeginRejected() {
        assertError("ROLLBACK");
    }
}
