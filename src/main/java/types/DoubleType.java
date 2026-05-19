package types;

import interfaces.DataType;

/** DataType implementation for SQL FLOAT / DOUBLE / DECIMAL columns. Stores values as Java Double. */
public class DoubleType implements DataType {

    @Override
    public boolean validate(Object val) {
        if (val instanceof Double) {
            return true;
        }
        if (val instanceof Integer) {
            return true;
        }
        if (val instanceof String s) {
            try {
                Double.parseDouble(s.trim());
                return true;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return false;
    }

    @Override
    public Object parse(String raw) {
        return Double.parseDouble(raw.trim());
    }

    @Override
    public String typeName() {
        return "FLOAT";
    }
}
