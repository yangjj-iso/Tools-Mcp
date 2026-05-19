package com.example.tools.mcp.builtin.data;

import static com.example.tools.spi.ToolSchemas.optionalBoolean;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;

/** Convert CSV text into a JSON array of objects. */
public final class CsvToJsonTool extends AbstractToolPlugin {

    public CsvToJsonTool() {
        super(
                "csv_to_json",
                "Convert RFC-4180-ish CSV into a JSON array. First row is used as headers by default.",
                schema(
                        requiredString("input"),
                        optionalString("delimiter"),
                        optionalBoolean("hasHeader")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = required(arguments, "input").asText();
        char delimiter = parseDelimiter(optionalText(arguments, "delimiter", ","));
        boolean hasHeader = optionalBooleanValue(arguments, "hasHeader", true);
        List<List<String>> rows = CsvCodec.parse(input, delimiter);
        if (rows.isEmpty()) {
            return pretty(context, context.objectMapper().createArrayNode());
        }
        List<String> header;
        int startIndex;
        if (hasHeader) {
            header = rows.get(0);
            startIndex = 1;
        } else {
            header = new java.util.ArrayList<>();
            for (int index = 0; index < rows.get(0).size(); index++) {
                header.add("col" + (index + 1));
            }
            startIndex = 0;
        }
        ArrayNode array = context.objectMapper().createArrayNode();
        for (int rowIndex = startIndex; rowIndex < rows.size(); rowIndex++) {
            List<String> row = rows.get(rowIndex);
            ObjectNode node = context.objectMapper().createObjectNode();
            for (int colIndex = 0; colIndex < header.size(); colIndex++) {
                String value = colIndex < row.size() ? row.get(colIndex) : "";
                node.put(header.get(colIndex), value);
            }
            array.add(node);
        }
        return pretty(context, array);
    }

    private static char parseDelimiter(String input) {
        if (input.length() != 1) {
            throw new IllegalArgumentException("delimiter must be exactly one character");
        }
        return input.charAt(0);
    }
}
