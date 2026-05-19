package types;

import interfaces.DataType;

/**
 * Maps a serialized type name back to a DataType instance.
 * Used by persistence when rebuilding Column objects from .tbl files.
 */
public class DataTypeRegistry {

    /** Reconstructs the correct DataType instance from a serialized type name (e.g. "INT", "VARCHAR(50)"). */
    public static DataType fromTypeName(String typeName) {
        return switch (typeName.trim().toUpperCase()) {
            case "INT", "INTEGER" -> new IntegerType();
            case "BOOLEAN", "BOOL" -> new BooleanType();
            case "FLOAT", "DOUBLE", "DECIMAL" -> new DoubleType();
            default -> {
                if (typeName.startsWith("VARCHAR(")) {
                    int n = Integer.parseInt(typeName.substring(8, typeName.length() - 1));
                    yield new StringType(n);
                }
                yield new StringType(255);
            }
        };
    }
}
