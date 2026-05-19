import engine.ParsedQuery;
import engine.SqlParser;
import model.response.CommandResponse;
import storage.DatabaseManager;
import ui.OutputFormatter;

import java.util.List;
import java.util.Scanner;

void main() {
    Scanner scanner = new Scanner(System.in);
    SqlParser parser = new SqlParser();
    DatabaseManager dbManager = new DatabaseManager();
    OutputFormatter formatter = new OutputFormatter();

    String currentDbName = "";

    System.out.println("SQL Engine started. Type 'exit' to quit.");

    List<String> databases = dbManager.listDatabases();
    if (databases.isEmpty()) {
        System.out.println("No databases found. Use CREATE DATABASE <name> to get started.");
    } else {
        System.out.println("Available databases (" + databases.size() + "):");
        for (String db : databases) {
            System.out.println("  - " + db);
        }
        System.out.println("Type USE <name> to connect.");
    }

    while (true) {
        System.out.print("\n" + (currentDbName.isEmpty() ? "" : currentDbName) + " #> ");
        String input = scanner.nextLine().trim();
        if (input.isEmpty()) {
            continue;
        }
        if (input.equalsIgnoreCase("exit")) {
            break;
        }

        try {
            ParsedQuery query = parser.parse(input);
            CommandResponse response = dbManager.execute(query, input, parser);
            currentDbName = response.activeDbName();
            formatter.print(response);
        } catch (Exception e) {
            formatter.print(CommandResponse.error(e.getMessage(), currentDbName));
        }
    }

    scanner.close();
}
