package engine;

import exceptions.SqlSyntaxException;
import interfaces.DataType;
import model.row.Column;
import types.BooleanType;
import types.DoubleType;
import types.IntegerType;
import types.StringType;

import java.util.ArrayList;
import java.util.List;

/** Tokenizes raw SQL strings and produces ParsedQuery objects for execution. */
public class SqlParser {

    /** Tokenizes and parses a SQL string into a ParsedQuery. Throws on unknown commands or syntax errors. */
    public ParsedQuery parse(String sql) {
        List<Token> tokens = this.tokenize(sql);
        if (tokens.isEmpty()) {
            throw SqlSyntaxException.of("Empty query.");
        }

        String command = tokens.getFirst().value();

        return switch (command) {
            case "SELECT"           -> this.parseSelect(tokens);
            case "INSERT"           -> this.parseInsert(tokens);
            case "DELETE"           -> this.parseDelete(tokens);
            case "UPDATE"           -> this.parseUpdate(tokens);
            case "CREATE"           -> this.parseCreate(tokens);
            case "DROP"             -> this.parseDrop(tokens);
            case "USE"              -> this.parseUse(tokens);
            case "SHOW"             -> this.parseShow(tokens);
            case "DESCRIBE", "DESC" -> this.parseDescribe(tokens);
            case "TRUNCATE"         -> this.parseTruncate(tokens);
            case "RENAME"           -> this.parseRename(tokens);
            case "HELP"             -> new ParsedQuery("HELP");
            case "BEGIN"            -> new ParsedQuery("BEGIN");
            case "COMMIT"           -> new ParsedQuery("COMMIT");
            case "ROLLBACK"         -> new ParsedQuery("ROLLBACK");
            default -> {
                String hint = this.suggest(command, new String[]{
                    "SELECT", "INSERT", "UPDATE", "DELETE", "CREATE", "DROP",
                    "USE", "SHOW", "DESCRIBE", "TRUNCATE", "RENAME", "HELP",
                    "BEGIN", "COMMIT", "ROLLBACK"
                });
                String msg = "Unknown SQL command: " + command;
                if (hint != null) {
                    msg += " — did you mean " + hint + "?";
                }
                throw SqlSyntaxException.of(msg);
            }
        };
    }

    private String suggest(String input, String[] known) {
        String best = null;
        int bestDist = Integer.MAX_VALUE;
        for (String k : known) {
            int d = this.editDistance(input.toUpperCase(), k);
            if (d < bestDist) {
                bestDist = d;
                best = k;
            }
        }
        return bestDist <= 3 ? best : null;
    }

