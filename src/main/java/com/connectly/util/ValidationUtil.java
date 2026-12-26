package com.connectly.util;

import java.util.regex.Pattern;

public final class ValidationUtil {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_.-]{3,40}$");

    private static final String[] AVATAR_COLORS = {
            "#f97316", "#3b82f6", "#10b981", "#8b5cf6", "#ec4899", "#06b6d4", "#eab308", "#ef4444"
    };

    private ValidationUtil() {}

    public static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    public static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    public static boolean isValidEmail(String email) {
        return email != null && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static boolean isValidUsername(String username) {
        return username != null && USERNAME_PATTERN.matcher(username.trim()).matches();
    }

    public static String pickAvatarColor(String seed) {
        if (seed == null || seed.isEmpty()) return AVATAR_COLORS[0];
        return AVATAR_COLORS[Math.abs(seed.hashCode()) % AVATAR_COLORS.length];
    }

    public static String safeRedirectPath(String path, String contextPath, String fallback) {
        if (path == null || path.isBlank()) return fallback;
        String trimmed = path.trim();
        if (!trimmed.startsWith("/") || trimmed.startsWith("//")) return fallback;
        if (contextPath != null && !contextPath.isEmpty() && trimmed.startsWith(contextPath)) {
            return trimmed;
        }
        return (contextPath != null ? contextPath : "") + trimmed;
    }

    public static String escapeCsvOrTxt(String s) {
        return s == null ? "" : s.replace("\r", "");
    }

    /** Neutralizes spreadsheet formula injection (=, +, -, @, tab) and RFC-4180 quotes CSV values. */
    public static String sanitizeCsvCell(String s) {
        if (s == null) return "\"\"";
        String clean = s.replace("\r", " ").replace("\n", " ");
        if (!clean.isEmpty()) {
            char first = clean.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t') {
                clean = "'" + clean;
            }
        }
        return "\"" + clean.replace("\"", "\"\"") + "\"";
    }

    /** Escapes text values for RFC 5545 (.ics) calendar invites. */
    public static String escapeIcsText(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r", "")
                .replace("\n", "\\n");
    }
}
