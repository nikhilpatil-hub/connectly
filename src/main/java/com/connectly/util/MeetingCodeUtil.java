package com.connectly.util;

import java.security.SecureRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MeetingCodeUtil {
    private static final String CHARS = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final SecureRandom RNG = new SecureRandom();
    private static final Pattern CODE_FROM_URL = Pattern.compile("/(?:meet|lobby)/([A-Za-z0-9_-]{3,40})");

    private MeetingCodeUtil() {}

    /** Generates a clean Zoom/Meet-style code like "k7p-m4xr-9bn". */
    public static String generate() {
        return randomPart(3) + "-" + randomPart(4) + "-" + randomPart(3);
    }

    private static String randomPart(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(CHARS.charAt(RNG.nextInt(CHARS.length())));
        }
        return sb.toString();
    }

    /** Extracts a sanitized meeting code from either a raw code or a full invite URL. */
    public static String normalize(String input) {
        if (input == null) return "";
        String trimmed = input.trim();
        Matcher m = CODE_FROM_URL.matcher(trimmed);
        if (m.find()) {
            return m.group(1).toLowerCase();
        }
        int lastSlash = trimmed.lastIndexOf('/');
        if (lastSlash >= 0 && lastSlash < trimmed.length() - 1) {
            trimmed = trimmed.substring(lastSlash + 1);
        }
        int q = trimmed.indexOf('?');
        if (q >= 0) trimmed = trimmed.substring(0, q);
        return trimmed.toLowerCase().replaceAll("[^a-z0-9_-]", "");
    }

    public static boolean isValid(String code) {
        return code != null && code.matches("^[a-z0-9_-]{3,40}$");
    }
}
