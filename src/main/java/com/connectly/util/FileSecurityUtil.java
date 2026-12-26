package com.connectly.util;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Security helper for multipart chat file uploads & downloads.
 * Enforces extension allowlist, blocks executable/XSS extensions (e.g., .jsp, .html, .svg, .exe),
 * generates UUID storage names, and guarantees canonical path containment (prevents path traversal).
 */
public final class FileSecurityUtil {
    public static final long DEFAULT_MAX_BYTES = 10L * 1024L * 1024L; // 10 MB

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "gif", "webp",
            "pdf", "txt", "csv",
            "doc", "docx", "xls", "xlsx", "ppt", "pptx", "zip"
    );

    private static final Set<String> INLINE_IMAGE_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "gif", "webp"
    );

    private static final Map<String, String> SAFE_MIME_BY_EXT = Map.ofEntries(
            Map.entry("png", "image/png"),
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("gif", "image/gif"),
            Map.entry("webp", "image/webp"),
            Map.entry("pdf", "application/pdf"),
            Map.entry("txt", "text/plain; charset=UTF-8"),
            Map.entry("csv", "text/csv; charset=UTF-8"),
            Map.entry("doc", "application/msword"),
            Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            Map.entry("xls", "application/vnd.ms-excel"),
            Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            Map.entry("ppt", "application/vnd.ms-powerpoint"),
            Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
            Map.entry("zip", "application/zip")
    );

    private FileSecurityUtil() {}

    public static Path getUploadDirectory() {
        String configured = ConfigUtil.get("upload.dir", "");
        Path dir = !configured.isBlank()
                ? Paths.get(configured)
                : Paths.get(System.getProperty("java.io.tmpdir"), "connectly-uploads");
        return dir.toAbsolutePath().normalize();
    }

    public static long getMaxUploadBytes() {
        String val = ConfigUtil.get("upload.max_bytes", String.valueOf(DEFAULT_MAX_BYTES));
        try {
            long parsed = Long.parseLong(val.trim());
            return parsed > 0 ? parsed : DEFAULT_MAX_BYTES;
        } catch (NumberFormatException e) {
            return DEFAULT_MAX_BYTES;
        }
    }

    public static String sanitizeOriginalName(String submittedName) {
        if (submittedName == null) return "file";
        // Strip any directory separators (both Unix and Windows)
        String base = submittedName.replace('\\', '/');
        int idx = base.lastIndexOf('/');
        if (idx >= 0) base = base.substring(idx + 1);
        base = base.replaceAll("[\\r\\n\"<>|:*?]", "_").trim();
        if (base.isEmpty()) return "file";
        return base.length() > 180 ? base.substring(base.length() - 180) : base;
    }

    public static String extractExtension(String filename) {
        String clean = sanitizeOriginalName(filename);
        int dot = clean.lastIndexOf('.');
        if (dot < 0 || dot == clean.length() - 1) return "";
        return clean.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static boolean isAllowedFile(String filename, long sizeBytes) {
        if (sizeBytes <= 0 || sizeBytes > getMaxUploadBytes()) return false;
        String ext = extractExtension(filename);
        return ALLOWED_EXTENSIONS.contains(ext);
    }

    public static boolean isSafeImageExtension(String ext) {
        return ext != null && INLINE_IMAGE_EXTENSIONS.contains(ext.toLowerCase(Locale.ROOT));
    }

    public static String safeMimeForExtension(String ext) {
        if (ext == null) return "application/octet-stream";
        return SAFE_MIME_BY_EXT.getOrDefault(ext.toLowerCase(Locale.ROOT), "application/octet-stream");
    }

    public static String generateStoredFilename(String originalFilename) {
        String ext = extractExtension(originalFilename);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("Disallowed file extension: " + ext);
        }
        return UUID.randomUUID().toString().replace("-", "") + "." + ext;
    }

    /** Strictly validates storedName is a flat UUID-style filename contained inside uploadDir. */
    public static Path resolveSafePath(Path uploadDir, String storedName) {
        if (storedName == null || !storedName.matches("^[a-f0-9]{32}\\.[a-z0-9]{2,5}$")) {
            return null;
        }
        Path normalizedBase = uploadDir.toAbsolutePath().normalize();
        Path resolved = normalizedBase.resolve(storedName).normalize();
        if (!resolved.startsWith(normalizedBase)) {
            return null;
        }
        return resolved;
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.ROOT, "%.2f MB", bytes / (1024.0 * 1024.0));
    }
}
