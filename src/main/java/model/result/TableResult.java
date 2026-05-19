package model.result;

import java.util.List;

/** A QueryResult carrying tabular data — column headers and rows. */
public record TableResult(List<String> columns, List<List<Object>> rows) implements QueryResult { }
