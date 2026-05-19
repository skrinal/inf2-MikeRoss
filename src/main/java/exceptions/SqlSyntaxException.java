package exceptions;

/** Thrown when the SQL input does not match expected syntax. */
public class SqlSyntaxException extends RuntimeException {
    /** Creates an exception that prepends "Syntax error -- Usage: " to the given usage hint. */
    public SqlSyntaxException(String usage) {
        super("Syntax error — Usage: " + usage);
    }

    private SqlSyntaxException(String message, boolean ignored) {
        super(message);
    }

    /** Use for free-form error messages that are not usage hints. */
    public static SqlSyntaxException of(String message) {
        return new SqlSyntaxException(message, false);
    }
}
