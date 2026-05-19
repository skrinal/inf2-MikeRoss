package model.result;

/** A QueryResult carrying the number of affected rows and a status message. */
public record UpdateResult(int affectedRows, String message) implements QueryResult { }
