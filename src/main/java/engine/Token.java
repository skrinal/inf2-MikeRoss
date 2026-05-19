package engine;

/** A single lexical unit produced by the tokenizer, pairing a token type with its raw string value. */
public record Token(Type type, String value) {

    /** The category of a token, used by the parser to determine structure. */
    public enum Type {
        KEYWORD,    // SELECT FROM WHERE INSERT INTO VALUES CREATE TABLE DROP DELETE UPDATE SET USE DATABASE SHOW HELP ORDER BY LIMIT ASC DESC
        IDENTIFIER, // table / column names
        VALUE,      // literal values: 42, 'John', 3.14
        WILDCARD,   // *
        COMMA,      // ,
        EQUALS,     // =
        NEQ,        // !=
        LT,         // <
        GT,         // >
        LTE,        // <=
        GTE,        // >=
        LPAREN,     // (
        RPAREN,     // )
        UNKNOWN
    }

    @Override
    public String toString() {
        return this.type + "(" + this.value + ")";
    }
}
