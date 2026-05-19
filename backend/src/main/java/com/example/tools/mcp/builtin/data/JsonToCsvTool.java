package com.example.tools.mcp.builtin.data;

import static com.example.tools.spi.ToolSchemas.optionalArray;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Convert a JSON array of objects to CSV. */
public final class JsonToCsvTool extends AbstractToolPlugin {

    public JsonToCsvTool() {
        super(
                "json_to_csv",
                "Convert a JSON array of objects into CSV. Columns can be supplied or inferred.",
                schema(
                        requiredString("input"),
                        optionalArray("columns"),
                        optionalString("delimiter")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        JsonNode parsed = parseJson(context, requiredText(arguments, "input"));
        if (!parsed.isArray()) {
            throw new IllegalArgumentException("input must be a JSON array");
        }
        char delimiter = parseDelimiter(optionalText(arguments, "delimiter", ","));
        List<String> columns = optionalStringList(arguments, "columns");
        if (columns.isEmpty()) {
            Set<String> inferred = new LinkedHashSet<>();
            for (JsonNode row : parsed) {
                if (row.isObject()) {
                    row.fieldNames().forEachRemaining(inferred::add);
                }
            }
            columns = new ArrayList<>(inferred);
        }
        List<List<String>> output = new ArrayList<>();
        output.add(columns);
        for (JsonNode row : parsed) {
            List<String> rowList = new ArrayList<>(columns.size());
            for (String column : columns) {
                JsonNode value = row.get(column);
                if (value == null || value.isNull()) {
                    rowList.add("");
                } else if (value.isValueNode()) {
                    rowList.add(value.asText());
                } else {
                    rowList.add(value.toString());
                }
            }
            output.add(rowList);
        }
        return CsvCodec.write(output, delimiter);
    }

    private static char parseDelimiter(String input) {
        if (input.length() != 1) {
            throw new IllegalArgumentException("delimiter must be exactly one character");
        }
        return input.charAt(0);
    }
}
