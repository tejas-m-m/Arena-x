package com.arenax.android.model;

import java.util.ArrayList;
import java.util.List;

/** Domain models for the native ARENA X Android application. */
public final class ArenaModels {
    private ArenaModels() {}

    public static class SportConfig {
        public String id, name, scoreUnit;
        public List<Integer> increments = new ArrayList<>();
        public List<String> periods = new ArrayList<>();
        public List<String> quickEvents = new ArrayList<>();
        public List<String> positions = new ArrayList<>();
        public SportConfig(String id, String name, String scoreUnit, List<Integer> increments, List<String> periods, List<String> quickEvents, List<String> positions) {
            this.id = id; this.name = name; this.scoreUnit = scoreUnit;
            this.increments = new ArrayList<>(increments);
            this.periods = new ArrayList<>(periods);
            this.quickEvents = new ArrayList<>(quickEvents);
            this.positions = new ArrayList<>(positions);
        }
    }

    public static class Venue {
        public String id, name, location, status;
        public int capacity;
        public List<String> sports = new ArrayList<>();
        public Venue(String id, String name, String location, int capacity, List<String> sports, String status) {
            this.id = id; this.name = name; this.location = location; this.capacity = capacity;
            this.sports = new ArrayList<>(sports); this.status = status;
        }
    }

    public static class Tournament {
        public String id, name, sport, format, status, startDate, endDate, regDeadline, venueId, description;
        public int maxTeams;
        public boolean featured;
        public Tournament(String id, String name, String sport, String format, String status, String startDate, String endDate, String regDeadline, int maxTeams, String venueId, boolean featured, String description) {
            this.id = id; this.name = name; this.sport = sport; this.format = format; this.status = status;
            this.startDate = startDate; this.endDate = endDate; this.regDeadline = regDeadline;
            this.maxTeams = maxTeams; this.venueId = venueId; this.featured = featured; this.description = description;
        }
    }

    public static class Team {
        public String id, name, shortCode, color, sport, captain, tournamentId;
        public Team(String id, String name, String shortCode, String color, String sport, String captain, String tournamentId) {
            this.id = id; this.name = name; this.shortCode = shortCode; this.color = color;
            this.sport = sport; this.captain = captain; this.tournamentId = tournamentId;
        }
    }

    public static class Player {
        public String id, name, teamId, sport, jersey, position, status;
        public Player(String id, String name, String teamId, String sport, String jersey, String position, String status) {
            this.id = id; this.name = name; this.teamId = teamId; this.sport = sport;
            this.jersey = jersey; this.position = position; this.status = status;
        }
    }

    public static class MatchEvent {
        public String time, text;
        public MatchEvent(String time, String text) { this.time = time; this.text = text; }
    }

    public static class MatchFixture {
        public String id, tournamentId, sport, round, teamAId, teamBId, status, date, time, venueId, period;
        public int slot, scoreA, scoreB, elapsedSec;
        public List<MatchEvent> events = new ArrayList<>();
        public MatchFixture(String id, String tournamentId, String sport, String round, int slot, String teamAId, String teamBId,
                            int scoreA, int scoreB, String status, String date, String time, String venueId, String period, int elapsedSec, List<MatchEvent> events) {
            this.id = id; this.tournamentId = tournamentId; this.sport = sport; this.round = round; this.slot = slot;
            this.teamAId = teamAId; this.teamBId = teamBId; this.scoreA = scoreA; this.scoreB = scoreB;
            this.status = status; this.date = date; this.time = time; this.venueId = venueId; this.period = period;
            this.elapsedSec = elapsedSec;
            if (events != null) this.events = new ArrayList<>(events);
        }
    }

    public static class ActivityLog {
        public String id, text, time, type;
        public ActivityLog(String id, String text, String time, String type) {
            this.id = id; this.text = text; this.time = time; this.type = type;
        }
    }

    public static class AppSettings {
        public String theme = "obsidian";
        public String activeRole = "Admin";
        public String orgName = "Metro Athletics League";
        public String userName = "Alex Rivera";
        public String userEmail = "alex.rivera@arenax.sports";
    }

    public static class StandingRow {
        public Team team;
        public int played, won, drawn, lost, scored, conceded, diff, points;
        public List<String> form = new ArrayList<>();
        public StandingRow(Team team) { this.team = team; }
    }
}
