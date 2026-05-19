# Custom SQL Engine

A SQL engine built from scratch in Java 25. Supports a REPL interface, file persistence, indexes, and a typed query system — no external database libraries.

Built as a university project for the inf2 course.

---

## Features

- Interactive REPL with prompt showing the active database
- Full SQL parser and query executor
- File-based persistence — data survives restarts
- Hash indexes with persistence
- Typed columns: INT, FLOAT, VARCHAR, BOOLEAN
- Column constraints: NOT NULL, PRIMARY KEY
- Helpful error messages with suggestions on typos

---

## Requirements

- Java 25
- Maven

---

## Run

```bash
mvn compile
java --enable-preview -cp target/classes Main
```

Or use the **Run SQL Engine** configuration in IntelliJ.

---

## Supported SQL

```sql
-- Databases
CREATE DATABASE [IF NOT EXISTS] name
DROP DATABASE [IF EXISTS] name
USE name
SHOW DATABASES

-- Tables
CREATE TABLE [IF NOT EXISTS] name (col TYPE [NOT NULL] [PRIMARY KEY], ...)
DROP TABLE [IF EXISTS] name
RENAME TABLE old TO new
TRUNCATE [TABLE] name
DESCRIBE name
SHOW TABLES
SHOW CREATE TABLE name

-- Data
INSERT INTO table VALUES (v1, v2, ...)
INSERT INTO table (col1, col2) VALUES (v1, v2)
SELECT * | col1, col2 FROM table [WHERE ...] [ORDER BY col [ASC|DESC]] [LIMIT n]
SELECT COUNT(*) FROM table [WHERE ...]
UPDATE table SET col = value [WHERE ...]
DELETE FROM table [WHERE ...]

-- Indexes
CREATE INDEX name ON table (column)
DROP INDEX name ON table
SHOW INDEXES FROM table

-- WHERE operators
=  !=  <  >  <=  >=  IS NULL  IS NOT NULL

-- Types
INT / INTEGER
FLOAT / DOUBLE / DECIMAL
VARCHAR(n) / TEXT
BOOLEAN / BOOL
```

---

## Project Structure

```
src/main/java/
  Main.java               -- REPL entry point
  engine/                 -- SQL tokenizer, parser, query executor
  storage/                -- in-memory database, tables, file persistence
  model/
    row/                  -- Row, MutableRow, Column, Index
    result/               -- sealed QueryResult hierarchy
    response/             -- sealed CommandResponse hierarchy
  types/                  -- INT, FLOAT, VARCHAR, BOOLEAN implementations
  interfaces/             -- DataType, DbElement contracts
  exceptions/             -- SqlSyntaxException, TableNotFoundException
  ui/                     -- OutputFormatter

data/                     -- persisted databases (created at runtime)
```

---

## Persistence Format

Tables are stored as pipe-delimited text files under `data/<database>/<table>.tbl`.

```
id:INT:false:true|name:VARCHAR:true:false|age:INT:true:false
550e8400-...|Alice|30
b1b2b3b4-...|Bob|25
```

Indexes are stored alongside as `<table>.idx`, one entry per line: `indexName:columnName`.

---

## Tests

```bash
mvn test
```

58 tests across three suites:

| Suite | What it covers |
|---|---|
| `engine/SqlParserTest` | SQL parsing and syntax |
| `types/DataTypeTest` | Type validation and parsing |
| `integration/IntegrationTest` | End-to-end queries against a real temp database |
