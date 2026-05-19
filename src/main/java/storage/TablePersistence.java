package storage;

import model.row.Column;
import model.row.MutableRow;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Reads and writes a Table to a .tbl file.
 *
 * File format:
 *   Line 1  — schema: "colName:TYPE:nullable:isPK" entries joined by '|'
 *   Line 2+ — rows:   "rowUUID|val1|val2|..." (NULL for null values)
 *
 * Limitation: column values must not contain the '|' character.
 */
public class TablePersistence {

    /** Writes the table schema and all rows to a .tbl file, overwriting any existing file. */
    public static void save(Table<MutableRow> table, Path filePath) throws IOException {
        List<String> lines = new ArrayList<>();

        StringBuilder schema = new StringBuilder();
        List<Column> scheme = table.getScheme();
        for (int i = 0; i < scheme.size(); i++) {
            if (i > 0) {
                schema.append("|");
            }
            schema.append(new String(scheme.get(i).serialize(), StandardCharsets.UTF_8));
        }
        lines.add(schema.toString());

        for (MutableRow row : table.selectAll()) {
            StringBuilder sb = new StringBuilder(row.getRowId().toString());
            for (Column col : scheme) {
                Object val = row.getValue(col.getName());
                sb.append("|").append(val == null ? "NULL" : val.toString());
            }
            lines.add(sb.toString());
        }

        Files.createDirectories(filePath.getParent());
        Files.write(filePath, lines, StandardCharsets.UTF_8);
    }

    /** Reads a .tbl file and reconstructs the Table with its schema and rows. */
    public static Table<MutableRow> load(Path filePath) throws IOException {
        List<String> lines = Files.readAllLines(filePath, StandardCharsets.UTF_8);
        if (lines.isEmpty()) {
            throw new IOException("Empty table file: " + filePath);
        }

        String[] colDefs = lines.getFirst().split("\\|");
        List<Column> scheme = new ArrayList<>();
        for (String def : colDefs) {
            scheme.add(Column.fromString(def));
        }

        String tableName = filePath.getFileName().toString();
        if (tableName.endsWith(".tbl")) {
            tableName = tableName.substring(0, tableName.length() - 4);
        }

        Table<MutableRow> table = new Table<>(tableName, scheme);

        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty()) {
                continue;
            }

            String[] parts = line.split("\\|", scheme.size() + 1);
            if (parts.length < 1) {
                continue;
            }

            UUID rowId = UUID.fromString(parts[0]);
            Map<String, Object> values = new HashMap<>();

            for (int j = 0; j < scheme.size(); j++) {
                Column col = scheme.get(j);
                String raw = (j + 1 < parts.length) ? parts[j + 1] : "NULL";
                values.put(col.getName(), col.parse(raw));
            }

            table.insertRaw(new MutableRow(values, rowId));
        }

        return table;
    }
}
