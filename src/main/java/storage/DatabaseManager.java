package storage;

import engine.ParsedQuery;
import engine.QueryEngine;
import engine.SqlParser;
import model.row.Column;
import model.response.CommandResponse;
import model.response.MessageResponse;
import model.row.MutableRow;
import model.result.QueryResult;
import model.response.TableResponse;
import model.result.TableResult;
import model.result.UpdateResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Top-level coordinator: routes SQL commands to QueryEngine or handles database/table management, and owns all persistence. */
public class DatabaseManager {
    private final Path rootPath;
    private final Map<String, Database> loadedDatabases;
    private Database activeDb;
    private QueryEngine engine;
    private SqlParser storedParser;
    private String activeDbName = "";
    private boolean inTransaction = false;

    /** Creates a DatabaseManager using the default "data" directory for persistence. */
    public DatabaseManager() {
        this("data");
    }

    /** Creates a DatabaseManager using the given root directory for persistence. */
    public DatabaseManager(String rootPath) {
        this.rootPath = Path.of(rootPath);
        this.loadedDatabases = new HashMap<>();
        this.initRootDir();
    }

    private void initRootDir() {
        try {
            if (!Files.exists(this.rootPath)) {
                Files.createDirectories(this.rootPath);
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to initialise storage directory.", e);
        }
    }

    /** Executes a pre-parsed query and returns a CommandResponse for display. */
    public CommandResponse execute(ParsedQuery query, String originalInput, SqlParser parser) {
        try {
            this.storedParser = parser;
            String command = query.getCommand();
            String name = query.getTableName();

            return switch (command) {

                case "CREATE_DATABASE" -> {
                    if (query.isIfNotExists() && this.databaseExists(name)) {
                        yield CommandResponse.message("Database '" + name + "' already exists (skipped).", this.activeDbName);
                    }
                    this.createDatabase(name);
                    yield CommandResponse.message("Database '" + name + "' created.", this.activeDbName);
                }

                case "DROP_DATABASE" -> {
                    if (query.isIfExists() && !this.databaseExists(name)) {
                        yield CommandResponse.message("Database '" + name + "' does not exist (skipped).", this.activeDbName);
                    }
                    this.dropDatabase(name);
                    if (this.activeDbName.equalsIgnoreCase(name)) {
                        this.activeDb = null;
                        this.engine = null;
                        this.activeDbName = "";
                    }
                    yield CommandResponse.message("Database '" + name + "' dropped.", this.activeDbName);
                }

                case "USE" -> {
                    this.inTransaction = false;
                    Database db = new Database(name.toLowerCase());
                    Path dbPath = this.rootPath.resolve(name.toLowerCase());
                    if (!Files.exists(dbPath) || !Files.isDirectory(dbPath)) {
                        throw new IllegalArgumentException("Database does not exist: " + name);
                    }
                    this.loadedDatabases.put(name.toLowerCase(), db);
                    this.activeDb = db;
                    this.activeDbName = name.toLowerCase();
                    this.engine = new QueryEngine(this.activeDb, parser);

                    boolean crashRecovered = false;
                    if (Files.exists(this.txnPath())) {
                        this.restoreSnapshotFiles();
                        crashRecovered = true;
                    }

                    this.loadTablesFromDisk();
                    int tableCount = this.activeDb.getTableNames().size();
                    int totalRows = 0;
                    for (String tableName : this.activeDb.getTableNames()) {
                        try {
                            totalRows += this.activeDb.getTable(tableName).selectAll().size();
                        } catch (Exception ignored) { }
                    }
                    String useMsg = "Switched to database '" + this.activeDbName + "' — "
                            + tableCount + " table(s), " + totalRows + " row(s) total.";
                    if (crashRecovered) {
                        useMsg += "\nWarning: uncommitted transaction detected and rolled back.";
                    }
                    yield CommandResponse.message(useMsg, this.activeDbName);
                }

                case "BEGIN" -> {
                    if (this.inTransaction) {
                        throw new IllegalStateException("Transaction already in progress. COMMIT or ROLLBACK first.");
                    }
                    if (this.activeDb == null) {
                        throw new IllegalStateException("No database selected. Use 'USE db_name' first.");
                    }
                    this.snapshotDatabase();
                    this.inTransaction = true;
                    yield CommandResponse.message("Transaction started.", this.activeDbName);
                }

                case "COMMIT" -> {
                    if (!this.inTransaction) {
                        throw new IllegalStateException("No active transaction.");
                    }
                    for (String tableName : this.activeDb.getTableNames()) {
                        this.saveTable(tableName);
                    }
                    this.deleteTxnDir();
                    this.inTransaction = false;
                    yield CommandResponse.message("Transaction committed.", this.activeDbName);
                }

                case "ROLLBACK" -> {
                    if (!this.inTransaction) {
                        throw new IllegalStateException("No active transaction.");
                    }
                    this.executeRollback();
                    this.inTransaction = false;
                    yield CommandResponse.message("Transaction rolled back.", this.activeDbName);
                }

                case "HELP" -> {
                    yield CommandResponse.message(this.helpText(), this.activeDbName);
                }

                case "SHOW_DATABASES" -> {
                    List<String> dbs = this.listDatabases();
                    yield CommandResponse.table(
                            new TableResult(List.of("Databases"), dbs.stream()
                                    .map(d -> (List<Object>)List.of((Object)d))
                                    .toList()),
                            this.activeDbName);
                }

                case "SHOW_TABLES" -> {
                    if (this.activeDb == null) {
                        throw new IllegalStateException("No database selected. Use 'USE db_name' first.");
                    }
                    List<String> tableNames = this.activeDb.getTableNames();
                    List<List<Object>> tableRows = new ArrayList<>();
                    for (String tableName : tableNames) {
                        int rowCount = 0;
                        try {
                            rowCount = this.activeDb.getTable(tableName).selectAll().size();
                        } catch (Exception ignored) { }
                        tableRows.add(List.of(tableName, rowCount));
                    }
                    yield CommandResponse.table(
                            new TableResult(List.of("Tables_in_" + this.activeDbName, "Rows"), tableRows),
                            this.activeDbName);
                }

                case "SHOW_INDEXES" -> {
                    if (this.activeDb == null) {
                        throw new IllegalStateException("No database selected. Use 'USE db_name' first.");
                    }
                    Table<MutableRow> table = this.activeDb.getTable(name);
                    Map<String, String> indexDetails = table.getIndexDetails();
                    List<List<Object>> indexRows = new ArrayList<>();
                    for (String indexName : indexDetails.keySet()) {
                        indexRows.add(List.of(indexName, indexDetails.get(indexName)));
                    }
                    yield CommandResponse.table(
                            new TableResult(List.of("Index_name", "Column"), indexRows),
                            this.activeDbName);
                }

                case "RENAME_TABLE" -> {
                    if (this.activeDb == null) {
                        throw new IllegalStateException("No database selected. Use 'USE db_name' first.");
                    }
                    if (this.inTransaction) {
                        throw new IllegalStateException("Cannot rename tables inside a transaction.");
                    }
                    String oldName = name.toLowerCase();
                    String newName = query.getNewTableName().toLowerCase();
                    this.activeDb.renameTable(oldName, newName);
                    if (Files.exists(this.tableFile(oldName))) {
                        Files.move(this.tableFile(oldName), this.tableFile(newName));
                    }
                    if (Files.exists(this.indexFile(oldName))) {
                        Files.move(this.indexFile(oldName), this.indexFile(newName));
                    }
                    yield CommandResponse.message("Table '" + oldName + "' renamed to '" + newName + "'.", this.activeDbName);
                }

                case "SHOW_CREATE_TABLE" -> {
                    if (this.activeDb == null) {
                        throw new IllegalStateException("No database selected. Use 'USE db_name' first.");
                    }
                    Table<MutableRow> table = this.activeDb.getTable(name);
                    String createSql = this.buildCreateTableSql(table);
                    yield CommandResponse.table(
                            new TableResult(List.of("Table", "Create Table"), List.of(List.of(name, createSql))),
                            this.activeDbName);
                }

                default -> {
                    QueryResult data = this.handleDataQuery(originalInput);
                    this.handlePersistence(query);
                    yield switch (data) {
                        case TableResult tr  -> new TableResponse(tr, this.activeDbName);
                        case UpdateResult ur -> new MessageResponse(ur.message(), this.activeDbName);
                    };
                }
            };

        } catch (Exception e) {
            return CommandResponse.error(e.getMessage(), this.activeDbName);
        }
    }

    // ---------------------------------------------------------------- persistence

    private void handlePersistence(ParsedQuery query) {
        if (this.inTransaction) {
            return;
        }
        if (this.activeDb == null || query.getTableName() == null) {
            return;
        }
        String tableName = query.getTableName().toLowerCase();

        try {
            if (query.getCommand().equals("DROP")) {
                Files.deleteIfExists(this.tableFile(tableName));
                Files.deleteIfExists(this.indexFile(tableName));
            } else if (!query.getCommand().equals("SELECT")) {
                this.saveTable(tableName);
            }
        } catch (IOException e) {
            System.err.println("Warning: persistence failed for '" + tableName + "': " + e.getMessage());
        }
    }

    private void saveTable(String tableName) throws IOException {
        Table<MutableRow> table;
        try {
            table = this.activeDb.getTable(tableName);
        } catch (Exception e) {
            return;
        }
        TablePersistence.save(table, this.tableFile(tableName));
        this.saveIndexes(tableName, table);
    }

    private void saveIndexes(String tableName, Table<MutableRow> table) throws IOException {
        Map<String, String> indexDetails = table.getIndexDetails();
        Path indexFile = this.indexFile(tableName);
        if (indexDetails.isEmpty()) {
            Files.deleteIfExists(indexFile);
            return;
        }
        List<String> lines = new ArrayList<>();
        for (String indexName : indexDetails.keySet()) {
            lines.add(indexName + ":" + indexDetails.get(indexName));
        }
        Files.write(indexFile, lines, StandardCharsets.UTF_8);
    }

    private void loadIndexesFromDisk(Table<MutableRow> table) {
        Path indexFile = this.indexFile(table.getName());
        if (!Files.exists(indexFile)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(indexFile, StandardCharsets.UTF_8);
            for (String line : lines) {
                String[] parts = line.split(":");
                if (parts.length == 2) {
                    try {
                        table.createIndex(parts[0], parts[1]);
                    } catch (Exception e) {
                        System.err.println("Warning: could not restore index '" + parts[0] + "': " + e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            System.err.println("Warning: could not load indexes for '" + table.getName() + "': " + e.getMessage());
        }
    }

    private Path tableFile(String tableName) {
        return this.rootPath.resolve(this.activeDbName).resolve(tableName + ".tbl");
    }

    private Path indexFile(String tableName) {
        return this.rootPath.resolve(this.activeDbName).resolve(tableName + ".idx");
    }

    private Path txnPath() {
        return this.rootPath.resolve(this.activeDbName).resolve(".txn");
    }

    private void snapshotDatabase() throws IOException {
        Path txn = this.txnPath();
        Files.createDirectories(txn);
        Path dbPath = this.rootPath.resolve(this.activeDbName);
        if (!Files.exists(dbPath)) {
            return;
        }
        try (var stream = Files.list(dbPath)) {
            stream.filter(p -> {
                String fn = p.getFileName().toString();
                return fn.endsWith(".tbl") || fn.endsWith(".idx");
            }).forEach(p -> {
                try {
                    Files.copy(p, txn.resolve(p.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
        }
    }

    private void restoreSnapshotFiles() throws IOException {
        Path txn = this.txnPath();
        Path dbPath = this.rootPath.resolve(this.activeDbName);

        List<String> snapshotNames = new ArrayList<>();
        try (var s = Files.list(txn)) {
            s.forEach(p -> snapshotNames.add(p.getFileName().toString()));
        }

        for (String fname : snapshotNames) {
            Files.copy(txn.resolve(fname), dbPath.resolve(fname), StandardCopyOption.REPLACE_EXISTING);
        }

        try (var s = Files.list(dbPath)) {
            s.filter(p -> {
                String fn = p.getFileName().toString();
                return (fn.endsWith(".tbl") || fn.endsWith(".idx")) && !snapshotNames.contains(fn);
            }).forEach(p -> {
                try {
                    Files.delete(p);
                } catch (IOException e) { }
            });
        }

        this.deleteTxnDir();
    }

    private void executeRollback() throws IOException {
        this.restoreSnapshotFiles();
        this.activeDb = new Database(this.activeDbName);
        this.loadedDatabases.put(this.activeDbName, this.activeDb);
        this.engine = new QueryEngine(this.activeDb, this.storedParser);
        this.loadTablesFromDisk();
    }

    private void deleteTxnDir() throws IOException {
        Path txn = this.txnPath();
        if (!Files.exists(txn)) {
            return;
        }
        try (var stream = Files.walk(txn)) {
            stream.sorted(Comparator.reverseOrder())
                    .forEach(p -> {
                        try {
                            Files.delete(p);
                        } catch (IOException ignored) { }
                    });
        }
    }

    private void loadTablesFromDisk() {
        Path dbPath = this.rootPath.resolve(this.activeDbName);
        if (!Files.exists(dbPath)) {
            return;
        }

        try (var stream = Files.list(dbPath)) {
            stream.filter(p -> p.toString().endsWith(".tbl"))
                    .forEach(p -> {
                        try {
                            Table<MutableRow> table = TablePersistence.load(p);
                            this.loadIndexesFromDisk(table);
                            this.activeDb.loadTable(table);
                        } catch (Exception e) {
                            System.err.println("Warning: could not load " + p.getFileName() + ": " + e.getMessage());
                        }
                    });
        } catch (IOException e) {
            System.err.println("Warning: could not scan " + dbPath + ": " + e.getMessage());
        }
    }

    // ------------------------------------------------------------ db management

    private QueryResult handleDataQuery(String input) {
        if (this.engine == null) {
            throw new IllegalStateException("No database selected. Use 'USE db_name' first.");
        }
        return this.engine.execute(input);
    }

    /** Creates a new database directory on disk. Throws if one already exists with that name. */
    public void createDatabase(String name) throws IOException {
        String norm = this.normalize(name);
        Path path = this.rootPath.resolve(norm);
        if (Files.exists(path)) {
            throw new IllegalArgumentException("Database already exists: " + norm);
        }
        Files.createDirectories(path);
        this.loadedDatabases.put(norm, new Database(norm));
    }

    /** Deletes the database directory and all its files. Throws if the database does not exist. */
    public void dropDatabase(String name) throws IOException {
        String norm = this.normalize(name);
        Path path = this.rootPath.resolve(norm);
        if (!Files.exists(path)) {
            throw new IllegalArgumentException("Database does not exist: " + norm);
        }
        try (Stream<Path> stream = Files.walk(path)) {
            stream.sorted(Comparator.reverseOrder())
                    .forEach(p -> {
                        try {
                            Files.delete(p);
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    });
        }
        this.loadedDatabases.remove(norm);
    }

    private boolean databaseExists(String name) {
        return Files.exists(this.rootPath.resolve(this.normalize(name)));
    }

    /** Returns the names of all databases found in the root data directory, sorted alphabetically. */
    public List<String> listDatabases() {
        try (var stream = Files.list(this.rootPath)) {
            return stream.filter(Files::isDirectory)
                    .map(p -> p.getFileName().toString())
                    .sorted()
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private String buildCreateTableSql(Table<MutableRow> table) {
        StringBuilder sb = new StringBuilder("CREATE TABLE ");
        sb.append(table.getName()).append(" (");
        List<Column> scheme = table.getScheme();
        for (int i = 0; i < scheme.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            Column col = scheme.get(i);
            sb.append(col.getName()).append(" ").append(col.getType().typeName());
            if (col.isPrimaryKey()) {
                sb.append(" PRIMARY KEY");
            } else if (!col.isNullable()) {
                sb.append(" NOT NULL");
            }
        }
        sb.append(")");
        return sb.toString();
    }

    private String normalize(String name) {
        String n = name.trim().toLowerCase();
        if (n.isEmpty()) {
            throw new IllegalArgumentException("Name cannot be empty.");
        }
        return n;
    }

    // --------------------------------------------------------------- help text

    private String helpText() {
        return """
                ╔══════════════════════════════════════════════════════════════╗
                ║                     SQL Engine — Help                        ║
                ╠══════════════════════════════════════════════════════════════╣
                ║  DATABASE MANAGEMENT                                         ║
                ║    CREATE DATABASE [IF NOT EXISTS] name                      ║
                ║    DROP DATABASE [IF EXISTS] name                            ║
                ║    USE name                                                  ║
                ║    SHOW DATABASES                                            ║
                ╠══════════════════════════════════════════════════════════════╣
                ║  TABLE MANAGEMENT                                            ║
                ║    CREATE TABLE [IF NOT EXISTS] name (col TYPE [...], …)     ║
                ║    DROP TABLE [IF EXISTS] name                               ║
                ║    RENAME TABLE old_name TO new_name                         ║
                ║    TRUNCATE [TABLE] name                                     ║
                ║    SHOW TABLES                                               ║
                ║    SHOW CREATE TABLE name                                    ║
                ║    DESCRIBE name                                             ║
                ╠══════════════════════════════════════════════════════════════╣
                ║  INDEXES                                                     ║
                ║    CREATE INDEX name ON table (column)                       ║
                ║    DROP INDEX name ON table                                  ║
                ║    SHOW INDEXES FROM table                                   ║
                ╠══════════════════════════════════════════════════════════════╣
                ║  SUPPORTED TYPES                                             ║
                ║    INT   FLOAT   VARCHAR(n)   BOOLEAN                        ║
                ╠══════════════════════════════════════════════════════════════╣
                ║  COLUMN CONSTRAINTS                                          ║
                ║    NOT NULL   PRIMARY KEY                                    ║
                ╠══════════════════════════════════════════════════════════════╣
                ║  DATA                                                        ║
                ║    INSERT INTO table VALUES (v1, v2, …)                      ║
                ║    INSERT INTO table (col1, col2) VALUES (v1, v2)            ║
                ║    SELECT * FROM table [WHERE col OP val]                    ║
                ║      [ORDER BY col [ASC|DESC]] [LIMIT n]                     ║
                ║    SELECT col1, col2 FROM table [WHERE col OP val]           ║
                ║    UPDATE table SET col = value [WHERE col OP val]           ║
                ║    DELETE FROM table [WHERE col OP val]                      ║
                ║  WHERE operators: = != < > <= >=                             ║
                ║                   IS NULL   IS NOT NULL                      ║
                ╠══════════════════════════════════════════════════════════════╣
                ║  OTHER                                                       ║
                ║    DESCRIBE table_name                                       ║
                ║    HELP                                                      ║
                ║    exit                                                      ║
                ╚══════════════════════════════════════════════════════════════╝""";
    }
}
