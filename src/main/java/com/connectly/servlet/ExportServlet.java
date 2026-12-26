package com.connectly.servlet;

import com.connectly.dao.MeetingDAO;
import com.connectly.dao.MeetingDAO.AttendanceRecord;
import com.connectly.model.Meeting;
import com.connectly.util.MeetingCodeUtil;
import com.connectly.util.ValidationUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

/**
 * Exports RFC-4180 formula-safe CSV attendance reports and RFC-5545 (.ics) calendar invites.
 */
@WebServlet(urlPatterns = {"/attendance/*", "/calendar/*"})
public class ExportServlet extends HttpServlet {
    private final MeetingDAO meetingDAO = new MeetingDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String servletPath = req.getServletPath();
        String pathInfo = req.getPathInfo();
        String raw = pathInfo != null ? pathInfo.replaceFirst("^/", "") : "";
        if (raw.endsWith(".ics")) raw = raw.substring(0, raw.length() - 4);
        if (raw.endsWith(".csv")) raw = raw.substring(0, raw.length() - 4);

        String code = MeetingCodeUtil.normalize(raw);
        if (!MeetingCodeUtil.isValid(code)) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid meeting code.");
            return;
        }

        try {
            if ("/attendance".equals(servletPath)) {
                exportAttendanceCsv(code, resp);
            } else {
                exportCalendarIcs(req, code, resp);
            }
        } catch (SQLException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Export failed: " + e.getMessage());
        }
    }

    private void exportAttendanceCsv(String code, HttpServletResponse resp) throws SQLException, IOException {
        List<AttendanceRecord> rows = meetingDAO.getAttendanceForMeeting(code);
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

        resp.setContentType("text/csv; charset=UTF-8");
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("Content-Disposition", "attachment; filename=\"attendance-" + code + ".csv\"");

        try (PrintWriter out = resp.getWriter()) {
            out.println("Name,Username,Email,Role,Joined At,Left At,Duration (Seconds),Duration (Formatted)");
            for (AttendanceRecord r : rows) {
                int secs = Math.max(0, r.getDurationSeconds());
                String durFmt = secs >= 3600
                        ? String.format("%dh %dm %ds", secs / 3600, (secs % 3600) / 60, secs % 60)
                        : String.format("%dm %ds", secs / 60, secs % 60);
                out.printf("%s,%s,%s,%s,%s,%s,%d,%s%n",
                        ValidationUtil.sanitizeCsvCell(r.getUserName()),
                        ValidationUtil.sanitizeCsvCell(r.getUsername()),
                        ValidationUtil.sanitizeCsvCell(r.getEmail()),
                        ValidationUtil.sanitizeCsvCell(r.getRole()),
                        ValidationUtil.sanitizeCsvCell(r.getJoinedAt() != null ? fmt.format(r.getJoinedAt()) : ""),
                        ValidationUtil.sanitizeCsvCell(r.getLeftAt() != null ? fmt.format(r.getLeftAt()) : "Active / Unknown"),
                        secs,
                        ValidationUtil.sanitizeCsvCell(durFmt));
            }
        }
    }

    private void exportCalendarIcs(HttpServletRequest req, String code, HttpServletResponse resp) throws SQLException, IOException {
        Meeting m = meetingDAO.findByCode(code);
        if (m == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, "Meeting not found.");
            return;
        }

        Timestamp startTs = m.getScheduledAt() != null ? m.getScheduledAt() : new Timestamp(System.currentTimeMillis() + 3600_000L);
        Date start = new Date(startTs.getTime());
        Date end = new Date(startTs.getTime() + 3600_000L); // Default 1-hour slot

        SimpleDateFormat icsFmt = new SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'");
        icsFmt.setTimeZone(TimeZone.getTimeZone("UTC"));

        String scheme = req.getScheme();
        String host = req.getServerName();
        int port = req.getServerPort();
        String portPart = ((scheme.equals("http") && port == 80) || (scheme.equals("https") && port == 443)) ? "" : (":" + port);
        String joinUrl = scheme + "://" + host + portPart + req.getContextPath() + "/lobby/" + code;

        resp.setContentType("text/calendar; charset=UTF-8");
        resp.setHeader("Content-Disposition", "attachment; filename=\"connectly-" + code + ".ics\"");

        String desc = (m.getDescription().isBlank() ? "" : m.getDescription() + "\n\n")
                + "Join Meeting: " + joinUrl + "\nRoom Code: " + code
                + (m.isPasscodeProtected() ? "\nPasscode Protected: Yes" : "");

        try (PrintWriter out = resp.getWriter()) {
            out.print("BEGIN:VCALENDAR\r\n");
            out.print("VERSION:2.0\r\n");
            out.print("PRODID:-//Connectly//Classic Java Video Conferencing//EN\r\n");
            out.print("CALSCALE:GREGORIAN\r\n");
            out.print("METHOD:PUBLISH\r\n");
            out.print("BEGIN:VEVENT\r\n");
            out.print("UID:" + code + "@connectly.app\r\n");
            out.print("DTSTAMP:" + icsFmt.format(new Date()) + "\r\n");
            out.print("DTSTART:" + icsFmt.format(start) + "\r\n");
            out.print("DTEND:" + icsFmt.format(end) + "\r\n");
            out.print("SUMMARY:" + ValidationUtil.escapeIcsText("Connectly: " + m.getTitle()) + "\r\n");
            out.print("DESCRIPTION:" + ValidationUtil.escapeIcsText(desc) + "\r\n");
            out.print("URL:" + joinUrl + "\r\n");
            out.print("LOCATION:" + ValidationUtil.escapeIcsText(joinUrl) + "\r\n");
            out.print("END:VEVENT\r\n");
            out.print("END:VCALENDAR\r\n");
        }
    }
}
