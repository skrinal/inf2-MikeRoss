package engine;

import exceptions.TableNotFoundException;
import model.row.Column;
import model.row.MutableRow;
import model.result.QueryResult;
import model.row.Row;
import model.result.TableResult;
import model.result.UpdateResult;
import storage.Database;
import storage.Table;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** Executes parsed SQL statements against a single in-memory Database. */
public class QueryEngine {
    private final Database db;
    private final SqlParser parser;

    /** Creates a query engine bound to the given database and parser. */
    public QueryEngine(Database db, SqlParser parser) {
        this.db = db;
        this.parser = parser;
    }

    /** Parses and executes a SQL string against the active database. Returns a QueryResult. */
    public QueryResult execute(String sql) {
        ParsedQuery query = this.parser.parse(sql);
        return switch (query.getCommand()) {
            case "SELECT"       -> this.executeSelect(query);
            case "INSERT"       -> this.executeInsert(query);
            case "DELETE"       -> this.executeDelete(query);
            case "UPDATE"       -> this.executeUpdate(query);
            case "CREATE"       -> this.executeCreate(query);
            case "DROP"         -> this.executeDrop(query);
            case "CREATE_INDEX" -> this.executeCreateIndex(query);
            case "DROP_INDEX"   -> this.executeDropIndex(query);
            case "DESCRIBE"     -> this.executeDescribe(query);
            case "TRUNCATE"     -> this.executeTruncate(query);
            default -> throw new IllegalArgumentException("Unknown command: " + query.getCommand());
        };
    }

    private QueryResult executeCreate(ParsedQuery query) {
        String tableName = query.getTableName().toLowerCase();
        List<Column> cols = query.getColumnDefs();
        if (cols.isEmpty()) {
            throw new IllegalArgumentException("CREATE TABLE requires at least one column.");
        }

        if (query.isIfNotExists()) {
            try {
                this.db.getTable(tableName);
                return new UpdateResult(0, "Table '" + tableName + "' already exists (skipped).");
            } catch (TableNotFoundException ignored) { }
        }

        this.db.createTable(tableName, cols);
        return new UpdateResult(0, "Table '" + tableName + "' created.");
    }

    private QueryResult executeDrop(ParsedQuery query) {
        try {
            this.db.dropTable(query.getTableName());
            return new UpdateResult(0, "Table '" + query.getTableName() + "' dropped.");
        } catch (TableNotFoundException e) {
            if (query.isIfExists()) {
                return new UpdateResult(0, "Table '" + query.getTableName() + "' does not exist (skipped).");
            }
            throw e;
        }
    }

    private QueryResult executeInsert(ParsedQuery query) {
        Table<MutableRow> table = this.db.getTable(query.getTableName());
        List<Column> scheme = table.getScheme();

        boolean isNamed = query.getColumns() != null && !query.getColumns().isEmpty();

        List<String> insertColNames;
        if (isNamed) {
            insertColNames = query.getColumns();
        } else {
            insertColNames = scheme.stream().map(Column::getName).toList();
        }

        int rowsInserted = 0;
        for (List<String> rawValues : query.getValues()) {
            if (rawValues.size() != insertColNames.size()) {
                throw new IllegalArgumentException("Column/value count mismatch in record " + (rowsInserted + 1)
                        + ": expected " + insertColNames.size() + ", got " + rawValues.size() + ".");
            }

            Map<String, Object> data = new HashMap<>();

            if (isNamed) {
                for (Column col : scheme) {
                    data.put(col.getName(), null);
                }
            }

            for (int i = 0; i < insertColNames.size(); i++) {
                String colName = insertColNames.get(i);
                Column col = null;
                for (Column c : scheme) {
                    if (c.getName().equalsIgnoreCase(colName)) {
                        col = c;
                        break;
                    }
                }
                if (col == null) {
                    String available = scheme.stream().map(Column::getName).toList().toString();
                    throw new IllegalArgumentException("Unknown column: '" + colName + "' — available columns: " + available);
                }
                data.put(col.getName(), col.parse(rawValues.get(i)));
            }

            table.insert(new MutableRow(data, UUID.randomUUID()));
            rowsInserted++;
        }

        return new UpdateResult(rowsInserted, rowsInserted + " row(s) inserted.");
    }

    private QueryResult executeSelect(ParsedQuery query) {
        Table<MutableRow> table = this.db.getTable(query.getTableName());

        List<? extends Row> rows;

        if (query.getWhereColumn() != null
                && query.getWhereOperator().equals("=")
                && table.hasIndexOnColumn(query.getWhereColumn())) {

            Column indexedCol = null;
            for (Column col : table.getScheme()) {
                if (col.getName().equalsIgnoreCase(query.getWhereColumn())) {
                    indexedCol = col;
                    break;
                }
            }
            Object parsedValue = (indexedCol != null) ? indexedCol.parse(query.getWhereValue()) : query.getWhereValue();
            rows = table.getIndexForColumn(query.getWhereColumn()).lookUp(parsedValue);

        } else {
            Predicate<MutableRow> predicate = this.buildPredicate(query);
            rows = predicate != null
                    ? table.selectWhere(predicate)
                    : new ArrayList<>(table.selectAll());
        }

        if (query.isCount()) {
            return new TableResult(List.of("COUNT(*)"), List.of(List.of((Object)rows.size())));
        }

        List<String> columns = (query.getColumns() != null && query.getColumns().contains("*"))
                ? table.getScheme().stream().map(Column::getName).toList()
                : query.getColumns();

        if (query.getOrderByColumn() != null) {
            String orderCol = query.getOrderByColumn();
            boolean asc = query.isOrderByAsc();
            List<Row> sorted = new ArrayList<>(rows);
            sorted.sort((a, b) -> {
                int cmp = this.compareValues(a.getValue(orderCol), b.getValue(orderCol));
                return asc ? cmp : -cmp;
            });
            rows = sorted;
        }

        if (query.getLimit() > 0) {
            rows = rows.stream().limit(query.getLimit()).toList();
        }

        List<List<Object>> data = rows.stream()
                .map(row -> columns.stream().map(row::getValue).toList())
                .toList();

        return new TableResult(columns, data);
    }

