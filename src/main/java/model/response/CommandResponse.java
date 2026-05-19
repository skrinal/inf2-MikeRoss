package model.response;

import model.result.TableResult;

/** Sealed response type returned by DatabaseManager — table data, plain message, or error. */
public sealed interface CommandResponse permits TableResponse, MessageResponse, ErrorResponse {

    /** The name of the active database at the time of the response. */
    String activeDbName();

    /** Creates a TableResponse wrapping tabular query results. */
    static TableResponse table(TableResult result, String activeDb) {
        return new TableResponse(result, activeDb);
    }

    /** Creates a MessageResponse wrapping a plain status message. */
    static MessageResponse message(String message, String activeDb) {
        return new MessageResponse(message, activeDb);
    }

    /** Creates an ErrorResponse wrapping an error message. */
    static ErrorResponse error(String error, String activeDb) {
        return new ErrorResponse(error, activeDb);
    }
}
