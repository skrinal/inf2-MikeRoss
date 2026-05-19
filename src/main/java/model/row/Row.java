package model.row;

import interfaces.DbElement;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;

/** Base class for all row types; holds column values keyed by column name and a unique row ID. */
public abstract class Row implements DbElement {
    private final Map<String, Object> values;
    private final UUID rowId;

    protected Row(Map<String, Object> values, UUID rowId) {
        this.values = values;
        this.rowId = rowId;
    }

    /** Returns the typed value for the given column name, or null if the column is not present. */
    public Object getValue(String col) {
        return this.values.get(col);
    }

    protected void putValue(String col, Object value) {
        this.values.put(col, value);
    }

    /** Returns an unmodifiable view of all column values in this row. */
    public Map<String, Object> toMap() {
        return Collections.unmodifiableMap(this.values);
    }

    /** Returns the unique identifier assigned to this row. */
    public UUID getRowId() {
        return this.rowId;
    }

    @Override
    public byte[] serialize() {
        StringBuilder sb = new StringBuilder(this.rowId.toString());
        this.values.forEach((k, v) ->
                sb.append(",").append(k).append("=").append(v == null ? "NULL" : v));
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }
}
