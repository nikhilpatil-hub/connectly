package com.connectly.model;

import java.sql.Timestamp;

public class Meeting {
    private int id;
    private String meetingCode;
    private String title;
    private String description;
    private Integer hostUserId;
    private String hostName;
    private String passcode;
    private boolean locked;
    private boolean waitingRoom;
    private boolean active;
    private Timestamp scheduledAt;
    private Timestamp endedAt;
    private Timestamp createdAt;
    private int messageCount;

    public Meeting() {}

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getMeetingCode() { return meetingCode; }
    public void setMeetingCode(String meetingCode) { this.meetingCode = meetingCode; }

    public String getTitle() { return title != null && !title.isBlank() ? title : "Video Meeting"; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description != null ? description : ""; }
    public void setDescription(String description) { this.description = description; }

    public Integer getHostUserId() { return hostUserId; }
    public void setHostUserId(Integer hostUserId) { this.hostUserId = hostUserId; }

    public String getHostName() { return hostName != null ? hostName : "Host"; }
    public void setHostName(String hostName) { this.hostName = hostName; }

    public String getPasscode() { return passcode; }
    public void setPasscode(String passcode) { this.passcode = passcode; }

    public boolean isPasscodeProtected() { return passcode != null && !passcode.isBlank(); }

    public boolean isLocked() { return locked; }
    public void setLocked(boolean locked) { this.locked = locked; }

    public boolean isWaitingRoom() { return waitingRoom; }
    public void setWaitingRoom(boolean waitingRoom) { this.waitingRoom = waitingRoom; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public Timestamp getScheduledAt() { return scheduledAt; }
    public void setScheduledAt(Timestamp scheduledAt) { this.scheduledAt = scheduledAt; }

    public Timestamp getEndedAt() { return endedAt; }
    public void setEndedAt(Timestamp endedAt) { this.endedAt = endedAt; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public int getMessageCount() { return messageCount; }
    public void setMessageCount(int messageCount) { this.messageCount = messageCount; }
}
