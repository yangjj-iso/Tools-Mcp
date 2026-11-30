package com.example.tools.mcp.builtin.ops;

import static com.example.tools.spi.ToolSchemas.optionalBoolean;
import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Random;

/** Generate a retry / backoff plan (constant / linear / exponential, optional jitter). */
public final class RetryPlanTool extends AbstractToolPlugin {

    public RetryPlanTool() {
        super(
                "retry_plan",
                "Generate a retry schedule with constant/linear/exponential backoff, optional jitter, and a max cap.",
                schema(
                        optionalInteger("attempts"),
                        optionalInteger("baseMs"),
                        optionalInteger("capMs"),
                        optionalString("strategy"),
                        optionalString("jitter"),
                        optionalBoolean("includeImmediate"),
                        optionalInteger("seed")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        int attempts = clamp(optionalInt(arguments, "attempts", 5), 1, 200);
        int baseMs = clamp(optionalInt(arguments, "baseMs", 200), 1, 600_000);
        int capMs = clamp(optionalInt(arguments, "capMs", 30_000), baseMs, 24 * 60 * 60 * 1000);
        String strategy = optionalText(arguments, "strategy", "exponential").toLowerCase();
        String jitter = optionalText(arguments, "jitter", "full").toLowerCase();
        boolean includeImmediate = optionalBooleanValue(arguments, "includeImmediate", true);
        long seed = (long) optionalInt(arguments, "seed", 0);
        Random rng = seed == 0 ? new Random() : new Random(seed);

        ObjectNode out = context.objectMapper().createObjectNode();
        out.put("attempts", attempts);
        out.put("baseMs", baseMs);
        out.put("capMs", capMs);
        out.put("strategy", strategy);
        out.put("jitter", jitter);
        ArrayNode delays = out.putArray("delaysMs");
        ArrayNode cumulative = out.putArray("cumulativeMs");
        long sum = 0;
        for (int i = 0; i < attempts; i++) {
            long ideal;
            if (i == 0 && includeImmediate) {
                ideal = 0;
            } else {
                int n = includeImmediate ? i - 1 : i;
                ideal = switch (strategy) {
                    case "constant", "fixed" -> baseMs;
                    case "linear" -> (long) baseMs * (n + 1);
                    case "exponential", "expo" -> (long) baseMs << Math.min(n, 30);
                    default -> throw new IllegalArgumentException(
                            "strategy must be constant / linear / exponential");
                };
                ideal = Math.min(ideal, capMs);
            }
            long delay = applyJitter(ideal, jitter, baseMs, rng);
            delay = Math.max(0, Math.min(delay, capMs));
            delays.add(delay);
            sum += delay;
            cumulative.add(sum);
        }
        out.put("totalMs", sum);
        return pretty(context, out);
    }

    private static long applyJitter(long ideal, String jitter, long baseMs, Random rng) {
        if (ideal == 0) {
            return 0;
        }
        return switch (jitter) {
            case "none" -> ideal;
            case "full" -> (long) (rng.nextDouble() * ideal);
            case "equal" -> ideal / 2 + (long) (rng.nextDouble() * (ideal / 2.0));
            case "decorrelated" -> Math.min(ideal, baseMs + (long) (rng.nextDouble() * ideal * 3));
            default -> throw new IllegalArgumentException("jitter must be none / full / equal / decorrelated");
        };
    }
}
