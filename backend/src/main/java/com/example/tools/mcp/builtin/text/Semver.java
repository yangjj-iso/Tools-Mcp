package com.example.tools.mcp.builtin.text;

import java.util.regex.Pattern;

/** Shared SemVer 2.0.0 utilities. */
final class Semver {

    static final Pattern PATTERN = Pattern.compile(
            "^(?<major>0|[1-9]\\d*)\\.(?<minor>0|[1-9]\\d*)\\.(?<patch>0|[1-9]\\d*)"
                    + "(?:-(?<prerelease>(?:0|[1-9]\\d*|\\d*[a-zA-Z-][0-9a-zA-Z-]*)"
                    + "(?:\\.(?:0|[1-9]\\d*|\\d*[a-zA-Z-][0-9a-zA-Z-]*))*))?"
                    + "(?:\\+(?<buildmetadata>[0-9a-zA-Z-]+(?:\\.[0-9a-zA-Z-]+)*))?$");

    private Semver() {
    }

    static int compare(String a, String b) {
        var ma = PATTERN.matcher(a.trim());
        var mb = PATTERN.matcher(b.trim());
        if (!ma.matches() || !mb.matches()) {
            throw new IllegalArgumentException("invalid SemVer string");
        }
        int cmp = Integer.compare(Integer.parseInt(ma.group("major")), Integer.parseInt(mb.group("major")));
        if (cmp != 0) {
            return cmp;
        }
        cmp = Integer.compare(Integer.parseInt(ma.group("minor")), Integer.parseInt(mb.group("minor")));
        if (cmp != 0) {
            return cmp;
        }
        cmp = Integer.compare(Integer.parseInt(ma.group("patch")), Integer.parseInt(mb.group("patch")));
        if (cmp != 0) {
            return cmp;
        }
        String pa = ma.group("prerelease");
        String pb = mb.group("prerelease");
        if (pa == null && pb == null) {
            return 0;
        }
        if (pa == null) {
            return 1;
        }
        if (pb == null) {
            return -1;
        }
        String[] partsA = pa.split("\\.");
        String[] partsB = pb.split("\\.");
        int len = Math.min(partsA.length, partsB.length);
        for (int i = 0; i < len; i++) {
            cmp = comparePrereleasePart(partsA[i], partsB[i]);
            if (cmp != 0) {
                return cmp;
            }
        }
        return Integer.compare(partsA.length, partsB.length);
    }

    private static int comparePrereleasePart(String a, String b) {
        boolean aNum = a.matches("\\d+");
        boolean bNum = b.matches("\\d+");
        if (aNum && bNum) {
            return Long.compare(Long.parseLong(a), Long.parseLong(b));
        }
        if (aNum) {
            return -1;
        }
        if (bNum) {
            return 1;
        }
        return a.compareTo(b);
    }
}
