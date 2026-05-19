package model.response;

import model.result.TableResult;

/** A CommandResponse carrying tabular query results. */
public record TableResponse(TableResult result, String activeDbName) implements CommandResponse { }
