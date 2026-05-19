package model.row;

import interfaces.DataType;
import interfaces.DbElement;
import types.DataTypeRegistry;
import java.nio.charset.StandardCharsets;

public class Column implements DbElement {
    private final String name;
    private final DataType type;
    private final boolean nullable;
    private final boolean isPrimaryKey;

    /** Creates a column with the given name, type, and constraints. */
    public Column(String name, DataType type, boolean nullable, boolean isPrimaryKey) {
        this.name = name;
        this.type = type;
        this.nullable = nullable;
        this.isPrimaryKey = isPrimaryKey;
    }

    /** Returns true if the value is acceptable for this column (null-check + type check). */
    public boolean validate(Object val) {
        if (val == null) {
            return this.nullable;
        }
        if (val instanceof String s && s.equalsIgnoreCase("null")) {
            return this.nullable;
        }
        return this.type.validate(val);
    }

    /** Converts a raw string value to the column's typed value. Returns null for "null" literals. */
    public Object parse(String raw) {
        if (raw == null || raw.equalsIgnoreCase("null")) {
            return null;
        }
        return this.type.parse(raw);
    }

    /** Returns the column name. */
    public String getName() {
        return this.name;
    }

    /** Returns the column's data type. */
    public DataType getType() {
        return this.type;
    }

    /** Returns true if NULL is allowed in this column. */
    public boolean isNullable() {
        return this.nullable;
    }

    /** Returns true if this column is the primary key. */
    public boolean isPrimaryKey() {
        return this.isPrimaryKey;
    }

    /**
     * Rebuilds a Column from a string produced by serialize().
     * Format: "name:TYPENAME:nullable:isPrimaryKey"
     */
    public static Column fromString(String serialized) {
        String[] parts = serialized.split(":");
        String colName = parts[0];
        String typeName = parts[1];
        boolean colNullable = Boolean.parseBoolean(parts[2]);
        boolean colIsPrimaryKey = Boolean.parseBoolean(parts[3]);
        return new Column(colName, DataTypeRegistry.fromTypeName(typeName), colNullable, colIsPrimaryKey);
    }

    /** Serializes this column to "name:TYPENAME:nullable:isPrimaryKey" bytes for .tbl persistence. */
    @Override
    public byte[] serialize() {
        String s = this.name + ":" + this.type.typeName() + ":" + this.nullable + ":" + this.isPrimaryKey;
        return s.getBytes(StandardCharsets.UTF_8);
    }
}
