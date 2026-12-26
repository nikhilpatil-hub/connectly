package com.connectly.model;

import java.sql.Timestamp;

public class User {
    private int id;
    private String name;
    private String username;
    private String email;
    private String passwordHash;
    private String avatarColor;
    private String bio;
    private Timestamp createdAt;

    public User() {}

    public User(int id, String name, String username, String email, String avatarColor, String bio, Timestamp createdAt) {
        this.id = id;
        this.name = name;
        this.username = username;
        this.email = email;
        this.avatarColor = avatarColor;
        this.bio = bio;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getAvatarColor() { return avatarColor != null && !avatarColor.isBlank() ? avatarColor : "#f97316"; }
    public void setAvatarColor(String avatarColor) { this.avatarColor = avatarColor; }

    public String getBio() { return bio != null ? bio : ""; }
    public void setBio(String bio) { this.bio = bio; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public String getInitials() {
        String source = (name != null && !name.isBlank()) ? name.trim() : (username != null ? username.trim() : "U");
        String[] parts = source.split("\\s+");
        if (parts.length >= 2) {
            return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
        }
        return source.substring(0, Math.min(2, source.length())).toUpperCase();
    }
}
