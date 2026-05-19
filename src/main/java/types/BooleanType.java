package types;

import interfaces.DataType;

/** DataType implementation for SQL BOOLEAN / BOOL columns. Accepts true/false and 1/0 strings. */
public class BooleanType implements DataType {

    @Override
    public boolean validate(Object val) {
        if (val instanceof Boolean) {
            return true;
        }
        if (val instanceof String s) {
            String lower = s.trim().toLowerCase();
            return lower.equals("true") || lower.equals("false")
                    || lower.equals("1") || lower.equals("0");
        }
        return false;
    }

    @Override
    public Object parse(String raw) {
        String s = raw.trim().toLowerCase();
        return s.equals("true") || s.equals("1");
    }

    @Override
    public String typeName() {
        return "BOOLEAN";
    }
}
