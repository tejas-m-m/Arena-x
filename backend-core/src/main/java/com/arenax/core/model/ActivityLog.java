package com.arenax.core.model;

/** Audit timeline entry surfaced in the Command Center activity feed. */
public class ActivityLog {
    private String id;
    private String text;
    private String time;
    private String type;

    public ActivityLog() {}

    public ActivityLog(String id, String text, String time, String type) {
        this.id = id;
        this.text = text;
        this.time = time;
        this.type = type;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
}
