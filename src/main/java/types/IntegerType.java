package types;

import interfaces.DataType;

/** DataType implementation for SQL INT / INTEGER columns. Stores values as Java Integer. */
public class IntegerType implements DataType {

    @Override
    public boolean validate(Object val) {
        if (val instanceof Integer) {
            return true;
        }
        if (val instanceof String s) {
            try {
                Integer.parseInt(s.trim());
                return true;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return false;
    }

    @Override
    public Object parse(String raw) {
        return Integer.parseInt(raw.trim());
    }

    @Override
    public String typeName() {
        return "INT";
    }
}
