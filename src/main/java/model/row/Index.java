package model.row;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Index {
    private final String columnName;
    private final Map<Object, List<Row>> indexMap;

    /** Creates an empty hash index on the given column. */
    public Index(String columnName) {
        this.columnName = columnName;
        this.indexMap = new HashMap<>();
    }

    /** Returns all rows whose indexed column value equals the given key, or an empty list. */
    public List<Row> lookUp(Object value) {
        return this.indexMap.getOrDefault(value, Collections.emptyList());
    }

    /** Clears and rebuilds the index from scratch using the provided rows. */
    public void rebuild(List<? extends Row> rows) {
        this.indexMap.clear();
        for (Row row : rows) {
            this.add(row);
        }
    }

    /** Adds a single row to the index. */
    public void add(Row row) {
        Object key = row.getValue(this.columnName);
        this.indexMap.computeIfAbsent(key, k -> new ArrayList<>()).add(row);
    }

    /** Removes a single row from the index. */
    public void remove(Row row) {
        Object key = row.getValue(this.columnName);
        List<Row> bucket = this.indexMap.get(key);
        if (bucket != null) {
            bucket.remove(row);
        }
    }

    /** Returns the name of the column this index is built on. */
    public String getColumnName() {
        return this.columnName;
    }
}
