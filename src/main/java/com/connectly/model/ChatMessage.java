package com.connectly.model;

import com.connectly.util.FileSecurityUtil;

import java.sql.Timestamp;
import java.text.SimpleDateFormat;

public class ChatMessage {
    private int id;
    private String meetingCode;
    private Integer senderUserId;
    private String senderName;
    private String recipientName;
    private String messageType;
    private String content;
    private String attachmentName;
    private String attachmentStoredName;
    private String attachmentMime;
    private Long attachmentSize;
    private Timestamp createdAt;

    public ChatMessage() {}

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getMeetingCode() { return meetingCode; }
    public void setMeetingCode(String meetingCode) { this.meetingCode = meetingCode; }

    public Integer getSenderUserId() { return senderUserId; }
    public void setSenderUserId(Integer senderUserId) { this.senderUserId = senderUserId; }

    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }

    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }

    public boolean isPrivate() { return recipientName != null && !recipientName.isBlank(); }

    public String getMessageType() { return messageType != null ? messageType : "CHAT"; }
    public void setMessageType(String messageType) { this.messageType = messageType; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getAttachmentName() { return attachmentName; }
    public void setAttachmentName(String attachmentName) { this.attachmentName = attachmentName; }

    public String getAttachmentStoredName() { return attachmentStoredName; }
    public void setAttachmentStoredName(String attachmentStoredName) { this.attachmentStoredName = attachmentStoredName; }

    public String getAttachmentMime() { return attachmentMime; }
    public void setAttachmentMime(String attachmentMime) { this.attachmentMime = attachmentMime; }

    public Long getAttachmentSize() { return attachmentSize; }
    public void setAttachmentSize(Long attachmentSize) { this.attachmentSize = attachmentSize; }

    public boolean hasAttachment() {
        return attachmentStoredName != null && !attachmentStoredName.isBlank();
    }

    public boolean isImageAttachment() {
        return attachmentMime != null && attachmentMime.toLowerCase().startsWith("image/");
    }

    public String getFormattedAttachmentSize() {
        return attachmentSize != null && attachmentSize > 0 ? FileSecurityUtil.formatSize(attachmentSize) : "";
    }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public String getFormattedTime() {
        if (createdAt == null) return "";
        return new SimpleDateFormat("hh:mm a").format(createdAt);
    }

    public String getFormattedDateTime() {
        if (createdAt == null) return "";
        return new SimpleDateFormat("dd MMM yyyy, hh:mm a").format(createdAt);
    }
}
