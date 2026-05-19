package types;

import interfaces.DataType;

/** DataType implementation for SQL VARCHAR(n) / TEXT columns. Enforces a maximum character length. */
public class StringType implements DataType {
    private final int maxLength;

    /** Creates a StringType that rejects values longer than maxLength characters. */
    public StringType(int maxLength) {
        this.maxLength = maxLength;
    }

    @Override
    public boolean validate(Object val) {
        return val.toString().length() <= this.maxLength;
    }

    @Override
    public Object parse(String raw) {
        String s = raw.trim();
        if (s.startsWith("'") && s.endsWith("'")) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    @Override
    public String typeName() {
        return "VARCHAR(" + this.maxLength + ")";
    }
}
