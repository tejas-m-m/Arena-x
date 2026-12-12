package com.arenax.core.model;

/** Persistent workspace preferences, organization metadata, and active RBAC role. */
public class AppSettings {
    private boolean isModified;
    private String theme = "obsidian";
    private boolean sidebarCollapsed;
    private String activeRole = "Admin";
    private String orgName = "Metro Athletics League";
    private String userName = "Alex Rivera";
    private String userEmail = "alex.rivera@arenax.sports";
    private boolean hideQuickStart;

    public AppSettings() {}

    public boolean isModified() { return isModified; }
    public void setModified(boolean modified) { isModified = modified; }
    public String getTheme() { return theme; }
    public void setTheme(String theme) { this.theme = theme; }
    public boolean isSidebarCollapsed() { return sidebarCollapsed; }
    public void setSidebarCollapsed(boolean sidebarCollapsed) { this.sidebarCollapsed = sidebarCollapsed; }
    public String getActiveRole() { return activeRole; }
    public void setActiveRole(String activeRole) { this.activeRole = activeRole; }
    public String getOrgName() { return orgName; }
    public void setOrgName(String orgName) { this.orgName = orgName; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }
    public boolean isHideQuickStart() { return hideQuickStart; }
    public void setHideQuickStart(boolean hideQuickStart) { this.hideQuickStart = hideQuickStart; }
}
