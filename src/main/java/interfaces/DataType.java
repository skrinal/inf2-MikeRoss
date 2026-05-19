package interfaces;

/** Contract for a column data type: validation, parsing, and a canonical name for persistence. */
public interface DataType {
    /** Returns true if the given value is acceptable for this type. */
    boolean validate(Object val);
    /** Converts a raw string from SQL input into the typed Java value. */
    Object parse(String raw);
    /** Returns the canonical type name used in .tbl files and DESCRIBE output (e.g. "INT", "VARCHAR(255)"). */
    String typeName();
}
