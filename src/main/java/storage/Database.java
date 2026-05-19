package storage;

import exceptions.TableNotFoundException;
import model.row.Column;
import model.row.MutableRow;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Database {
    private final Map<String, Table<MutableRow>> tables;
    private final String dbName;

    /** Creates an empty in-memory database with the given name. */
    public Database(String dbName) {
        this.dbName = dbName;
        this.tables = new HashMap<>();
    }

    /** Creates a new empty table. Table names are stored in lowercase. */
    public void createTable(String name, List<Column> scheme) {
        this.tables.put(name.toLowerCase(), new Table<>(name, scheme));
    }

    /** Returns the table by name. Throws TableNotFoundException if it does not exist. */
    public Table<MutableRow> getTable(String name) throws TableNotFoundException {
        Table<MutableRow> table = this.tables.get(name.toLowerCase());
        if (table == null) {
            String available = this.tables.isEmpty()
                    ? "no tables exist yet"
                    : "available tables: " + String.join(", ", this.tables.keySet());
            throw new TableNotFoundException("Table not found: '" + name + "' (" + available + ")");
        }
        return table;
    }

    /** Removes the table from the database. Throws TableNotFoundException if it does not exist. */
    public void dropTable(String name) throws TableNotFoundException {
        if (this.tables.remove(name.toLowerCase()) == null) {
            throw new TableNotFoundException("Table not found: " + name);
        }
    }

    /** Renames a table in memory. Caller is responsible for renaming files on disk. */
    public void renameTable(String oldName, String newName) throws TableNotFoundException {
        Table<MutableRow> table = this.getTable(oldName);
        this.tables.remove(oldName.toLowerCase());
        table.setName(newName.toLowerCase());
        this.tables.put(newName.toLowerCase(), table);
    }

    /** Returns the names of all tables in this database. */
    public List<String> getTableNames() {
        return new ArrayList<>(this.tables.keySet());
    }

    /** Adds (or replaces) a table that was loaded from disk. */
    public void loadTable(Table<MutableRow> table) {
        this.tables.put(table.getName().toLowerCase(), table);
    }

    /** Returns the database name. */
    public String getDbName() {
        return this.dbName;
    }
}
