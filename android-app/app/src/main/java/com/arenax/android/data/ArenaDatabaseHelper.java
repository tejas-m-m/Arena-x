package com.arenax.android.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.arenax.android.model.ArenaModels.*;
import com.google.gson.Gson;

import java.util.List;

/**
 * Native Android SQLiteOpenHelper managing schema creation, foreign-key enforcement,
 * versioned migrations, and initial ARENA X seed data.
 */
public class ArenaDatabaseHelper extends SQLiteOpenHelper {
    public static final String DATABASE_NAME = "arenax_mobile.db";
    public static final int DATABASE_VERSION = 1;
    private static final Gson GSON = new Gson();

    public ArenaDatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS app_meta (meta_key TEXT PRIMARY KEY, meta_value TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS sports (id TEXT PRIMARY KEY, name TEXT NOT NULL UNIQUE, score_unit TEXT NOT NULL, increments_json TEXT NOT NULL, periods_json TEXT NOT NULL, quick_events_json TEXT NOT NULL, positions_json TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS venues (id TEXT PRIMARY KEY, name TEXT NOT NULL, location TEXT NOT NULL, capacity INTEGER NOT NULL DEFAULT 1000, sports_json TEXT NOT NULL, status TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS tournaments (id TEXT PRIMARY KEY, name TEXT NOT NULL UNIQUE, sport TEXT NOT NULL, format TEXT NOT NULL, status TEXT NOT NULL, start_date TEXT, end_date TEXT, reg_deadline TEXT, max_teams INTEGER NOT NULL DEFAULT 8, venue_id TEXT REFERENCES venues(id) ON DELETE SET NULL, featured INTEGER NOT NULL DEFAULT 0, description TEXT)");
        db.execSQL("CREATE TABLE IF NOT EXISTS teams (id TEXT PRIMARY KEY, name TEXT NOT NULL UNIQUE, short_code TEXT NOT NULL, color TEXT NOT NULL, sport TEXT NOT NULL, captain TEXT NOT NULL, tournament_id TEXT REFERENCES tournaments(id) ON DELETE SET NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS players (id TEXT PRIMARY KEY, name TEXT NOT NULL, team_id TEXT REFERENCES teams(id) ON DELETE SET NULL, sport TEXT NOT NULL, jersey TEXT, position TEXT NOT NULL, status TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS matches (id TEXT PRIMARY KEY, tournament_id TEXT NOT NULL REFERENCES tournaments(id) ON DELETE CASCADE, sport TEXT NOT NULL, round TEXT NOT NULL, slot INTEGER NOT NULL DEFAULT 1, team_a_id TEXT REFERENCES teams(id) ON DELETE SET NULL, team_b_id TEXT REFERENCES teams(id) ON DELETE SET NULL, score_a INTEGER NOT NULL DEFAULT 0, score_b INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL, match_date TEXT, match_time TEXT, venue_id TEXT REFERENCES venues(id) ON DELETE SET NULL, period TEXT, elapsed_sec INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS match_events (id INTEGER PRIMARY KEY AUTOINCREMENT, match_id TEXT NOT NULL REFERENCES matches(id) ON DELETE CASCADE, event_time TEXT NOT NULL, event_text TEXT NOT NULL, created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS activity_logs (id TEXT PRIMARY KEY, text TEXT NOT NULL, time_label TEXT NOT NULL, type TEXT NOT NULL, created_at INTEGER NOT NULL)");
        seedIfEmpty(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Reserved for future additive migrations
    }

    public void resetSeedData(SQLiteDatabase db) {
        db.beginTransaction();
        try {
            db.delete("match_events", null, null);
            db.delete("matches", null, null);
            db.delete("players", null, null);
            db.delete("teams", null, null);
            db.delete("tournaments", null, null);
            db.delete("venues", null, null);
            db.delete("sports", null, null);
            db.delete("activity_logs", null, null);
            db.delete("app_meta", null, null);
            seedIfEmpty(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private void seedIfEmpty(SQLiteDatabase db) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM sports", null)) {
            if (c.moveToFirst() && c.getInt(0) > 0) return;
        }

        String[][] metas = {
            {"theme", "obsidian"}, {"activeRole", "Admin"},
            {"orgName", "Metro Athletics League"}, {"userName", "Alex Rivera"},
            {"userEmail", "alex.rivera@arenax.sports"}
        };
        for (String[] m : metas) {
            ContentValues cv = new ContentValues();
            cv.put("meta_key", m[0]); cv.put("meta_value", m[1]);
            db.insert("app_meta", null, cv);
        }

        List<SportConfig> sports = List.of(
            new SportConfig("football", "Football", "Goals", List.of(1), List.of("1st Half", "Halftime", "2nd Half", "Extra Time", "Full Time"), List.of("Goal", "Yellow Card", "Substitution", "Corner"), List.of("Forward", "Midfielder", "Defender", "Goalkeeper")),
            new SportConfig("cricket", "Cricket", "Runs", List.of(1, 4, 6), List.of("Innings 1", "Innings Break", "Innings 2", "Super Over", "Full Time"), List.of("Boundary (4)", "Six (6)", "Wicket", "Maiden Over"), List.of("Batsman", "Bowler", "All-Rounder", "Wicketkeeper")),
            new SportConfig("basketball", "Basketball", "Points", List.of(1, 2, 3), List.of("Q1", "Q2", "Halftime", "Q3", "Q4", "Final"), List.of("3-Pointer", "Dunk / Layup", "Foul", "Timeout"), List.of("Point Guard", "Shooting Guard", "Small Forward", "Power Forward", "Center")),
            new SportConfig("volleyball", "Volleyball", "Points", List.of(1), List.of("Set 1", "Set 2", "Set 3", "Set 4", "Set 5", "Final"), List.of("Ace", "Spike Kill", "Block", "Timeout"), List.of("Setter", "Outside Hitter", "Middle Blocker", "Libero")),
            new SportConfig("badminton", "Badminton", "Points", List.of(1), List.of("Game 1", "Game 2", "Game 3", "Final"), List.of("Smash Winner", "Net Shot", "Service Fault"), List.of("Singles", "Doubles Specialist", "Mixed Doubles")),
            new SportConfig("tennis", "Tennis", "Games", List.of(1), List.of("Set 1", "Set 2", "Set 3", "Final"), List.of("Ace", "Break Point", "Double Fault"), List.of("Singles", "Doubles"))
        );
        for (SportConfig s : sports) {
            ContentValues cv = new ContentValues();
            cv.put("id", s.id); cv.put("name", s.name); cv.put("score_unit", s.scoreUnit);
            cv.put("increments_json", GSON.toJson(s.increments));
            cv.put("periods_json", GSON.toJson(s.periods));
            cv.put("quick_events_json", GSON.toJson(s.quickEvents));
            cv.put("positions_json", GSON.toJson(s.positions));
            db.insert("sports", null, cv);
        }

        List<Venue> venues = List.of(
            new Venue("v1", "Apex National Arena", "Central Sports District", 12500, List.of("Football", "Cricket"), "In Use"),
            new Venue("v2", "Velocity Indoor Court", "North Complex, Hall B", 3200, List.of("Basketball", "Volleyball", "Badminton"), "Available"),
            new Venue("v3", "Summit Grandstand Turf", "East Wing Pavilion", 6800, List.of("Football", "Tennis"), "Available"),
            new Venue("v4", "Crestline Cricket Oval", "South Parklands", 9400, List.of("Cricket"), "Available"),
            new Venue("v5", "Horizon Racquet Center", "West Gate", 1800, List.of("Badminton", "Tennis"), "Maintenance")
        );
        for (Venue v : venues) {
            ContentValues cv = new ContentValues();
            cv.put("id", v.id); cv.put("name", v.name); cv.put("location", v.location);
            cv.put("capacity", v.capacity); cv.put("sports_json", GSON.toJson(v.sports)); cv.put("status", v.status);
            db.insert("venues", null, cv);
        }

        List<Tournament> tournaments = List.of(
            new Tournament("t1", "Apex Champions Cup 2026", "Football", "Single Elimination", "Active", "2026-12-05", "2026-12-20", "2026-12-01", 8, "v1", true, "Premier 8-club knockout championship featuring top regional football squads under floodlights."),
            new Tournament("t2", "Metro Premier T20 Series", "Cricket", "League", "Active", "2026-12-08", "2026-12-28", "2026-12-04", 6, "v4", false, "High-tempo evening T20 league with live ball-by-ball run tracking and automated standings."),
            new Tournament("t3", "Winter Hardwood Classic", "Basketball", "Double Elimination", "Registration Open", "2026-12-18", "2026-12-30", "2026-12-15", 8, "v2", false, "5v5 indoor basketball tournament featuring full Upper & Lower bracket progression."),
            new Tournament("t4", "City Shuttle Open", "Badminton", "Round Robin", "Upcoming", "2027-01-06", "2027-01-12", "2026-12-29", 8, "v2", false, "Open singles and doubles round-robin championship at Velocity Indoor Court.")
        );
        for (Tournament t : tournaments) {
            ContentValues cv = new ContentValues();
            cv.put("id", t.id); cv.put("name", t.name); cv.put("sport", t.sport); cv.put("format", t.format);
            cv.put("status", t.status); cv.put("start_date", t.startDate); cv.put("end_date", t.endDate);
            cv.put("reg_deadline", t.regDeadline); cv.put("max_teams", t.maxTeams); cv.put("venue_id", t.venueId);
            cv.put("featured", t.featured ? 1 : 0); cv.put("description", t.description);
            db.insert("tournaments", null, cv);
        }

        List<Team> teams = List.of(
            new Team("tm1", "Solaris FC", "SOL", "#EA4C10", "Football", "Marcus Vance", "t1"),
            new Team("tm2", "Ironclad United", "ICU", "#0284C7", "Football", "Liam Chen", "t1"),
            new Team("tm3", "Vanguard Athletic", "VAN", "#16A34A", "Football", "Mateo Silva", "t1"),
            new Team("tm4", "Northstar Rovers", "NSR", "#9333EA", "Football", "Noah Brooks", "t1"),
            new Team("tm5", "Kestrel City", "KES", "#DC2626", "Football", "Julian Cole", "t1"),
            new Team("tm6", "Meridian Sporting", "MER", "#0D9488", "Football", "Daniel Park", "t1"),
            new Team("tm7", "Titan Strikers", "TIT", "#CA8A04", "Football", "Owen Patel", "t1"),
            new Team("tm8", "Obsidian Eleven", "OBS", "#475569", "Football", "Lucas Grant", "t1"),
            new Team("tm9", "Deccan Royals", "DEC", "#EA4C10", "Cricket", "Rohan Mehta", "t2"),
            new Team("tm10", "Bengaluru Blazers", "BLZ", "#DC2626", "Cricket", "Arjun Nair", "t2"),
            new Team("tm11", "Coastal Titans", "CST", "#0284C7", "Cricket", "Vikram Rao", "t2"),
            new Team("tm12", "Highland Knights", "HLK", "#16A34A", "Cricket", "Kabir Sharma", "t2"),
            new Team("tm13", "Skyline Hoops", "SKY", "#4F46E5", "Basketball", "Devon Carter", "t3"),
            new Team("tm14", "Metro Sparks", "MSP", "#DB2777", "Basketball", "Elena Torres", "t3")
        );
        for (Team tm : teams) {
            ContentValues cv = new ContentValues();
            cv.put("id", tm.id); cv.put("name", tm.name); cv.put("short_code", tm.shortCode);
            cv.put("color", tm.color); cv.put("sport", tm.sport); cv.put("captain", tm.captain); cv.put("tournament_id", tm.tournamentId);
            db.insert("teams", null, cv);
        }

        List<Player> players = List.of(
            new Player("p1", "Marcus Vance", "tm1", "Football", "9", "Forward", "Verified"),
            new Player("p2", "Ethan Morales", "tm1", "Football", "1", "Goalkeeper", "Verified"),
            new Player("p3", "Liam Chen", "tm2", "Football", "10", "Midfielder", "Verified"),
            new Player("p4", "Mateo Silva", "tm3", "Football", "7", "Forward", "Verified"),
            new Player("p5", "Noah Brooks", "tm4", "Football", "4", "Defender", "Verified"),
            new Player("p6", "Julian Cole", "tm5", "Football", "11", "Forward", "Pending"),
            new Player("p7", "Daniel Park", "tm6", "Football", "8", "Midfielder", "Verified"),
            new Player("p8", "Owen Patel", "tm7", "Football", "14", "Forward", "Verified"),
            new Player("p9", "Rohan Mehta", "tm9", "Cricket", "18", "Batsman", "Verified"),
            new Player("p10", "Arjun Nair", "tm10", "Cricket", "45", "All-Rounder", "Verified"),
            new Player("p11", "Vikram Rao", "tm11", "Cricket", "23", "Bowler", "Verified"),
            new Player("p12", "Kabir Sharma", "tm12", "Cricket", "7", "Wicketkeeper", "Verified"),
            new Player("p13", "Devon Carter", "tm13", "Basketball", "3", "Point Guard", "Verified"),
            new Player("p14", "Elena Torres", "tm14", "Basketball", "21", "Shooting Guard", "Verified")
        );
        for (Player p : players) {
            ContentValues cv = new ContentValues();
            cv.put("id", p.id); cv.put("name", p.name); cv.put("team_id", p.teamId);
            cv.put("sport", p.sport); cv.put("jersey", p.jersey); cv.put("position", p.position); cv.put("status", p.status);
            db.insert("players", null, cv);
        }

        List<MatchFixture> matches = List.of(
            new MatchFixture("m1", "t1", "Football", "Quarterfinal", 1, "tm1", "tm2", 3, 1, "Completed", "2026-12-06", "18:00", "v1", "Full Time", 5400, List.of(new MatchEvent("14:00", "Goal — Marcus Vance (SOL)"), new MatchEvent("41:00", "Goal — Liam Chen (ICU)"), new MatchEvent("67:00", "Goal — Marcus Vance (SOL)"))),
            new MatchFixture("m2", "t1", "Football", "Quarterfinal", 2, "tm3", "tm4", 2, 0, "Completed", "2026-12-07", "20:00", "v3", "Full Time", 5400, List.of(new MatchEvent("28:00", "Goal — Mateo Silva (VAN)"))),
            new MatchFixture("m3", "t1", "Football", "Quarterfinal", 3, "tm5", "tm6", 1, 2, "Completed", "2026-12-08", "18:30", "v1", "Full Time", 5400, List.of(new MatchEvent("74:00", "Goal — Daniel Park (MER)"))),
            new MatchFixture("m4", "t1", "Football", "Quarterfinal", 4, "tm7", "tm8", 2, 1, "Live", "2026-12-09", "16:00", "v1", "2nd Half", 3840, List.of(new MatchEvent("19:00", "Goal — Owen Patel (TIT)"), new MatchEvent("52:00", "Goal — Lucas Grant (OBS)"), new MatchEvent("61:00", "Goal — Titan Strikers (TIT)"))),
            new MatchFixture("m5", "t1", "Football", "Semifinal", 1, "tm1", "tm3", 0, 0, "Scheduled", "2026-12-13", "19:00", "v1", "Not Started", 0, List.of()),
            new MatchFixture("m6", "t1", "Football", "Semifinal", 2, "tm6", null, 0, 0, "Scheduled", "2026-12-14", "19:00", "v1", "Not Started", 0, List.of()),
            new MatchFixture("m7", "t1", "Football", "Final", 1, null, null, 0, 0, "Scheduled", "2026-12-20", "20:00", "v1", "Not Started", 0, List.of()),
            new MatchFixture("m8", "t2", "Cricket", "League Match 1", 1, "tm9", "tm10", 174, 168, "Completed", "2026-12-08", "19:30", "v4", "Full Time", 7200, List.of(new MatchEvent("18:40", "Six (6) — Rohan Mehta (DEC)"))),
            new MatchFixture("m9", "t2", "Cricket", "League Match 2", 2, "tm11", "tm12", 142, 129, "Live", "2026-12-09", "15:30", "v4", "Innings 2", 4120, List.of(new MatchEvent("14:10", "Boundary (4) — Vikram Rao (CST)"), new MatchEvent("16:50", "Wicket — Coastal Titans (CST)"))),
            new MatchFixture("m10", "t2", "Cricket", "League Match 3", 3, "tm9", "tm11", 0, 0, "Scheduled", "2026-12-11", "19:30", "v4", "Not Started", 0, List.of()),
            new MatchFixture("m11", "t2", "Cricket", "League Match 4", 4, "tm10", "tm12", 0, 0, "Scheduled", "2026-12-12", "19:30", "v4", "Not Started", 0, List.of()),
            new MatchFixture("m12", "t3", "Basketball", "Opening Round", 1, "tm13", "tm14", 0, 0, "Scheduled", "2026-12-18", "18:00", "v2", "Not Started", 0, List.of())
        );
        long now = System.currentTimeMillis();
        for (MatchFixture m : matches) {
            ContentValues cv = new ContentValues();
            cv.put("id", m.id); cv.put("tournament_id", m.tournamentId); cv.put("sport", m.sport);
            cv.put("round", m.round); cv.put("slot", m.slot);
            if (m.teamAId != null) cv.put("team_a_id", m.teamAId);
            if (m.teamBId != null) cv.put("team_b_id", m.teamBId);
            cv.put("score_a", m.scoreA); cv.put("score_b", m.scoreB); cv.put("status", m.status);
            cv.put("match_date", m.date); cv.put("match_time", m.time); cv.put("venue_id", m.venueId);
            cv.put("period", m.period); cv.put("elapsed_sec", m.elapsedSec);
            db.insert("matches", null, cv);
            for (MatchEvent ev : m.events) {
                ContentValues evCv = new ContentValues();
                evCv.put("match_id", m.id); evCv.put("event_time", ev.time);
                evCv.put("event_text", ev.text); evCv.put("created_at", now++);
                db.insert("match_events", null, evCv);
            }
        }

        List<ActivityLog> logs = List.of(
            new ActivityLog("a1", "Live match in progress: Titan Strikers 2–1 Obsidian Eleven", "Just now", "live"),
            new ActivityLog("a2", "Meridian Sporting advanced to Apex Champions Cup Semifinals", "Yesterday", "result"),
            new ActivityLog("a3", "Deccan Royals defeated Bengaluru Blazers (174–168)", "Yesterday", "result"),
            new ActivityLog("a4", "Metro Sparks registered for Winter Hardwood Classic", "2 days ago", "team")
        );
        for (int i = 0; i < logs.size(); i++) {
            ActivityLog l = logs.get(i);
            ContentValues cv = new ContentValues();
            cv.put("id", l.id); cv.put("text", l.text); cv.put("time_label", l.time);
            cv.put("type", l.type); cv.put("created_at", now - (i * 1000L));
            db.insert("activity_logs", null, cv);
        }
    }
}
