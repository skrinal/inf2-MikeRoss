package model.result;

/** Sealed result type returned by QueryEngine — either tabular data or a row-count update message. */
public sealed interface QueryResult permits TableResult, UpdateResult { }
