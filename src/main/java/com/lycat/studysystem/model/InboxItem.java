package com.lycat.studysystem.model;

import java.time.LocalDateTime;
import java.util.UUID;

public class InboxItem {
    private String id;
    private String content; // Text content, can include image markdown links later
    private LocalDateTime timestamp;

    public InboxItem() {
        this.id = UUID.randomUUID().toString();
        this.timestamp = LocalDateTime.now();
    }

    public InboxItem(String content) {
        this();
        this.content = content;
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }

    @Override
    public String toString() {
        return content.length() > 50 ? content.substring(0, 47) + "..." : content;
    }
}
