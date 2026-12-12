package com.arenax.core.model;

import java.util.ArrayList;
import java.util.List;

/** Scheduled, live, or completed fixture with scoreboard state and event timeline. */
public class MatchFixture {
    private String id;
    private String tournamentId;
    private String sport;
    private String round;
    private int slot;
    private String teamAId;
    private String teamBId;
    private int scoreA;
    private int scoreB;
    private String status;
    private String date;
    private String time;
    private String venueId;
    private String period;
    private int elapsedSec;
    private List<MatchEvent> events = new ArrayList<>();

    public MatchFixture() {}

    public MatchFixture(String id, String tournamentId, String sport, String round, int slot,
                        String teamAId, String teamBId, int scoreA, int scoreB, String status,
                        String date, String time, String venueId, String period, int elapsedSec,
                        List<MatchEvent> events) {
        this.id = id;
        this.tournamentId = tournamentId;
        this.sport = sport;
        this.round = round;
        this.slot = slot;
        this.teamAId = teamAId;
        this.teamBId = teamBId;
        this.scoreA = scoreA;
        this.scoreB = scoreB;
        this.status = status;
        this.date = date;
        this.time = time;
        this.venueId = venueId;
        this.period = period;
        this.elapsedSec = elapsedSec;
        if (events != null) this.events = new ArrayList<>(events);
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTournamentId() { return tournamentId; }
    public void setTournamentId(String tournamentId) { this.tournamentId = tournamentId; }
    public String getSport() { return sport; }
    public void setSport(String sport) { this.sport = sport; }
    public String getRound() { return round; }
    public void setRound(String round) { this.round = round; }
    public int getSlot() { return slot; }
    public void setSlot(int slot) { this.slot = slot; }
    public String getTeamAId() { return teamAId; }
    public void setTeamAId(String teamAId) { this.teamAId = teamAId; }
    public String getTeamBId() { return teamBId; }
    public void setTeamBId(String teamBId) { this.teamBId = teamBId; }
    public int getScoreA() { return scoreA; }
    public void setScoreA(int scoreA) { this.scoreA = scoreA; }
    public int getScoreB() { return scoreB; }
    public void setScoreB(int scoreB) { this.scoreB = scoreB; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }
    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }
    public String getVenueId() { return venueId; }
    public void setVenueId(String venueId) { this.venueId = venueId; }
    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }
    public int getElapsedSec() { return elapsedSec; }
    public void setElapsedSec(int elapsedSec) { this.elapsedSec = elapsedSec; }
    public List<MatchEvent> getEvents() { return events; }
    public void setEvents(List<MatchEvent> events) { this.events = events; }
}
