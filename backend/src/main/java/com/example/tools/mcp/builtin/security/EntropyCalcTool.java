package com.example.tools.mcp.builtin.security;

import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.HashMap;
import java.util.Map;

/** Compute Shannon entropy of an input string. */
public final class EntropyCalcTool extends AbstractToolPlugin {

    public EntropyCalcTool() {
        super(
                "entropy_calc",
                "Compute the Shannon entropy of the input. Mode = chars (default) or bytes.",
                schema(requiredString("input"), optionalString("mode"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = required(arguments, "input").asText();
        String mode = optionalText(arguments, "mode", "chars").toLowerCase();
        Map<Integer, Integer> counts = new HashMap<>();
        int total;
        if (mode.equals("bytes")) {
            byte[] bytes = input.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            total = bytes.length;
            for (byte b : bytes) {
                counts.merge(b & 0xff, 1, Integer::sum);
            }
        } else {
            total = input.length();
            for (int index = 0; index < input.length(); index++) {
                counts.merge((int) input.charAt(index), 1, Integer::sum);
            }
        }
        double entropy = 0;
        if (total > 0) {
            for (int count : counts.values()) {
                double p = (double) count / total;
                entropy -= p * (Math.log(p) / Math.log(2));
            }
        }
        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("mode", mode);
        output.put("length", total);
        output.put("uniqueSymbols", counts.size());
        output.put("entropyBitsPerSymbol", round4(entropy));
        output.put("entropyBitsTotal", round4(entropy * total));
        return pretty(context, output);
    }

    private static double round4(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
