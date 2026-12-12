package com.arenax.core.model;

import java.util.ArrayList;
import java.util.List;

/** Computed leaderboard standing row derived from completed fixtures. */
public class StandingRow {
    private Team team;
    private int played;
    private int won;
    private int drawn;
    private int lost;
    private int scored;
    private int conceded;
    private int diff;
    private int points;
    private List<String> form = new ArrayList<>();

    public StandingRow() {}

    public StandingRow(Team team) {
        this.team = team;
    }

    public Team getTeam() { return team; }
    public void setTeam(Team team) { this.team = team; }
    public int getPlayed() { return played; }
    public void setPlayed(int played) { this.played = played; }
    public int getWon() { return won; }
    public void setWon(int won) { this.won = won; }
    public int getDrawn() { return drawn; }
    public void setDrawn(int drawn) { this.drawn = drawn; }
    public int getLost() { return lost; }
    public void setLost(int lost) { this.lost = lost; }
    public int getScored() { return scored; }
    public void setScored(int scored) { this.scored = scored; }
    public int getConceded() { return conceded; }
    public void setConceded(int conceded) { this.conceded = conceded; }
    public int getDiff() { return diff; }
    public void setDiff(int diff) { this.diff = diff; }
    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }
    public List<String> getForm() { return form; }
    public void setForm(List<String> form) { this.form = form; }
}