    private int editDistance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            int[] curr = new int[b.length() + 1];
            curr[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                curr[j] = a.charAt(i - 1) == b.charAt(j - 1)
                        ? prev[j - 1]
                        : 1 + Math.min(prev[j - 1], Math.min(prev[j], curr[j - 1]));
            }
            prev = curr;
        }
        return prev[b.length()];
    }

    // ------------------------------------------------------------------ SHOW
    private ParsedQuery parseShow(List<Token> tokens) {
        if (tokens.size() >= 2) {
            String next = tokens.get(1).value().toUpperCase();
            if (next.equals("TABLES")) {
                return new ParsedQuery("SHOW_TABLES");
            }
            if (next.equals("DATABASES")) {
                return new ParsedQuery("SHOW_DATABASES");
            }
            if (next.equals("INDEXES") || next.equals("INDEX")) {
                if (tokens.size() < 4) {
                    throw new SqlSyntaxException("SHOW INDEXES FROM table_name");
                }
                String tableName = tokens.get(3).value();
                return new ParsedQuery("SHOW_INDEXES", tableName);
            }
            if (next.equals("CREATE")) {
                if (tokens.size() < 4) {
                    throw new SqlSyntaxException("SHOW CREATE TABLE table_name");
                }
                String tableName = tokens.get(3).value();
                return new ParsedQuery("SHOW_CREATE_TABLE", tableName);
            }
        }
        return new ParsedQuery("SHOW_TABLES");
    }

    // ------------------------------------------------------------------- USE
    private ParsedQuery parseUse(List<Token> tokens) {
        if (tokens.size() < 2) {
            throw new SqlSyntaxException("USE database_name");
        }
        return new ParsedQuery("USE", tokens.get(1).value());
    }

    // ------------------------------------------------------------------- DROP
    private ParsedQuery parseDrop(List<Token> tokens) {
        if (tokens.size() < 3) {
            throw new SqlSyntaxException("DROP TABLE [IF EXISTS] name  OR  DROP DATABASE [IF EXISTS] name");
        }

        if (tokens.get(1).value().equalsIgnoreCase("INDEX")) {
            if (tokens.size() < 5) {
                throw new SqlSyntaxException("DROP INDEX index_name ON table_name");
            }
            String indexName = tokens.get(2).value();
            String tableName = tokens.get(4).value();
            ParsedQuery query = new ParsedQuery("DROP_INDEX", tableName);
            query.setIndexName(indexName);
            return query;
        }

        boolean isDatabase = tokens.get(1).value().equalsIgnoreCase("DATABASE");

        boolean ifExists = false;
        int nameIdx = 2;
        if (tokens.size() > 4
                && tokens.get(2).value().equalsIgnoreCase("IF")
                && tokens.get(3).value().equalsIgnoreCase("EXISTS")) {
            ifExists = true;
            nameIdx = 4;
        }

        ParsedQuery query = isDatabase
                ? new ParsedQuery("DROP_DATABASE", tokens.get(nameIdx).value())
                : new ParsedQuery("DROP", tokens.get(nameIdx).value());
        query.setIfExists(ifExists);
        return query;
    }

    // ----------------------------------------------------------------- CREATE
    private ParsedQuery parseCreate(List<Token> tokens) {
        if (tokens.size() < 3) {
            throw new SqlSyntaxException("CREATE TABLE [IF NOT EXISTS] name (…)  OR  CREATE DATABASE [IF NOT EXISTS] name");
        }

        if (tokens.get(1).value().equalsIgnoreCase("INDEX")) {
            if (tokens.size() < 7) {
                throw new SqlSyntaxException("CREATE INDEX index_name ON table_name (column_name)");
            }
            String indexName = tokens.get(2).value();
            String tableName = tokens.get(4).value();
            String columnName = tokens.get(6).value();
            ParsedQuery query = new ParsedQuery("CREATE_INDEX", tableName);
            query.setIndexName(indexName);
            query.setWhereColumn(columnName);
            return query;
        }

        boolean isDatabase = tokens.get(1).value().equalsIgnoreCase("DATABASE");

        boolean ifNotExists = false;
        int nameIdx = 2;
        if (tokens.size() > 5
                && tokens.get(2).value().equalsIgnoreCase("IF")
                && tokens.get(3).value().equalsIgnoreCase("NOT")
                && tokens.get(4).value().equalsIgnoreCase("EXISTS")) {
            ifNotExists = true;
            nameIdx = 5;
        }

        String name = tokens.get(nameIdx).value();

        if (isDatabase) {
            ParsedQuery q = new ParsedQuery("CREATE_DATABASE", name);
            q.setIfNotExists(ifNotExists);
            return q;
        }

        ParsedQuery query = new ParsedQuery("CREATE", name);
        query.setIfNotExists(ifNotExists);
        query.setColumnDefs(this.parseColumnDefs(tokens));
        return query;
    }

    private List<Column> parseColumnDefs(List<Token> tokens) {
        List<List<Token>> groups = new ArrayList<>();
        List<Token> current = new ArrayList<>();
        int depth = 0;

        for (Token t : tokens) {
            if (t.type() == Token.Type.LPAREN) {
                depth++;
            } else if (t.type() == Token.Type.RPAREN) {
                depth--;
                if (depth == 0) {
                    if (!current.isEmpty()) {
                        groups.add(new ArrayList<>(current));
                    }
                    break;
                }
            } else if (t.type() == Token.Type.COMMA && depth == 1) {
                groups.add(new ArrayList<>(current));
                current = new ArrayList<>();
            } else if (depth >= 1) {
                current.add(t);
            }
        }

        List<Column> cols = new ArrayList<>();
        for (List<Token> group : groups) {
            cols.add(this.buildColumn(group));
        }
        return cols;
    }

    private Column buildColumn(List<Token> tokens) {
        if (tokens.size() < 2) {
            throw new SqlSyntaxException("Column definition must have at least a name and a type.");
        }

        String name = tokens.get(0).value().toLowerCase();
        String typeStr = tokens.get(1).value().toUpperCase();

        int nextIdx = 2;
        DataType dataType = switch (typeStr) {
            case "INT", "INTEGER"             -> new IntegerType();
            case "BOOLEAN", "BOOL"            -> new BooleanType();
            case "FLOAT", "DOUBLE", "DECIMAL" -> new DoubleType();
            case "VARCHAR", "TEXT" -> {
                int maxLen = 255;
                if (nextIdx < tokens.size() && tokens.get(nextIdx).type() == Token.Type.VALUE) {
                    maxLen = Integer.parseInt(tokens.get(nextIdx).value());
                    nextIdx++;
                }
                yield new StringType(maxLen);
            }
            default -> new StringType(255);
        };
        final int startConstraints = (typeStr.equals("VARCHAR") || typeStr.equals("TEXT")) ? nextIdx : 2;

        boolean nullable = true;
        boolean isPrimaryKey = false;

        int i = startConstraints;
        while (i < tokens.size()) {
            String v = tokens.get(i).value().toUpperCase();
            if (v.equals("NOT") && i + 1 < tokens.size()
                    && tokens.get(i + 1).value().equalsIgnoreCase("NULL")) {
                nullable = false;
                i += 2;
            } else if (v.equals("PRIMARY") && i + 1 < tokens.size()
                    && tokens.get(i + 1).value().equalsIgnoreCase("KEY")) {
                isPrimaryKey = true;
                nullable = false;
                i += 2;
            } else {
                i++;
            }
        }

        return new Column(name, dataType, nullable, isPrimaryKey);
    }

    // ----------------------------------------------------------------- UPDATE
    private ParsedQuery parseUpdate(List<Token> tokens) {
        if (tokens.size() < 5) {
            throw new SqlSyntaxException("UPDATE table SET column = value");
        }

        ParsedQuery query = new ParsedQuery("UPDATE", this.findTableName(tokens, "UPDATE"));

        for (int i = 0; i < tokens.size(); i++) {
            Token token = tokens.get(i);
            if (token.type() == Token.Type.KEYWORD && token.value().equals("SET")) {
                query.setUpdateColumn(tokens.get(i + 1).value());
                query.setUpdateValue(tokens.get(i + 3).value().replaceAll("^'|'$", ""));
            }
        }

        this.parseWhere(tokens, query);
        return query;
    }

    // ----------------------------------------------------------------- DELETE
    private ParsedQuery parseDelete(List<Token> tokens) {
        if (tokens.size() < 3) {
            throw new SqlSyntaxException("DELETE FROM table");
        }
        ParsedQuery query = new ParsedQuery("DELETE", this.findTableName(tokens, "FROM"));
        this.parseWhere(tokens, query);
        return query;
    }

    // ----------------------------------------------------------------- INSERT
    private ParsedQuery parseInsert(List<Token> tokens) {
        if (tokens.size() < 5) {
            throw new SqlSyntaxException("INSERT INTO table VALUES (...)");
        }

        ParsedQuery query = new ParsedQuery("INSERT", this.findTableName(tokens, "INTO"));

        int tableNameIdx = -1;
        for (int i = 0; i < tokens.size() - 1; i++) {
            if (tokens.get(i).value().equalsIgnoreCase("INTO")) {
                tableNameIdx = i + 1;
                break;
            }
        }

        if (tableNameIdx + 1 < tokens.size() && tokens.get(tableNameIdx + 1).type() == Token.Type.LPAREN) {
            List<String> columnNames = new ArrayList<>();
            int i = tableNameIdx + 2;
            while (i < tokens.size() && tokens.get(i).type() != Token.Type.RPAREN) {
                Token t = tokens.get(i);
                if (t.type() == Token.Type.IDENTIFIER) {
                    columnNames.add(t.value());
                }
                i++;
            }
            query.setColumns(columnNames);
        }

        boolean pastValues = false;
        List<List<String>> allRows = new ArrayList<>();
        List<String> currentRow = null;

        for (Token token : tokens) {
            if (token.type() == Token.Type.KEYWORD && token.value().equals("VALUES")) {
                pastValues = true;
                continue;
            }
            if (!pastValues) {
                continue;
            }

            if (token.type() == Token.Type.LPAREN) {
                currentRow = new ArrayList<>();
            } else if (token.type() == Token.Type.RPAREN) {
                if (currentRow != null) {
                    allRows.add(currentRow);
                    currentRow = null;
                }
            } else if (currentRow != null
                    && (token.type() == Token.Type.VALUE || token.type() == Token.Type.IDENTIFIER)) {
                currentRow.add(token.value());
            }
        }

        query.setValues(allRows);
        return query;
    }

    // ----------------------------------------------------------------- SELECT
    /** Parses a SELECT statement. Public to allow tests to call it directly. */
    public ParsedQuery parseSelect(List<Token> tokens) {
        if (tokens.size() < 4) {
            throw new SqlSyntaxException("SELECT * FROM table");
        }

        ParsedQuery query = new ParsedQuery("SELECT", this.findTableName(tokens, "FROM"));

        boolean isCount = false;
        for (Token token : tokens) {
            if (token.type() == Token.Type.KEYWORD && token.value().equals("FROM")) {
                break;
            }
            if (token.type() == Token.Type.IDENTIFIER && token.value().equalsIgnoreCase("COUNT")) {
                isCount = true;
                break;
            }
        }
        query.setIsCount(isCount);

        if (!isCount) {
            List<String> cols = new ArrayList<>();
            for (Token token : tokens) {
                if (token.type() == Token.Type.KEYWORD && token.value().equals("FROM")) {
                    break;
                }
                if (token.type() == Token.Type.WILDCARD) {
                    cols.add("*");
                }
                if (token.type() == Token.Type.IDENTIFIER) {
                    cols.add(token.value());
                }
            }
            query.setColumns(cols);
        }

        this.parseWhere(tokens, query);

        for (int i = 0; i < tokens.size() - 2; i++) {
            if (tokens.get(i).value().equalsIgnoreCase("ORDER")
                    && tokens.get(i + 1).value().equalsIgnoreCase("BY")) {
                query.setOrderByColumn(tokens.get(i + 2).value());
                if (i + 3 < tokens.size() && tokens.get(i + 3).value().equalsIgnoreCase("DESC")) {
                    query.setOrderByAsc(false);
                }
                break;
            }
        }

        for (int i = 0; i < tokens.size() - 1; i++) {
            if (tokens.get(i).value().equalsIgnoreCase("LIMIT")) {
                try {
                    query.setLimit(Integer.parseInt(tokens.get(i + 1).value()));
                } catch (NumberFormatException ignored) { }
                break;
            }
        }

        return query;
    }

    // --------------------------------------------------------------- DESCRIBE
    private ParsedQuery parseDescribe(List<Token> tokens) {
        if (tokens.size() < 2) {
            throw new SqlSyntaxException("DESCRIBE table_name");
        }
        return new ParsedQuery("DESCRIBE", tokens.get(1).value());
    }

    // --------------------------------------------------------------- RENAME
    private ParsedQuery parseRename(List<Token> tokens) {
        if (tokens.size() < 4) {
            throw new SqlSyntaxException("RENAME TABLE old_name TO new_name");
        }
        String oldName = tokens.get(2).value();
        String newName = tokens.get(4).value();
        ParsedQuery q = new ParsedQuery("RENAME_TABLE", oldName);
        q.setNewTableName(newName);
        return q;
    }

    // -------------------------------------------------------------- TRUNCATE
    private ParsedQuery parseTruncate(List<Token> tokens) {
        if (tokens.size() < 2) {
            throw new SqlSyntaxException("TRUNCATE [TABLE] table_name");
        }
        String name = tokens.get(1).value().equalsIgnoreCase("TABLE") ? tokens.get(2).value() : tokens.get(1).value();
        return new ParsedQuery("TRUNCATE", name);
    }

    // --------------------------------------------------------------- helpers
    private void parseWhere(List<Token> tokens, ParsedQuery query) {
        for (int i = 0; i < tokens.size(); i++) {
            Token t = tokens.get(i);
            if (t.type() == Token.Type.KEYWORD && t.value().equals("WHERE")) {
                if (i + 2 >= tokens.size()) {
                    throw new SqlSyntaxException("Incomplete WHERE clause.");
                }
                query.setWhereColumn(tokens.get(i + 1).value());

                String nextVal = tokens.get(i + 2).value();

                if (nextVal.equalsIgnoreCase("IS")) {
                    if (i + 3 < tokens.size() && tokens.get(i + 3).value().equalsIgnoreCase("NOT")) {
                        query.setWhereOperator("IS_NOT_NULL");
                    } else {
                        query.setWhereOperator("IS_NULL");
                    }
                } else {
                    if (i + 3 >= tokens.size()) {
                        throw new SqlSyntaxException("Incomplete WHERE clause.");
                    }
                    query.setWhereOperator(nextVal);
                    query.setWhereValue(tokens.get(i + 3).value().replaceAll("^'|'$", ""));
                }
                break;
            }
        }
    }

    private String findTableName(List<Token> tokens, String keyword) {
        for (int i = 0; i < tokens.size() - 1; i++) {
            if (tokens.get(i).value().equalsIgnoreCase(keyword)) {
                return tokens.get(i + 1).value();
            }
        }
        throw new SqlSyntaxException("Expected table name after " + keyword);
    }

    // ---------------------------------------------------------------- lexer
    private List<Token> tokenize(String sql) {
        List<Token> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        char[] chars = sql.trim().toCharArray();

        int i = 0;
        while (i < chars.length) {
            char c = chars[i];

            if (c == '\'' || c == '"') {
                inQuotes = !inQuotes;
                current.append(c);
                i++;
                continue;
            }

            if (inQuotes) {
                current.append(c);
                i++;
                continue;
            }

            if (c == ' ' || c == '\t') {
                if (!current.isEmpty()) {
                    tokens.add(this.classify(current.toString()));
                    current.setLength(0);
                }
                i++;
                continue;
            }

            if (c == ',' || c == '(' || c == ')') {
                if (!current.isEmpty()) {
                    tokens.add(this.classify(current.toString()));
                    current.setLength(0);
                }
                tokens.add(this.classifySymbol(c));
                i++;
                continue;
            }

            if (c == '=' || c == '<' || c == '>' || c == '!') {
                if (!current.isEmpty()) {
                    tokens.add(this.classify(current.toString()));
                    current.setLength(0);
                }
                char next = (i + 1 < chars.length) ? chars[i + 1] : 0;
                if (c == '<' && next == '=') {
                    tokens.add(new Token(Token.Type.LTE, "<="));
                    i += 2;
                } else if (c == '>' && next == '=') {
                    tokens.add(new Token(Token.Type.GTE, ">="));
                    i += 2;
                } else if (c == '!' && next == '=') {
                    tokens.add(new Token(Token.Type.NEQ, "!="));
                    i += 2;
                } else if (c == '<') {
                    tokens.add(new Token(Token.Type.LT, "<"));
                    i++;
                } else if (c == '>') {
                    tokens.add(new Token(Token.Type.GT, ">"));
                    i++;
                } else {
                    tokens.add(new Token(Token.Type.EQUALS, "="));
                    i++;
                }
                continue;
            }

            current.append(c);
            i++;
        }

        if (!current.isEmpty()) {
            tokens.add(this.classify(current.toString()));
        }
        return tokens;
    }

    private Token classify(String value) {
        return switch (value.toUpperCase()) {
            case "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES",
                 "CREATE", "TABLE", "DROP", "DELETE", "UPDATE", "SET",
                 "USE", "DATABASE", "SHOW", "HELP",
                 "ORDER", "BY", "LIMIT", "ASC", "DESC",
                 "IF", "NOT", "EXISTS",
                 "INDEX", "INDEXES", "ON",
                 "BEGIN", "COMMIT", "ROLLBACK" -> new Token(Token.Type.KEYWORD, value.toUpperCase());
            case "*" -> new Token(Token.Type.WILDCARD, value);
            default  -> this.classifyValue(value);
        };
    }

    private Token classifyValue(String value) {
        if (value.matches("-?\\d+(\\.\\d+)?")) {
            return new Token(Token.Type.VALUE, value);
        }
        if (value.startsWith("'") && value.endsWith("'")) {
            return new Token(Token.Type.VALUE, value);
        }
        return new Token(Token.Type.IDENTIFIER, value);
    }

    private Token classifySymbol(char c) {
        return switch (c) {
            case ',' -> new Token(Token.Type.COMMA, ",");
            case '(' -> new Token(Token.Type.LPAREN, "(");
            case ')' -> new Token(Token.Type.RPAREN, ")");
            default  -> new Token(Token.Type.UNKNOWN, String.valueOf(c));
        };
    }
}
