package com.example.tools.mcp.builtin.data;

import java.util.ArrayList;
import java.util.List;

/** Minimal RFC-4180-ish CSV reader/writer. */
final class CsvCodec {

    private CsvCodec() {
    }

    static List<List<String>> parse(String input, char delimiter) {
        List<List<String>> rows = new ArrayList<>();
        List<String> current = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean inQuotes = false;
        for (int index = 0; index < input.length(); index++) {
            char ch = input.charAt(index);
            if (inQuotes) {
                if (ch == '"') {
                    if (index + 1 < input.length() && input.charAt(index + 1) == '"') {
                        cell.append('"');
                        index++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cell.append(ch);
                }
            } else {
                if (ch == '"') {
                    inQuotes = true;
                } else if (ch == delimiter) {
                    current.add(cell.toString());
                    cell.setLength(0);
                } else if (ch == '\n') {
                    current.add(cell.toString());
                    cell.setLength(0);
                    rows.add(current);
                    current = new ArrayList<>();
                } else if (ch == '\r') {
                    // skip
                } else {
                    cell.append(ch);
                }
            }
        }
        if (cell.length() > 0 || !current.isEmpty()) {
            current.add(cell.toString());
            rows.add(current);
        }
        return rows;
    }

    static String write(List<List<String>> rows, char delimiter) {
        StringBuilder out = new StringBuilder();
        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            List<String> row = rows.get(rowIndex);
            for (int colIndex = 0; colIndex < row.size(); colIndex++) {
                if (colIndex > 0) {
                    out.append(delimiter);
                }
                out.append(escape(row.get(colIndex), delimiter));
            }
            out.append('\n');
        }
        return out.toString();
    }

    private static String escape(String value, char delimiter) {
        if (value == null) {
            return "";
        }
        boolean needsQuote = value.indexOf(delimiter) >= 0
                || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0;
        if (!needsQuote) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
