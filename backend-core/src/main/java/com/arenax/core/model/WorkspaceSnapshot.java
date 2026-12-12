package com.arenax.core.model;

import java.util.ArrayList;
import java.util.List;

/** Complete serializable workspace snapshot matching the ARENA X JSON schema. */
public class WorkspaceSnapshot {
    private AppSettings meta = new AppSettings();
    private List<SportConfig> sports = new ArrayList<>();
    private List<Venue> venues = new ArrayList<>();
    private List<Tournament> tournaments = new ArrayList<>();
    private List<Team> teams = new ArrayList<>();
    private List<Player> players = new ArrayList<>();
    private List<MatchFixture> matches = new ArrayList<>();
    private List<ActivityLog> activity = new ArrayList<>();
    private List<NotificationItem> notifications = new ArrayList<>();

    public AppSettings getMeta() { return meta; }
    public void setMeta(AppSettings meta) { this.meta = meta; }
    public List<SportConfig> getSports() { return sports; }
    public void setSports(List<SportConfig> sports) { this.sports = sports; }
    public List<Venue> getVenues() { return venues; }
    public void setVenues(List<Venue> venues) { this.venues = venues; }
    public List<Tournament> getTournaments() { return tournaments; }
    public void setTournaments(List<Tournament> tournaments) { this.tournaments = tournaments; }
    public List<Team> getTeams() { return teams; }
    public void setTeams(List<Team> teams) { this.teams = teams; }
    public List<Player> getPlayers() { return players; }
    public void setPlayers(List<Player> players) { this.players = players; }
    public List<MatchFixture> getMatches() { return matches; }
    public void setMatches(List<MatchFixture> matches) { this.matches = matches; }
    public List<ActivityLog> getActivity() { return activity; }
    public void setActivity(List<ActivityLog> activity) { this.activity = activity; }
    public List<NotificationItem> getNotifications() { return notifications; }
    public void setNotifications(List<NotificationItem> notifications) { this.notifications = notifications; }
}
