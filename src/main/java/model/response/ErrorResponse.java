package model.response;

/** A CommandResponse carrying an error message. */
public record ErrorResponse(String message, String activeDbName) implements CommandResponse { }
