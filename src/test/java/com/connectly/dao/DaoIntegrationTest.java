package com.connectly.dao;

import com.connectly.model.ChatMessage;
import com.connectly.model.Meeting;
import com.connectly.model.User;
import com.connectly.util.DBConnection;
import com.connectly.util.PasswordUtil;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end JDBC + HikariCP integration tests using H2 in MySQL compatibility mode.
 */
class DaoIntegrationTest {

    private final UserDAO userDAO = new UserDAO();
    private final MeetingDAO meetingDAO = new MeetingDAO();
    private final MessageDAO messageDAO = new MessageDAO();

    @BeforeAll
    static void setupTestPool() {
        DBConnection.shutdown();
        System.setProperty("db.driver", "org.h2.Driver");
        System.setProperty("db.url", "jdbc:h2:mem:connectly_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1");
        System.setProperty("db.username", "sa");
        System.setProperty("db.password", "");
        System.setProperty("db.auto_init", "true");
    }

    @AfterAll
    static void tearDownPool() {
        DBConnection.shutdown();
        System.clearProperty("db.driver");
        System.clearProperty("db.url");
        System.clearProperty("db.username");
        System.clearProperty("db.password");
        System.clearProperty("db.auto_init");
    }

    @Test
    void seedsDemoUserAndVerifiesPassword() throws Exception {
        User demo = userDAO.findByUsernameOrEmail("demo");
        assertNotNull(demo);
        assertTrue(PasswordUtil.verify("demo1234", demo.getPasswordHash()));
        assertTrue(DBConnection.getPoolStats().contains("total="));
    }

    @Test
    void persistsMeetingsWaitingRoomHistoryAndAttendance() throws Exception {
        User host = userDAO.findByUsernameOrEmail("demo");
        assertNotNull(host);

        Meeting m = new Meeting();
        m.setMeetingCode("junit-room-1");
        m.setTitle("JUnit Architecture Review");
        m.setHostUserId(host.getId());
        m.setWaitingRoom(true);
        m.setActive(true);
        meetingDAO.create(m);

        Meeting loaded = meetingDAO.findByCode("junit-room-1");
        assertNotNull(loaded);
        assertTrue(loaded.isWaitingRoom());

        int historyId = meetingDAO.recordHistoryJoin(host.getId(), loaded, "HOST");
        assertTrue(historyId > 0);
        meetingDAO.recordHistoryLeave(historyId, 325);

        List<MeetingDAO.AttendanceRecord> attendance = meetingDAO.getAttendanceForMeeting("junit-room-1");
        assertEquals(1, attendance.size());
        assertEquals(325, attendance.get(0).getDurationSeconds());
    }

    @Test
    void persistsChatMessagesAndSecureAttachments() throws Exception {
        User host = userDAO.findByUsernameOrEmail("demo");
        ChatMessage cm = new ChatMessage();
        cm.setMeetingCode("junit-room-1");
        cm.setSenderUserId(host.getId());
        cm.setSenderName(host.getName());
        cm.setMessageType("FILE");
        cm.setContent("Architecture PDF");
        cm.setAttachmentName("architecture.pdf");
        cm.setAttachmentStoredName("0123456789abcdef0123456789abcdef.pdf");
        cm.setAttachmentMime("application/pdf");
        cm.setAttachmentSize(20480L);

        messageDAO.save(cm);
        assertTrue(cm.getId() > 0);

        ChatMessage found = messageDAO.findByStoredAttachment("0123456789abcdef0123456789abcdef.pdf");
        assertNotNull(found);
        assertEquals("architecture.pdf", found.getAttachmentName());
        assertFalse(found.isImageAttachment());
        assertTrue(messageDAO.getPublicTranscript("junit-room-1").size() >= 1);
    }
}
