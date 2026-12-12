package com.arenax.core.model;

/** Operational alert displayed in the header notification popover. */
public class NotificationItem {
    private String id;
    private String title;
    private String desc;
    private String time;
    private boolean read;
    private String page;

    public NotificationItem() {}

    public NotificationItem(String id, String title, String desc, String time, boolean read, String page) {
        this.id = id;
        this.title = title;
        this.desc = desc;
        this.time = time;
        this.read = read;
        this.page = page;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDesc() { return desc; }
    public void setDesc(String desc) { this.desc = desc; }
    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public String getPage() { return page; }
    public void setPage(String page) { this.page = page; }
}
