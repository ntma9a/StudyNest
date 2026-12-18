package com.example.studynest.model;

/**
 * Model đại diện cho một nhiệm vụ / ghi chú ôn tập lưu trong SQLite (bảng tasks).
 */
public class TaskItem {
    public static final String PRIORITY_HIGH = "HIGH";
    public static final String PRIORITY_MEDIUM = "MEDIUM";
    public static final String PRIORITY_LOW = "LOW";

    public static final String CATEGORY_STUDY = "STUDY";
    public static final String CATEGORY_OTHER = "OTHER";

    private long id;
    private String remoteId;
    private String userId;
    private String title;
    private String dueDate; // yyyy-MM-dd
    private String dueTime; // HH:mm
    private String priority;
    private String category;
    private boolean done;

    public TaskItem(long id, String userId, String title, String dueDate, String dueTime, String priority, boolean done) {
        this(id, "", userId, title, dueDate, dueTime, priority, CATEGORY_STUDY, done);
    }

    public TaskItem(long id, String userId, String title, String dueDate, String dueTime,
                    String priority, String category, boolean done) {
        this(id, "", userId, title, dueDate, dueTime, priority, category, done);
    }

    public TaskItem(long id, String remoteId, String userId, String title, String dueDate, String dueTime,
                    String priority, String category, boolean done) {
        this.id = id;
        this.remoteId = remoteId == null ? "" : remoteId;
        this.userId = userId;
        this.title = title;
        this.dueDate = dueDate;
        this.dueTime = dueTime;
        this.priority = priority;
        this.category = category == null || category.trim().isEmpty() ? CATEGORY_STUDY : category;
        this.done = done;
    }

    public long getId() {
        return id;
    }

    public String getRemoteId() {
        return remoteId;
    }

    public void setRemoteId(String remoteId) {
        this.remoteId = remoteId == null ? "" : remoteId;
    }

    public String getUserId() {
        return userId;
    }

    public String getTitle() {
        return title;
    }

    public String getDueDate() {
        return dueDate;
    }

    public String getDueTime() {
        return dueTime;
    }

    public String getPriority() {
        return priority;
    }

    public String getCategory() {
        return category;
    }

    public boolean isDone() {
        return done;
    }

    public void setDone(boolean done) {
        this.done = done;
    }
}
