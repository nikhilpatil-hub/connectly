package com.connectly.model;

import java.sql.Timestamp;

public class MeetingHistory {
    private int id;
    private int userId;
    private Integer meetingId;
    private String meetingCode;
    private String meetingTitle;
    private String role;
    private Timestamp joinedAt;
    private Timestamp leftAt;
    private int durationSeconds;
    private int messageCount;

    public MeetingHistory() {}

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public Integer getMeetingId() { return meetingId; }
    public void setMeetingId(Integer meetingId) { this.meetingId = meetingId; }

    public String getMeetingCode() { return meetingCode; }
    public void setMeetingCode(String meetingCode) { this.meetingCode = meetingCode; }

    public String getMeetingTitle() { return meetingTitle != null && !meetingTitle.isBlank() ? meetingTitle : "Video Meeting"; }
    public void setMeetingTitle(String meetingTitle) { this.meetingTitle = meetingTitle; }

    public String getRole() { return role != null ? role : "PARTICIPANT"; }
    public void setRole(String role) { this.role = role; }

    public Timestamp getJoinedAt() { return joinedAt; }
    public void setJoinedAt(Timestamp joinedAt) { this.joinedAt = joinedAt; }

    public Timestamp getLeftAt() { return leftAt; }
    public void setLeftAt(Timestamp leftAt) { this.leftAt = leftAt; }

    public int getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(int durationSeconds) { this.durationSeconds = durationSeconds; }

    public int getMessageCount() { return messageCount; }
    public void setMessageCount(int messageCount) { this.messageCount = messageCount; }

    public String getFormattedDuration() {
        if (durationSeconds <= 0) return "< 1 min";
        int hrs = durationSeconds / 3600;
        int mins = (durationSeconds % 3600) / 60;
        int secs = durationSeconds % 60;
        if (hrs > 0) return String.format("%dh %dm", hrs, mins);
        if (mins > 0) return String.format("%dm %ds", mins, secs);
        return secs + "s";
    }
}
