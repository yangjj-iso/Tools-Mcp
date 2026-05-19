package com.example.tools.mcp.builtin.text;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.optionalString;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;

/** Compute a unified line-based diff between two text blobs. */
public final class DiffTextTool extends AbstractToolPlugin {

    public DiffTextTool() {
        super(
                "diff_text",
                "Produce a unified diff between two text blobs (line based, configurable context).",
                schema(
                        requiredString("left"),
                        requiredString("right"),
                        optionalInteger("context"),
                        optionalString("leftLabel"),
                        optionalString("rightLabel")
                )
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String left = required(arguments, "left").asText();
        String right = required(arguments, "right").asText();
        int contextSize = clamp(optionalInt(arguments, "context", 3), 0, 100);
        String leftLabel = optionalText(arguments, "leftLabel", "a");
        String rightLabel = optionalText(arguments, "rightLabel", "b");

        String[] a = left.split("\n", -1);
        String[] b = right.split("\n", -1);
        List<Edit> edits = diff(a, b);
        return buildUnifiedDiff(a, b, edits, contextSize, leftLabel, rightLabel);
    }

    private record Edit(int aStart, int aEnd, int bStart, int bEnd) { }

    private static List<Edit> diff(String[] a, String[] b) {
        int n = a.length;
        int m = b.length;
        int[][] lcs = new int[n + 1][m + 1];
        for (int i = n - 1; i >= 0; i--) {
            for (int j = m - 1; j >= 0; j--) {
                lcs[i][j] = a[i].equals(b[j]) ? lcs[i + 1][j + 1] + 1
                        : Math.max(lcs[i + 1][j], lcs[i][j + 1]);
            }
        }
        List<Edit> result = new ArrayList<>();
        int i = 0;
        int j = 0;
        while (i < n && j < m) {
            if (a[i].equals(b[j])) {
                i++;
                j++;
            } else {
                int aStart = i;
                int bStart = j;
                while (i < n && j < m && !a[i].equals(b[j])) {
                    if (lcs[i + 1][j] >= lcs[i][j + 1]) {
                        i++;
                    } else {
                        j++;
                    }
                }
                result.add(new Edit(aStart, i, bStart, j));
            }
        }
        if (i < n || j < m) {
            result.add(new Edit(i, n, j, m));
        }
        return result;
    }

    private static String buildUnifiedDiff(String[] a, String[] b, List<Edit> edits, int contextSize,
                                           String leftLabel, String rightLabel) {
        if (edits.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("--- ").append(leftLabel).append('\n');
        sb.append("+++ ").append(rightLabel).append('\n');

        List<int[]> hunks = new ArrayList<>();
        for (Edit e : edits) {
            int aStart = Math.max(0, e.aStart - contextSize);
            int aEnd = Math.min(a.length, e.aEnd + contextSize);
            int bStart = Math.max(0, e.bStart - contextSize);
            int bEnd = Math.min(b.length, e.bEnd + contextSize);
            if (!hunks.isEmpty()) {
                int[] last = hunks.get(hunks.size() - 1);
                if (aStart <= last[1] && bStart <= last[3]) {
                    last[1] = Math.max(last[1], aEnd);
                    last[3] = Math.max(last[3], bEnd);
                    continue;
                }
            }
            hunks.add(new int[]{aStart, aEnd, bStart, bEnd});
        }

        for (int[] hunk : hunks) {
            int aStart = hunk[0];
            int aEnd = hunk[1];
            int bStart = hunk[2];
            int bEnd = hunk[3];
            sb.append(String.format("@@ -%d,%d +%d,%d @@%n",
                    aEnd == aStart ? aStart : aStart + 1, aEnd - aStart,
                    bEnd == bStart ? bStart : bStart + 1, bEnd - bStart));
            int i = aStart;
            int j = bStart;
            while (i < aEnd || j < bEnd) {
                if (i < aEnd && j < bEnd && a[i].equals(b[j])) {
                    sb.append(' ').append(a[i]).append('\n');
                    i++;
                    j++;
                } else if (i < aEnd && (j >= bEnd || !containsMatch(a[i], b, j, bEnd))) {
                    sb.append('-').append(a[i]).append('\n');
                    i++;
                } else if (j < bEnd) {
                    sb.append('+').append(b[j]).append('\n');
                    j++;
                }
            }
        }
        return sb.toString();
    }

    private static boolean containsMatch(String line, String[] b, int from, int to) {
        for (int k = from; k < to; k++) {
            if (b[k].equals(line)) {
                return true;
            }
        }
        return false;
    }
}
