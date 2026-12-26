package com.connectly.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileSecurityUtilTest {

    @TempDir
    Path tempDir;

    @Test
    void allowsSafeDocumentAndImageExtensions() {
        assertTrue(FileSecurityUtil.isAllowedFile("diagram.png", 1024));
        assertTrue(FileSecurityUtil.isAllowedFile("slides.pdf", 2048));
        assertTrue(FileSecurityUtil.isAllowedFile("notes.docx", 512));
        assertTrue(FileSecurityUtil.isAllowedFile("archive.zip", 4096));
    }

    @Test
    void blocksExecutableXssAndOversizedFiles() {
        assertFalse(FileSecurityUtil.isAllowedFile("shell.jsp", 100));
        assertFalse(FileSecurityUtil.isAllowedFile("payload.html", 100));
        assertFalse(FileSecurityUtil.isAllowedFile("xss.svg", 100));
        assertFalse(FileSecurityUtil.isAllowedFile("malware.exe", 100));
        assertFalse(FileSecurityUtil.isAllowedFile("script.sh", 100));
        assertFalse(FileSecurityUtil.isAllowedFile("empty.pdf", 0));
        assertFalse(FileSecurityUtil.isAllowedFile("huge.pdf", FileSecurityUtil.DEFAULT_MAX_BYTES + 1));
    }

    @Test
    void preventsDirectoryTraversalAndSanitizesNames() {
        assertEquals("passwd", FileSecurityUtil.sanitizeOriginalName("../../etc/passwd"));
        assertEquals("report.pdf", FileSecurityUtil.sanitizeOriginalName("C:\\Users\\demo\\report.pdf"));

        String stored = FileSecurityUtil.generateStoredFilename("architecture.png");
        assertTrue(stored.matches("^[a-f0-9]{32}\\.png$"));
        assertNotNull(FileSecurityUtil.resolveSafePath(tempDir, stored));

        assertNull(FileSecurityUtil.resolveSafePath(tempDir, "../../etc/passwd"));
        assertNull(FileSecurityUtil.resolveSafePath(tempDir, "nested/file.png"));
        assertNull(FileSecurityUtil.resolveSafePath(tempDir, "evil.jsp"));
    }

    @Test
    void formatsHumanReadableSizes() {
        assertEquals("512 B", FileSecurityUtil.formatSize(512));
        assertEquals("2.0 KB", FileSecurityUtil.formatSize(2048));
        assertEquals("1.50 MB", FileSecurityUtil.formatSize(1572864));
    }
}
