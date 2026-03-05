package com.lycat.studysystem.model;

import java.time.LocalDate;
import java.util.UUID;

public class KnowledgeNode {
    private String id;
    private String parentId;
    private String title;
    private String contentFilePath;
    private LocalDate lastReviewDate;
    private int reviewIntervalDays;

    public KnowledgeNode() {
        this.id = UUID.randomUUID().toString();
        this.lastReviewDate = LocalDate.now();
        this.reviewIntervalDays = 0;
    }

    public KnowledgeNode(String title) {
        this();
        this.title = title;
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContentFilePath() { return contentFilePath; }
    public void setContentFilePath(String contentFilePath) { this.contentFilePath = contentFilePath; }
    public LocalDate getLastReviewDate() { return lastReviewDate; }
    public void setLastReviewDate(LocalDate lastReviewDate) { this.lastReviewDate = lastReviewDate; }
    public int getReviewIntervalDays() { return reviewIntervalDays; }
    public void setReviewIntervalDays(int reviewIntervalDays) { this.reviewIntervalDays = reviewIntervalDays; }

    @Override
    public String toString() { return title; }
}
