package engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SqlParserTest {

    private SqlParser parser;

    @BeforeEach void setUp() { parser = new SqlParser(); }

    // ---------------------------------------------------------------- SELECT
    @Test void selectStar() throws Exception {
        ParsedQuery q = parser.parse("SELECT * FROM users");
        assertEquals("SELECT", q.getCommand());
        assertEquals("users", q.getTableName());
        assertTrue(q.getColumns().contains("*"));
        assertNull(q.getWhereColumn());
    }

    @Test void selectWithWhere() throws Exception {
        ParsedQuery q = parser.parse("SELECT * FROM users WHERE id = 1");
        assertEquals("id", q.getWhereColumn());
        assertEquals("=",  q.getWhereOperator());
        assertEquals("1",  q.getWhereValue());
    }

    @Test void selectWithComparisonOperators() throws Exception {
        ParsedQuery q = parser.parse("SELECT * FROM users WHERE age > 18");
        assertEquals(">", q.getWhereOperator());
        assertEquals("18", q.getWhereValue());

        q = parser.parse("SELECT * FROM users WHERE age <= 65");
        assertEquals("<=", q.getWhereOperator());

        q = parser.parse("SELECT * FROM users WHERE name != 'admin'");
        assertEquals("!=", q.getWhereOperator());
        assertEquals("admin", q.getWhereValue());
    }

    @Test void selectWithOrderBy() throws Exception {
        ParsedQuery q = parser.parse("SELECT * FROM users ORDER BY name ASC");
        assertEquals("name", q.getOrderByColumn());
        assertTrue(q.isOrderByAsc());

        q = parser.parse("SELECT * FROM users ORDER BY age DESC");
        assertEquals("age", q.getOrderByColumn());
        assertFalse(q.isOrderByAsc());
    }

    @Test void selectWithLimit() throws Exception {
        ParsedQuery q = parser.parse("SELECT * FROM users LIMIT 10");
        assertEquals(10, q.getLimit());
    }

    @Test void selectColumnsFromWhereOrderLimit() throws Exception {
        ParsedQuery q = parser.parse("SELECT name FROM users WHERE age > 18 ORDER BY name DESC LIMIT 5");
        assertEquals("name",  q.getOrderByColumn());
        assertFalse(q.isOrderByAsc());
        assertEquals(5, q.getLimit());
        assertEquals(">",  q.getWhereOperator());
    }

    // ---------------------------------------------------------------- INSERT
    @Test void insertSingleRow() throws Exception {
        ParsedQuery q = parser.parse("INSERT INTO users VALUES (1, 'John', 25)");
        assertEquals("INSERT", q.getCommand());
        assertEquals("users", q.getTableName());
        assertEquals(1, q.getValues().size());
        assertEquals(3, q.getValues().getFirst().size());
    }

    @Test void insertMultipleRows() throws Exception {
        ParsedQuery q = parser.parse("INSERT INTO users VALUES (1, 'Alice'), (2, 'Bob')");
        assertEquals(2, q.getValues().size());
    }

    // ---------------------------------------------------------------- UPDATE
    @Test void update() throws Exception {
        ParsedQuery q = parser.parse("UPDATE users SET name = 'Jane' WHERE id = 1");
        assertEquals("UPDATE", q.getCommand());
        assertEquals("name",  q.getUpdateColumn());
        assertEquals("Jane",  q.getUpdateValue());
        assertEquals("id",    q.getWhereColumn());
    }

    // ---------------------------------------------------------------- DELETE
    @Test void delete() throws Exception {
        ParsedQuery q = parser.parse("DELETE FROM users WHERE id = 1");
        assertEquals("DELETE", q.getCommand());
        assertEquals("users",  q.getTableName());
        assertEquals("id",     q.getWhereColumn());
    }

    // ---------------------------------------------------------------- CREATE
    @Test void createTable() throws Exception {
        ParsedQuery q = parser.parse("CREATE TABLE users (id INT PRIMARY KEY, name VARCHAR(255) NOT NULL, active BOOLEAN)");
        assertEquals("CREATE", q.getCommand());
        assertEquals(3, q.getColumnDefs().size());
        assertTrue(q.getColumnDefs().get(0).isPrimaryKey());
        assertFalse(q.getColumnDefs().get(1).isNullable());
    }

    @Test void createTableIfNotExists() throws Exception {
        ParsedQuery q = parser.parse("CREATE TABLE IF NOT EXISTS users (id INT)");
        assertTrue(q.isIfNotExists());
    }

    @Test void createDatabase() throws Exception {
        ParsedQuery q = parser.parse("CREATE DATABASE mydb");
        assertEquals("CREATE_DATABASE", q.getCommand());
        assertEquals("mydb", q.getTableName());
    }

    // ---------------------------------------------------------------- DROP
    @Test void dropTable() throws Exception {
        ParsedQuery q = parser.parse("DROP TABLE users");
        assertEquals("DROP", q.getCommand());
        assertFalse(q.isIfExists());
    }

    @Test void dropTableIfExists() throws Exception {
        ParsedQuery q = parser.parse("DROP TABLE IF EXISTS users");
        assertTrue(q.isIfExists());
    }

    @Test void dropDatabase() throws Exception {
        ParsedQuery q = parser.parse("DROP DATABASE mydb");
        assertEquals("DROP_DATABASE", q.getCommand());
    }

    // ---------------------------------------------------------------- SHOW / HELP
    @Test void showTables() throws Exception {
        assertEquals("SHOW_TABLES",    parser.parse("SHOW TABLES").getCommand());
        assertEquals("SHOW_DATABASES", parser.parse("SHOW DATABASES").getCommand());
    }

    @Test void help() throws Exception {
        assertEquals("HELP", parser.parse("HELP").getCommand());
    }
}
