package com.arenax.core.model;

import com.google.gson.annotations.SerializedName;

/** Registered club or squad participating in tournaments. */
public class Team {
    private String id;
    private String name;
    @SerializedName("short")
    private String shortCode;
    private String color;
    private String sport;
    private String captain;
    private String tournamentId;

    public Team() {}

    public Team(String id, String name, String shortCode, String color, String sport, String captain, String tournamentId) {
        this.id = id;
        this.name = name;
        this.shortCode = shortCode;
        this.color = color;
        this.sport = sport;
        this.captain = captain;
        this.tournamentId = tournamentId;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getShortCode() { return shortCode; }
    public void setShortCode(String shortCode) { this.shortCode = shortCode; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public String getSport() { return sport; }
    public void setSport(String sport) { this.sport = sport; }
    public String getCaptain() { return captain; }
    public void setCaptain(String captain) { this.captain = captain; }
    public String getTournamentId() { return tournamentId; }
    public void setTournamentId(String tournamentId) { this.tournamentId = tournamentId; }
}
