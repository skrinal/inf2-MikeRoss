package engine;

import model.row.Column;
import java.util.ArrayList;
import java.util.List;

/** Holds the parsed result of a single SQL statement, passed from SqlParser to the engine and manager. */
public class ParsedQuery {
    private String command;
    private String tableName;
    private List<String> columns;
    private List<Column> columnDefs = new ArrayList<>();
    private List<List<String>> values = new ArrayList<>();

    // WHERE
    private String whereColumn;
    private String whereOperator = "=";
    private String whereValue;

    // SET (UPDATE)
    private String updateColumn;
    private String updateValue;

    // ORDER BY / LIMIT (SELECT)
    private String orderByColumn;
    private boolean orderByAsc = true;
    private int limit = -1;

    // IF [NOT] EXISTS
    private boolean ifExists;
    private boolean ifNotExists;

    // INDEX
    private String indexName;

    // RENAME
    private String newTableName;

    // aggregates
    private boolean isCount;

    /** Creates a parsed query with a command and a target table name. */
    public ParsedQuery(String command, String tableName) {
        this.command = command;
        this.tableName = tableName;
    }

    /** Creates a parsed query with only a command (no target table). */
    public ParsedQuery(String command) {
        this.command = command;
    }

    // ----------------------------------------------------------------- getters
    /** Returns the SQL command keyword (e.g. "SELECT", "INSERT"). */
    public String getCommand() {
        return this.command;
    }

    /** Returns the target table name, or null if not applicable. */
    public String getTableName() {
        return this.tableName;
    }

    /** Returns the list of column names used in SELECT or named INSERT, or null if not set. */
    public List<String> getColumns() {
        return this.columns;
    }

    /** Returns the column definitions for CREATE TABLE. */
    public List<Column> getColumnDefs() {
        return this.columnDefs;
    }

    /** Returns the list of value rows for INSERT. */
    public List<List<String>> getValues() {
        return this.values;
    }

    /** Returns the WHERE clause column name, or null if there is no WHERE clause. */
    public String getWhereColumn() {
        return this.whereColumn;
    }

    /** Returns the WHERE clause operator (e.g. "=", "!=", "IS_NULL"). */
    public String getWhereOperator() {
        return this.whereOperator;
    }

    /** Returns the WHERE clause comparison value, or null for IS NULL / IS NOT NULL. */
    public String getWhereValue() {
        return this.whereValue;
    }

    /** Returns the column to update in an UPDATE statement. */
    public String getUpdateColumn() {
        return this.updateColumn;
    }

    /** Returns the new value to assign in an UPDATE statement. */
    public String getUpdateValue() {
        return this.updateValue;
    }

    /** Returns the ORDER BY column name, or null if not set. */
    public String getOrderByColumn() {
        return this.orderByColumn;
    }

    /** Returns true if the ORDER BY direction is ascending. */
    public boolean isOrderByAsc() {
        return this.orderByAsc;
    }

    /** Returns the LIMIT value, or -1 if no LIMIT was specified. */
    public int getLimit() {
        return this.limit;
    }

    /** Returns true if the IF EXISTS clause was present. */
    public boolean isIfExists() {
        return this.ifExists;
    }

    /** Returns true if the IF NOT EXISTS clause was present. */
    public boolean isIfNotExists() {
        return this.ifNotExists;
    }

    /** Returns the index name for CREATE/DROP INDEX, or null if not applicable. */
    public String getIndexName() {
        return this.indexName;
    }

    /** Returns true if the SELECT is a COUNT(*) query. */
    public boolean isCount() {
        return this.isCount;
    }

    /** Returns the new table name for RENAME TABLE, or null if not applicable. */
    public String getNewTableName() {
        return this.newTableName;
    }

    // ----------------------------------------------------------------- setters
    /** Sets the SQL command keyword. */
    public void setCommand(String command) {
        this.command = command;
    }

    /** Sets the target table name. */
    public void setTableName(String tableName) {
        this.tableName = tableName;
    }

    /** Sets the column name list for SELECT or named INSERT. */
    public void setColumns(List<String> columns) {
        this.columns = columns;
    }

    /** Sets the column definitions for CREATE TABLE. */
    public void setColumnDefs(List<Column> columnDefs) {
        this.columnDefs = columnDefs;
    }

    /** Sets all INSERT value rows at once. */
    public void setValues(List<List<String>> values) {
        this.values = values;
    }

    /** Appends a single INSERT value row. */
    public void addRow(List<String> row) {
        this.values.add(row);
    }

    /** Sets the WHERE clause column name. */
    public void setWhereColumn(String whereColumn) {
        this.whereColumn = whereColumn;
    }

    /** Sets the WHERE clause operator. */
    public void setWhereOperator(String whereOperator) {
        this.whereOperator = whereOperator;
    }

    /** Sets the WHERE clause comparison value. */
    public void setWhereValue(String whereValue) {
        this.whereValue = whereValue;
    }

    /** Sets the column to update in an UPDATE statement. */
    public void setUpdateColumn(String updateColumn) {
        this.updateColumn = updateColumn;
    }

    /** Sets the new value for an UPDATE statement. */
    public void setUpdateValue(String updateValue) {
        this.updateValue = updateValue;
    }

    /** Sets the ORDER BY column name. */
    public void setOrderByColumn(String orderByColumn) {
        this.orderByColumn = orderByColumn;
    }

    /** Sets whether the ORDER BY direction is ascending. */
    public void setOrderByAsc(boolean orderByAsc) {
        this.orderByAsc = orderByAsc;
    }

    /** Sets the LIMIT value. Use -1 to indicate no limit. */
    public void setLimit(int limit) {
        this.limit = limit;
    }

    /** Sets whether the IF EXISTS clause was present. */
    public void setIfExists(boolean ifExists) {
        this.ifExists = ifExists;
    }

    /** Sets whether the IF NOT EXISTS clause was present. */
    public void setIfNotExists(boolean ifNotExists) {
        this.ifNotExists = ifNotExists;
    }

    /** Sets the index name for CREATE/DROP INDEX. */
    public void setIndexName(String indexName) {
        this.indexName = indexName;
    }

    /** Sets whether this SELECT is a COUNT(*) query. */
    public void setIsCount(boolean isCount) {
        this.isCount = isCount;
    }

    /** Sets the new table name for RENAME TABLE. */
    public void setNewTableName(String newTableName) {
        this.newTableName = newTableName;
    }
}
