package com.connectly.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ValidationUtilTest {

    @Test
    void validatesEmailsAndUsernames() {
        assertTrue(ValidationUtil.isValidEmail("nikhil@connectly.app"));
        assertFalse(ValidationUtil.isValidEmail("invalid-email"));
        assertTrue(ValidationUtil.isValidUsername("nikhil_patil.99"));
        assertFalse(ValidationUtil.isValidUsername("ab"));
        assertFalse(ValidationUtil.isValidUsername("bad user!"));
    }

    @Test
    void preventsOpenRedirectAttacks() {
        assertEquals("/connectly/home", ValidationUtil.safeRedirectPath("//evil.com/phish", "/connectly", "/connectly/home"));
        assertEquals("/connectly/home", ValidationUtil.safeRedirectPath("https://evil.com", "/connectly", "/connectly/home"));
        assertEquals("/connectly/history", ValidationUtil.safeRedirectPath("/history", "/connectly", "/connectly/home"));
        assertEquals("/connectly/meet/abc-1234-xyz", ValidationUtil.safeRedirectPath("/connectly/meet/abc-1234-xyz", "/connectly", "/connectly/home"));
    }

    @Test
    void neutralizesCsvFormulaInjection() {
        assertEquals("\"'=cmd|' /C calc'!A0\"", ValidationUtil.sanitizeCsvCell("=cmd|' /C calc'!A0"));
        assertEquals("\"'+SUM(1,2)\"", ValidationUtil.sanitizeCsvCell("+SUM(1,2)"));
        assertEquals("\"'-2+3\"", ValidationUtil.sanitizeCsvCell("-2+3"));
        assertEquals("\"'@IMPORTXML\"", ValidationUtil.sanitizeCsvCell("@IMPORTXML"));
        assertEquals("\"Hello \"\"World\"\"\"", ValidationUtil.sanitizeCsvCell("Hello \"World\""));
    }

    @Test
    void escapesIcsTextProperly() {
        assertEquals("Line1\\nLine2\\; comma\\, slash\\\\", ValidationUtil.escapeIcsText("Line1\nLine2; comma, slash\\"));
    }
}
