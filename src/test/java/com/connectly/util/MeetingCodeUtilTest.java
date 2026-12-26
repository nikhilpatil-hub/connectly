package com.connectly.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MeetingCodeUtilTest {

    @Test
    void generatesValidZoomStyleCode() {
        String code = MeetingCodeUtil.generate();
        assertTrue(code.matches("^[a-z2-9]{3}-[a-z2-9]{4}-[a-z2-9]{3}$"), "Unexpected code format: " + code);
        assertTrue(MeetingCodeUtil.isValid(code));
    }

    @Test
    void normalizesInviteUrlsAndCodes() {
        assertEquals("abc-defg-hij", MeetingCodeUtil.normalize("https://connectly.app/lobby/ABC-DEFG-HIJ?ref=1"));
        assertEquals("welcome-room", MeetingCodeUtil.normalize("http://localhost:8080/meet/welcome-room"));
        assertEquals("team_sync", MeetingCodeUtil.normalize("  Team_Sync  "));
    }

    @Test
    void rejectsInvalidCodes() {
        assertFalse(MeetingCodeUtil.isValid(""));
        assertFalse(MeetingCodeUtil.isValid("ab"));
        assertFalse(MeetingCodeUtil.isValid("../admin"));
        assertFalse(MeetingCodeUtil.isValid("room with spaces"));
    }
}
