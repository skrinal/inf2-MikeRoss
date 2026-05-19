package model.response;

/** A CommandResponse carrying a plain status message. */
public record MessageResponse(String message, String activeDbName) implements CommandResponse { }
