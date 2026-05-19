package storage;

import model.row.Column;
import model.row.Index;
import model.row.MutableRow;
import model.row.Row;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

/** In-memory storage for a named table: holds rows, enforces schema constraints, and manages indexes. */
public class Table<T extends Row> {
    private String name;
    private final List<Column> scheme;
    private final List<T> rows;
    private final Map<String, Index> indexes;

    /** Creates an empty table with the given name and column schema. */
    public Table(String name, List<Column> scheme) {
        this.name = name;
        this.scheme = scheme;
        this.rows = new ArrayList<>();
        this.indexes = new HashMap<>();
    }

    /** Validates and inserts a row, updating all active indexes. Throws if validation or PK check fails. */
    public void insert(T row) {
        for (Column col : this.scheme) {
            Object val = row.getValue(col.getName());
            if (!col.validate(val)) {
                throw new IllegalArgumentException("Invalid value '" + val + "' for column '" + col.getName()
                        + "' (expected " + col.getType().typeName() + (col.isNullable() ? " or NULL" : ", NOT NULL") + ")");
            }
        }
        for (Column col : this.scheme) {
            if (col.isPrimaryKey()) {
                Object pkVal = row.getValue(col.getName());
                boolean duplicate = this.rows.stream()
                        .anyMatch(r -> Objects.equals(r.getValue(col.getName()), pkVal));
                if (duplicate) {
                    throw new IllegalArgumentException("Duplicate primary key '" + pkVal + "' in column '" + col.getName() + "'.");
                }
            }
        }
        this.rows.add(row);
        // update all indexes with the new row
        for (Index index : this.indexes.values()) {
            index.add(row);
        }
    }

    /** Returns all rows matching the given predicate. */
    public List<T> selectWhere(Predicate<T> predicate) {
        return this.rows.stream().filter(predicate).toList();
    }

    /** Returns an unmodifiable view of all rows. */
    public List<T> selectAll() {
        return Collections.unmodifiableList(this.rows);
    }

    /** Deletes all rows matching the predicate and removes them from indexes. Returns the number deleted. */
    public int deleteWhere(Predicate<T> predicate) {
        // collect matching rows first so we can remove them from indexes
        List<T> toDelete = this.rows.stream().filter(predicate).toList();
        for (T row : toDelete) {
            for (Index index : this.indexes.values()) {
                index.remove(row);
            }
        }
        this.rows.removeAll(toDelete);
        return toDelete.size();
    }

    /** Updates a single column on all matching rows, keeping indexes consistent. Returns the number updated. */
    public int updateWhere(Predicate<T> predicate, String col, Object value) {
        List<T> matches = this.rows.stream().filter(predicate).toList();
        for (T row : matches) {
            if (row instanceof MutableRow mutable) {
                // remove old value from indexes, then update, then re-add
                for (Index index : this.indexes.values()) {
                    index.remove(row);
                }
                mutable.setValue(col, value);
                for (Index index : this.indexes.values()) {
                    index.add(row);
                }
            }
        }
        return matches.size();
    }

    /** Removes all rows and clears all indexes. Returns the number of rows removed. */
    public int truncate() {
        int count = this.rows.size();
        this.rows.clear();
        for (Index index : this.indexes.values()) {
            index.rebuild(List.of());
        }
        return count;
    }

    /** Returns an unmodifiable view of the column schema. */
    public List<Column> getScheme() {
        return Collections.unmodifiableList(this.scheme);
    }

    /** Adds a row directly, bypassing validation. Used only by persistence layer on load. */
    void insertRaw(T row) {
        this.rows.add(row);
    }

    /** Returns the table name. */
    public String getName() {
        return this.name;
    }

    /** Renames the table in memory. Caller is responsible for renaming the file on disk. */
    public void setName(String name) {
        this.name = name;
    }

    // ----------------------------------------------------------------- index management

    /** Creates a hash index on the given column and populates it from existing rows. */
    public void createIndex(String indexName, String columnName) {
        boolean columnExists = false;
        for (Column col : this.scheme) {
            if (col.getName().equalsIgnoreCase(columnName)) {
                columnExists = true;
                break;
            }
        }
        if (!columnExists) {
            throw new IllegalArgumentException("Column not found: " + columnName);
        }
        if (this.indexes.containsKey(indexName)) {
            throw new IllegalArgumentException("Index already exists: " + indexName);
        }
        Index index = new Index(columnName);
        index.rebuild(this.rows);
        this.indexes.put(indexName, index);
    }

    /** Drops an index by name. Throws if the index does not exist. */
    public void dropIndex(String indexName) {
        if (this.indexes.remove(indexName) == null) {
            throw new IllegalArgumentException("Index not found: " + indexName);
        }
    }

    /** Returns true if an index exists on the given column. Used to decide whether to skip a full scan. */
    public boolean hasIndexOnColumn(String columnName) {
        for (Index index : this.indexes.values()) {
            if (index.getColumnName().equalsIgnoreCase(columnName)) {
                return true;
            }
        }
        return false;
    }

    /** Returns the first index on the given column, or null if none exists. */
    public Index getIndexForColumn(String columnName) {
        for (Index index : this.indexes.values()) {
            if (index.getColumnName().equalsIgnoreCase(columnName)) {
                return index;
            }
        }
        return null;
    }

    /** Returns a map of index name to column name, used by SHOW INDEXES. */
    public Map<String, String> getIndexDetails() {
        Map<String, String> details = new HashMap<>();
        for (String indexName : this.indexes.keySet()) {
            details.put(indexName, this.indexes.get(indexName).getColumnName());
        }
        return details;
    }
}
