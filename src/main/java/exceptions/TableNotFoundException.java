package exceptions;

/** Thrown when a referenced table does not exist in the active database. */
public class TableNotFoundException extends RuntimeException {
    /** Creates the exception with the given detail message. */
    public TableNotFoundException(String message) {
        super(message);
    }
}