    private QueryResult executeUpdate(ParsedQuery query) {
        Table<MutableRow> table = this.db.getTable(query.getTableName());

        List<String> colNames = table.getScheme().stream().map(Column::getName).toList();
        Column targetCol = table.getScheme().stream()
                .filter(c -> c.getName().equalsIgnoreCase(query.getUpdateColumn()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Column not found: '" + query.getUpdateColumn()
                        + "' — available columns: " + colNames));

        Object newValue = targetCol.parse(query.getUpdateValue());
        Predicate<MutableRow> predicate = this.buildPredicate(query);

        int affected = predicate != null
                ? table.updateWhere(predicate, targetCol.getName(), newValue)
                : table.updateWhere(r -> true, targetCol.getName(), newValue);

        return new UpdateResult(affected, affected + " row(s) updated.");
    }

    private QueryResult executeDelete(ParsedQuery query) {
        Table<MutableRow> table = this.db.getTable(query.getTableName());
        Predicate<MutableRow> predicate = this.buildPredicate(query);

        int affected = predicate != null
                ? table.deleteWhere(predicate)
                : table.deleteWhere(r -> true);

        return new UpdateResult(affected, affected + " row(s) deleted.");
    }

    private QueryResult executeDescribe(ParsedQuery query) {
        Table<MutableRow> table = this.db.getTable(query.getTableName());
        List<String> headers = List.of("Column", "Type", "Nullable", "Primary Key");
        List<List<Object>> descRows = new ArrayList<>();
        for (Column col : table.getScheme()) {
            descRows.add(List.of(
                    col.getName(),
                    col.getType().typeName(),
                    col.isNullable() ? "YES" : "NO",
                    col.isPrimaryKey() ? "YES" : "NO"
            ));
        }
        return new TableResult(headers, descRows);
    }

    private QueryResult executeTruncate(ParsedQuery query) {
        Table<MutableRow> table = this.db.getTable(query.getTableName());
        int deleted = table.truncate();
        return new UpdateResult(deleted, "Table '" + query.getTableName() + "' truncated (" + deleted + " row(s) removed).");
    }

    private QueryResult executeCreateIndex(ParsedQuery query) {
        Table<MutableRow> table = this.db.getTable(query.getTableName());
        table.createIndex(query.getIndexName(), query.getWhereColumn());
        return new UpdateResult(0, "Index '" + query.getIndexName() + "' created on column '" + query.getWhereColumn() + "'.");
    }

    private QueryResult executeDropIndex(ParsedQuery query) {
        Table<MutableRow> table = this.db.getTable(query.getTableName());
        table.dropIndex(query.getIndexName());
        return new UpdateResult(0, "Index '" + query.getIndexName() + "' dropped.");
    }


    private Predicate<MutableRow> buildPredicate(ParsedQuery query) {
        if (query.getWhereColumn() == null) {
            return null;
        }
        String col = query.getWhereColumn();
        String op  = query.getWhereOperator();

        if (op.equals("IS_NULL")) {
            return row -> row.getValue(col) == null;
        }
        if (op.equals("IS_NOT_NULL")) {
            return row -> row.getValue(col) != null;
        }

        String val = query.getWhereValue();
        return row -> this.compare(row.getValue(col), val, op);
    }

    private boolean compare(Object rowVal, String rawVal, String op) {
        if (rowVal == null) {
            return op.equals("!=") && rawVal != null;
        }
        int cmp;
        try {
            if (rowVal instanceof Integer rv) {
                cmp = rv.compareTo(Integer.parseInt(rawVal.trim()));
            } else if (rowVal instanceof Double rv) {
                cmp = rv.compareTo(Double.parseDouble(rawVal.trim()));
            } else if (rowVal instanceof Boolean rv) {
                cmp = rv.compareTo(Boolean.parseBoolean(rawVal.trim()));
            } else {
                cmp = rowVal.toString().compareTo(rawVal);
            }
        } catch (NumberFormatException e) {
            cmp = rowVal.toString().compareTo(rawVal);
        }
        return switch (op) {
            case "="  -> cmp == 0;
            case "!=" -> cmp != 0;
            case "<"  -> cmp < 0;
            case ">"  -> cmp > 0;
            case "<=" -> cmp <= 0;
            case ">=" -> cmp >= 0;
            default   -> false;
        };
    }

    /** Null-safe typed comparator used for ORDER BY. */
    private int compareValues(Object a, Object b) {
        if (a == null && b == null) {
            return 0;
        }
        if (a == null) {
            return -1;
        }
        if (b == null) {
            return 1;
        }
        if (a instanceof Integer ia && b instanceof Integer ib) {
            return ia.compareTo(ib);
        }
        if (a instanceof Double da && b instanceof Double dbl) {
            return da.compareTo(dbl);
        }
        if (a instanceof Integer ia && b instanceof Double dbl) {
            return Double.compare(ia, dbl);
        }
        if (a instanceof Double da && b instanceof Integer ib) {
            return Double.compare(da, ib);
        }
        if (a instanceof Boolean ba && b instanceof Boolean bb) {
            return ba.compareTo(bb);
        }
        return a.toString().compareTo(b.toString());
    }
}
