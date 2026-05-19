package com.example.tools.mcp.builtin.ops;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.TreeSet;

/** Parse a 5-field cron expression and produce the next N firing times. */
public final class CronParseTool extends AbstractToolPlugin {

    public CronParseTool() {
        super(
                "cron_parse",
                "Parse a 5-field cron expression (m h dom mon dow) and produce the next N firing times.",
                schema(
                        requiredString("expression"),
                        optionalInteger("count"),
                        optionalString("zone"),
                        optionalString("from")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String expression = requiredText(arguments, "expression");
        int count = clamp(optionalInt(arguments, "count", 5), 1, 50);
        ZoneId zone = ZoneId.of(optionalText(arguments, "zone", "Asia/Shanghai"));
        String fromInput = optionalText(arguments, "from", "");
        ZonedDateTime from = fromInput.isBlank()
                ? ZonedDateTime.now(zone)
                : LocalDateTime.parse(fromInput).atZone(zone);

        String[] parts = expression.trim().split("\\s+");
        if (parts.length != 5) {
            throw new IllegalArgumentException("Cron expression must have 5 fields (got " + parts.length + ")");
        }
        Set<Integer> minutes = parseField(parts[0], 0, 59);
        Set<Integer> hours = parseField(parts[1], 0, 23);
        Set<Integer> days = parseField(parts[2], 1, 31);
        Set<Integer> months = parseField(parts[3], 1, 12);
        Set<Integer> dows = parseDayOfWeek(parts[4]);

        ObjectNode output = context.objectMapper().createObjectNode();
        output.put("expression", expression);
        output.put("zone", zone.getId());
        output.put("from", DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(from));
        ArrayNode times = context.objectMapper().createArrayNode();

        ZonedDateTime candidate = from.withSecond(0).withNano(0).plusMinutes(1);
        int safety = 0;
        while (times.size() < count) {
            safety++;
            if (safety > 366 * 24 * 60) {
                break;
            }
            if (!months.contains(candidate.getMonthValue())) {
                candidate = candidate.plusMonths(1).withDayOfMonth(1).withHour(0).withMinute(0);
                continue;
            }
            if (!days.contains(candidate.getDayOfMonth())) {
                candidate = candidate.plusDays(1).withHour(0).withMinute(0);
                continue;
            }
            int isoDayOfWeek = candidate.getDayOfWeek().getValue();
            int cronDow = isoDayOfWeek == 7 ? 0 : isoDayOfWeek;
            if (!dows.contains(cronDow)) {
                candidate = candidate.plusDays(1).withHour(0).withMinute(0);
                continue;
            }
            if (!hours.contains(candidate.getHour())) {
                candidate = candidate.plusHours(1).withMinute(0);
                continue;
            }
            if (!minutes.contains(candidate.getMinute())) {
                candidate = candidate.plusMinutes(1);
                continue;
            }
            times.add(DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(candidate));
            candidate = candidate.plusMinutes(1);
        }
        output.set("nextTimes", times);
        return pretty(context, output);
    }

    private static Set<Integer> parseField(String field, int min, int max) {
        Set<Integer> values = new TreeSet<>();
        for (String piece : field.split(",")) {
            int step = 1;
            String body = piece;
            int slashIndex = piece.indexOf('/');
            if (slashIndex >= 0) {
                step = Integer.parseInt(piece.substring(slashIndex + 1));
                body = piece.substring(0, slashIndex);
            }
            int rangeStart;
            int rangeEnd;
            if (body.equals("*")) {
                rangeStart = min;
                rangeEnd = max;
            } else if (body.contains("-")) {
                String[] range = body.split("-", 2);
                rangeStart = Integer.parseInt(range[0]);
                rangeEnd = Integer.parseInt(range[1]);
            } else {
                rangeStart = Integer.parseInt(body);
                rangeEnd = rangeStart;
            }
            if (rangeStart < min || rangeEnd > max || rangeStart > rangeEnd) {
                throw new IllegalArgumentException("Cron field value out of range: " + piece);
            }
            for (int value = rangeStart; value <= rangeEnd; value += step) {
                values.add(value);
            }
        }
        return values;
    }

    private static Set<Integer> parseDayOfWeek(String field) {
        String normalized = field
                .replace("SUN", "0").replace("MON", "1").replace("TUE", "2").replace("WED", "3")
                .replace("THU", "4").replace("FRI", "5").replace("SAT", "6");
        Set<Integer> raw = parseField(normalized, 0, 7);
        Set<Integer> normalizedSet = new TreeSet<>();
        for (Integer value : raw) {
            normalizedSet.add(value == 7 ? 0 : value);
        }
        return normalizedSet;
    }
}
