package ui;

import model.response.CommandResponse;
import model.response.ErrorResponse;
import model.response.MessageResponse;
import model.response.TableResponse;
import model.result.TableResult;

import java.util.List;

/** Renders CommandResponse values to stdout using a formatted ASCII table or plain text. */
public class OutputFormatter {

    /** Prints a command response to stdout (table, message, or error). */
    public void print(CommandResponse response) {
        switch (response) {
            case TableResponse r   -> this.printTable(r.result());
            case MessageResponse r -> System.out.println(r.message());
            case ErrorResponse r   -> System.err.println("Error: " + r.message());
        }
    }

    private void printTable(TableResult result) {
        if (result == null || result.columns() == null || result.columns().isEmpty()) {
            System.out.println("(no data)");
            return;
        }

        List<String> cols = result.columns();
        List<List<Object>> rows = result.rows();

        int[] widths = new int[cols.size()];
        for (int i = 0; i < cols.size(); i++) {
            widths[i] = cols.get(i).length();
        }
        for (List<Object> row : rows) {
            for (int i = 0; i < row.size(); i++) {
                String val = row.get(i) == null ? "NULL" : row.get(i).toString();
                widths[i] = Math.max(widths[i], val.length());
            }
        }

        this.printSeparator(widths);
        this.printRow(cols.stream().map(c -> (Object)c).toList(), widths);
        this.printSeparator(widths);
        for (List<Object> row : rows) {
            this.printRow(row, widths);
        }
        this.printSeparator(widths);
        System.out.println("(" + rows.size() + " row" + (rows.size() == 1 ? "" : "s") + ")");
    }

    private void printSeparator(int[] widths) {
        StringBuilder sb = new StringBuilder("+");
        for (int w : widths) {
            sb.repeat("-", w + 2).append("+");
        }
        System.out.println(sb);
    }

    private void printRow(List<Object> row, int[] widths) {
        StringBuilder sb = new StringBuilder("|");
        for (int i = 0; i < row.size(); i++) {
            String val = row.get(i) == null ? "NULL" : row.get(i).toString();
            sb.append(" ").append(String.format("%-" + widths[i] + "s", val)).append(" |");
        }
        System.out.println(sb);
    }
}
