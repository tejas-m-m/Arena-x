package com.arenax.core.model;

/** Competition entity representing a tournament or league season. */
public class Tournament {
    private String id;
    private String name;
    private String sport;
    private String format;
    private String status;
    private String startDate;
    private String endDate;
    private String regDeadline;
    private int maxTeams;
    private String venueId;
    private boolean featured;
    private String description;

    public Tournament() {}

    public Tournament(String id, String name, String sport, String format, String status,
                      String startDate, String endDate, String regDeadline, int maxTeams,
                      String venueId, boolean featured, String description) {
        this.id = id;
        this.name = name;
        this.sport = sport;
        this.format = format;
        this.status = status;
        this.startDate = startDate;
        this.endDate = endDate;
        this.regDeadline = regDeadline;
        this.maxTeams = maxTeams;
        this.venueId = venueId;
        this.featured = featured;
        this.description = description;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSport() { return sport; }
    public void setSport(String sport) { this.sport = sport; }
    public String getFormat() { return format; }
    public void setFormat(String format) { this.format = format; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }
    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate; }
    public String getRegDeadline() { return regDeadline; }
    public void setRegDeadline(String regDeadline) { this.regDeadline = regDeadline; }
    public int getMaxTeams() { return maxTeams; }
    public void setMaxTeams(int maxTeams) { this.maxTeams = maxTeams; }
    public String getVenueId() { return venueId; }
    public void setVenueId(String venueId) { this.venueId = venueId; }
    public boolean isFeatured() { return featured; }
    public void setFeatured(boolean featured) { this.featured = featured; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
