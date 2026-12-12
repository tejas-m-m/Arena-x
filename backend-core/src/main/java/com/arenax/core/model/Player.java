package com.arenax.core.model;

/** Athlete profile registered to a club or unassigned pool. */
public class Player {
    private String id;
    private String name;
    private String teamId;
    private String sport;
    private String jersey;
    private String position;
    private String status;

    public Player() {}

    public Player(String id, String name, String teamId, String sport, String jersey, String position, String status) {
        this.id = id;
        this.name = name;
        this.teamId = teamId;
        this.sport = sport;
        this.jersey = jersey;
        this.position = position;
        this.status = status;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTeamId() { return teamId; }
    public void setTeamId(String teamId) { this.teamId = teamId; }
    public String getSport() { return sport; }
    public void setSport(String sport) { this.sport = sport; }
    public String getJersey() { return jersey; }
    public void setJersey(String jersey) { this.jersey = jersey; }
    public String getPosition() { return position; }
    public void setPosition(String position) { this.position = position; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
