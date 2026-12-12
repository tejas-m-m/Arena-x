package com.arenax.core.db;

import com.arenax.core.model.*;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.*;
import java.util.List;

/**
 * Manages SQLite connections, schema versioning via PRAGMA user_version,
 * foreign-key enforcement, transactions, and initial ARENA X seed data.
 */
public class DatabaseManager {
    public static final int SCHEMA_VERSION = 1;
    private static final Gson GSON = new GsonBuilder().create();

    private final String jdbcUrl;
    private final Path dbPath;

    @FunctionalInterface
    public interface SqlTask<T> {
        T run(Connection conn) throws SQLException;
    }

    public DatabaseManager() {
        this(defaultDbPath());
    }

    public DatabaseManager(Path dbPath) {
        this.dbPath = dbPath;
        if (dbPath != null) {
            try {
                Path parent = dbPath.getParent();
                if (parent != null) Files.createDirectories(parent);
            } catch (IOException e) {
                throw new IllegalStateException("Failed to create database directory for " + dbPath, e);
            }
            this.jdbcUrl = "jdbc:sqlite:" + dbPath.toAbsolutePath();
        } else {
            this.jdbcUrl = "jdbc:sqlite::memory:";
        }
        initialize();
    }

    public static Path defaultDbPath() {
        String custom = System.getProperty("arenax.db.path");
        if (custom != null && !custom.isBlank()) {
            return Paths.get(custom);
        }
        return Paths.get(System.getProperty("user.home"), ".arenax", "arenax.db");
    }

    public Path getDbPath() {
        return dbPath;
    }

    public Connection openConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON;");
            st.execute("PRAGMA busy_timeout = 5000;");
            if (dbPath != null) {
                st.execute("PRAGMA journal_mode = WAL;");
            }
        }
        return conn;
    }

    public <T> T inTransaction(SqlTask<T> task) {
        try (Connection conn = openConnection()) {
            boolean prevAuto = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                T result = task.run(conn);
                conn.commit();
                return result;
            } catch (Exception ex) {
                try { conn.rollback(); } catch (SQLException ignored) {}
                if (ex instanceof RuntimeException re) throw re;
                throw new IllegalStateException("Database transaction failed: " + ex.getMessage(), ex);
            } finally {
                try { conn.setAutoCommit(prevAuto); } catch (SQLException ignored) {}
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Database connection failed: " + e.getMessage(), e);
        }
    }

    public void initialize() {
        inTransaction(conn -> {
            int version = getUserVersion(conn);
            if (version < 1) {
                applyMigrationV1(conn);
                setUserVersion(conn, SCHEMA_VERSION);
            }
            seedIfEmpty(conn);
            return null;
        });
    }

    public int getSchemaVersion() {
        try (Connection conn = openConnection()) {
            return getUserVersion(conn);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private int getUserVersion(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("PRAGMA user_version;")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private void setUserVersion(Connection conn, int version) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA user_version = " + version + ";");
        }
    }

    private void applyMigrationV1(Connection conn) throws SQLException {
        String[] ddl = {
            """
            CREATE TABLE IF NOT EXISTS app_meta (
                meta_key TEXT PRIMARY KEY,
                meta_value TEXT NOT NULL
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS sports (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL UNIQUE,
                score_unit TEXT NOT NULL,
                increments_json TEXT NOT NULL,
                periods_json TEXT NOT NULL,
                quick_events_json TEXT NOT NULL,
                positions_json TEXT NOT NULL
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS venues (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                location TEXT NOT NULL,
                capacity INTEGER NOT NULL DEFAULT 1000,
                sports_json TEXT NOT NULL,
                status TEXT NOT NULL CHECK (status IN ('Available', 'In Use', 'Maintenance'))
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS tournaments (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL UNIQUE,
                sport TEXT NOT NULL,
                format TEXT NOT NULL,
                status TEXT NOT NULL,
                start_date TEXT,
                end_date TEXT,
                reg_deadline TEXT,
                max_teams INTEGER NOT NULL DEFAULT 8,
                venue_id TEXT REFERENCES venues(id) ON DELETE SET NULL,
                featured INTEGER NOT NULL DEFAULT 0,
                description TEXT
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS teams (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL UNIQUE,
                short_code TEXT NOT NULL,
                color TEXT NOT NULL,
                sport TEXT NOT NULL,
                captain TEXT NOT NULL,
                tournament_id TEXT REFERENCES tournaments(id) ON DELETE SET NULL
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS players (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                team_id TEXT REFERENCES teams(id) ON DELETE SET NULL,
                sport TEXT NOT NULL,
                jersey TEXT,
                position TEXT NOT NULL,
                status TEXT NOT NULL CHECK (status IN ('Verified', 'Pending'))
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS matches (
                id TEXT PRIMARY KEY,
                tournament_id TEXT NOT NULL REFERENCES tournaments(id) ON DELETE CASCADE,
                sport TEXT NOT NULL,
                round TEXT NOT NULL,
                slot INTEGER NOT NULL DEFAULT 1,
                team_a_id TEXT REFERENCES teams(id) ON DELETE SET NULL,
                team_b_id TEXT REFERENCES teams(id) ON DELETE SET NULL,
                score_a INTEGER NOT NULL DEFAULT 0,
                score_b INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL CHECK (status IN ('Scheduled', 'Live', 'Completed')),
                match_date TEXT,
                match_time TEXT,
                venue_id TEXT REFERENCES venues(id) ON DELETE SET NULL,
                period TEXT,
                elapsed_sec INTEGER NOT NULL DEFAULT 0
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS match_events (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                match_id TEXT NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
                event_time TEXT NOT NULL,
                event_text TEXT NOT NULL,
                created_at INTEGER NOT NULL
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS activity_logs (
                id TEXT PRIMARY KEY,
                text TEXT NOT NULL,
                time_label TEXT NOT NULL,
                type TEXT NOT NULL,
                created_at INTEGER NOT NULL
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS notifications (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                description TEXT NOT NULL,
                time_label TEXT NOT NULL,
                is_read INTEGER NOT NULL DEFAULT 0,
                target_page TEXT NOT NULL
            );
            """,
            "CREATE INDEX IF NOT EXISTS idx_teams_tournament ON teams(tournament_id);",
            "CREATE INDEX IF NOT EXISTS idx_players_team ON players(team_id);",
            "CREATE INDEX IF NOT EXISTS idx_matches_tournament ON matches(tournament_id);",
            "CREATE INDEX IF NOT EXISTS idx_matches_status ON matches(status);",
            "CREATE INDEX IF NOT EXISTS idx_match_events_match ON match_events(match_id);"
        };
        try (Statement st = conn.createStatement()) {
            for (String sql : ddl) {
                st.execute(sql);
            }
        }
    }

    public void resetToSeedData() {
        inTransaction(conn -> {
            try (Statement st = conn.createStatement()) {
                st.execute("DELETE FROM match_events;");
                st.execute("DELETE FROM matches;");
                st.execute("DELETE FROM players;");
                st.execute("DELETE FROM teams;");
                st.execute("DELETE FROM tournaments;");
                st.execute("DELETE FROM venues;");
                st.execute("DELETE FROM sports;");
                st.execute("DELETE FROM activity_logs;");
                st.execute("DELETE FROM notifications;");
                st.execute("DELETE FROM app_meta;");
            }
            seedIfEmpty(conn);
            return null;
        });
    }

    private void seedIfEmpty(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM sports;")) {
            if (rs.next() && rs.getInt(1) > 0) {
                return;
            }
        }

        // Meta defaults
        String[][] metas = {
            {"isModified", "false"},
            {"theme", "obsidian"},
            {"sidebarCollapsed", "false"},
            {"activeRole", "Admin"},
            {"orgName", "Metro Athletics League"},
            {"userName", "Alex Rivera"},
            {"userEmail", "alex.rivera@arenax.sports"},
            {"hideQuickStart", "false"}
        };
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO app_meta(meta_key, meta_value) VALUES (?, ?)")) {
            for (String[] m : metas) {
                ps.setString(1, m[0]);
                ps.setString(2, m[1]);
                ps.addBatch();
            }
            ps.executeBatch();
        }

        // Sports
        List<SportConfig> sports = List.of(
            new SportConfig("football", "Football", "Goals", List.of(1), List.of("1st Half", "Halftime", "2nd Half", "Extra Time", "Full Time"), List.of("Goal", "Yellow Card", "Substitution", "Corner"), List.of("Forward", "Midfielder", "Defender", "Goalkeeper")),
            new SportConfig("cricket", "Cricket", "Runs", List.of(1, 4, 6), List.of("Innings 1", "Innings Break", "Innings 2", "Super Over", "Full Time"), List.of("Boundary (4)", "Six (6)", "Wicket", "Maiden Over"), List.of("Batsman", "Bowler", "All-Rounder", "Wicketkeeper")),
            new SportConfig("basketball", "Basketball", "Points", List.of(1, 2, 3), List.of("Q1", "Q2", "Halftime", "Q3", "Q4", "Final"), List.of("3-Pointer", "Dunk / Layup", "Foul", "Timeout"), List.of("Point Guard", "Shooting Guard", "Small Forward", "Power Forward", "Center")),
            new SportConfig("volleyball", "Volleyball", "Points", List.of(1), List.of("Set 1", "Set 2", "Set 3", "Set 4", "Set 5", "Final"), List.of("Ace", "Spike Kill", "Block", "Timeout"), List.of("Setter", "Outside Hitter", "Middle Blocker", "Libero")),
            new SportConfig("badminton", "Badminton", "Points", List.of(1), List.of("Game 1", "Game 2", "Game 3", "Final"), List.of("Smash Winner", "Net Shot", "Service Fault"), List.of("Singles", "Doubles Specialist", "Mixed Doubles")),
            new SportConfig("tennis", "Tennis", "Games", List.of(1), List.of("Set 1", "Set 2", "Set 3", "Final"), List.of("Ace", "Break Point", "Double Fault"), List.of("Singles", "Doubles"))
        );
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO sports(id, name, score_unit, increments_json, periods_json, quick_events_json, positions_json) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            for (SportConfig s : sports) {
                ps.setString(1, s.getId());
                ps.setString(2, s.getName());
                ps.setString(3, s.getScoreUnit());
                ps.setString(4, GSON.toJson(s.getIncrements()));
                ps.setString(5, GSON.toJson(s.getPeriods()));
                ps.setString(6, GSON.toJson(s.getQuickEvents()));
                ps.setString(7, GSON.toJson(s.getPositions()));
                ps.addBatch();
            }
            ps.executeBatch();
        }

        // Venues
        List<Venue> venues = List.of(
            new Venue("v1", "Apex National Arena", "Central Sports District", 12500, List.of("Football", "Cricket"), "In Use"),
            new Venue("v2", "Velocity Indoor Court", "North Complex, Hall B", 3200, List.of("Basketball", "Volleyball", "Badminton"), "Available"),
            new Venue("v3", "Summit Grandstand Turf", "East Wing Pavilion", 6800, List.of("Football", "Tennis"), "Available"),
            new Venue("v4", "Crestline Cricket Oval", "South Parklands", 9400, List.of("Cricket"), "Available"),
            new Venue("v5", "Horizon Racquet Center", "West Gate", 1800, List.of("Badminton", "Tennis"), "Maintenance")
        );
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO venues(id, name, location, capacity, sports_json, status) VALUES (?, ?, ?, ?, ?, ?)")) {
            for (Venue v : venues) {
                ps.setString(1, v.getId());
                ps.setString(2, v.getName());
                ps.setString(3, v.getLocation());
                ps.setInt(4, v.getCapacity());
                ps.setString(5, GSON.toJson(v.getSports()));
                ps.setString(6, v.getStatus());
                ps.addBatch();
            }
            ps.executeBatch();
        }

        // Tournaments
        List<Tournament> tournaments = List.of(
            new Tournament("t1", "Apex Champions Cup 2026", "Football", "Single Elimination", "Active", "2026-12-05", "2026-12-20", "2026-12-01", 8, "v1", true, "Premier 8-club knockout championship featuring top regional football squads under floodlights."),
            new Tournament("t2", "Metro Premier T20 Series", "Cricket", "League", "Active", "2026-12-08", "2026-12-28", "2026-12-04", 6, "v4", false, "High-tempo evening T20 league with live ball-by-ball run tracking and automated standings."),
            new Tournament("t3", "Winter Hardwood Classic", "Basketball", "Double Elimination", "Registration Open", "2026-12-18", "2026-12-30", "2026-12-15", 8, "v2", false, "5v5 indoor basketball tournament featuring full Upper & Lower bracket progression."),
            new Tournament("t4", "City Shuttle Open", "Badminton", "Round Robin", "Upcoming", "2027-01-06", "2027-01-12", "2026-12-29", 8, "v2", false, "Open singles and doubles round-robin championship at Velocity Indoor Court.")
        );
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO tournaments(id, name, sport, format, status, start_date, end_date, reg_deadline, max_teams, venue_id, featured, description) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (Tournament t : tournaments) {
                ps.setString(1, t.getId());
                ps.setString(2, t.getName());
                ps.setString(3, t.getSport());
                ps.setString(4, t.getFormat());
                ps.setString(5, t.getStatus());
                ps.setString(6, t.getStartDate());
                ps.setString(7, t.getEndDate());
                ps.setString(8, t.getRegDeadline());
                ps.setInt(9, t.getMaxTeams());
                ps.setString(10, t.getVenueId());
                ps.setInt(11, t.isFeatured() ? 1 : 0);
                ps.setString(12, t.getDescription());
                ps.addBatch();
            }
            ps.executeBatch();
        }

        // Teams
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
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO teams(id, name, short_code, color, sport, captain, tournament_id) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            for (Team tm : teams) {
                ps.setString(1, tm.getId());
                ps.setString(2, tm.getName());
                ps.setString(3, tm.getShortCode());
                ps.setString(4, tm.getColor());
                ps.setString(5, tm.getSport());
                ps.setString(6, tm.getCaptain());
                ps.setString(7, tm.getTournamentId());
                ps.addBatch();
            }
            ps.executeBatch();
        }

        // Players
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
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO players(id, name, team_id, sport, jersey, position, status) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            for (Player p : players) {
                ps.setString(1, p.getId());
                ps.setString(2, p.getName());
                ps.setString(3, p.getTeamId());
                ps.setString(4, p.getSport());
                ps.setString(5, p.getJersey());
                ps.setString(6, p.getPosition());
                ps.setString(7, p.getStatus());
                ps.addBatch();
            }
            ps.executeBatch();
        }

        // Matches & Events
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
        try (PreparedStatement psM = conn.prepareStatement("INSERT INTO matches(id, tournament_id, sport, round, slot, team_a_id, team_b_id, score_a, score_b, status, match_date, match_time, venue_id, period, elapsed_sec) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
             PreparedStatement psE = conn.prepareStatement("INSERT INTO match_events(match_id, event_time, event_text, created_at) VALUES (?, ?, ?, ?)")) {
            long now = System.currentTimeMillis();
            for (MatchFixture m : matches) {
                psM.setString(1, m.getId());
                psM.setString(2, m.getTournamentId());
                psM.setString(3, m.getSport());
                psM.setString(4, m.getRound());
                psM.setInt(5, m.getSlot());
                psM.setString(6, m.getTeamAId());
                psM.setString(7, m.getTeamBId());
                psM.setInt(8, m.getScoreA());
                psM.setInt(9, m.getScoreB());
                psM.setString(10, m.getStatus());
                psM.setString(11, m.getDate());
                psM.setString(12, m.getTime());
                psM.setString(13, m.getVenueId());
                psM.setString(14, m.getPeriod());
                psM.setInt(15, m.getElapsedSec());
                psM.addBatch();
                for (MatchEvent ev : m.getEvents()) {
                    psE.setString(1, m.getId());
                    psE.setString(2, ev.getTime());
                    psE.setString(3, ev.getText());
                    psE.setLong(4, now++);
                    psE.addBatch();
                }
            }
            psM.executeBatch();
            psE.executeBatch();
        }

        // Activity Logs
        long baseTs = System.currentTimeMillis();
        List<ActivityLog> logs = List.of(
            new ActivityLog("a1", "Live match in progress: Titan Strikers 2–1 Obsidian Eleven", "Just now", "live"),
            new ActivityLog("a2", "Meridian Sporting advanced to Apex Champions Cup Semifinals", "Yesterday", "result"),
            new ActivityLog("a3", "Deccan Royals defeated Bengaluru Blazers (174–168)", "Yesterday", "result"),
            new ActivityLog("a4", "Metro Sparks registered for Winter Hardwood Classic", "2 days ago", "team")
        );
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO activity_logs(id, text, time_label, type, created_at) VALUES (?, ?, ?, ?, ?)")) {
            for (int i = 0; i < logs.size(); i++) {
                ActivityLog l = logs.get(i);
                ps.setString(1, l.getId());
                ps.setString(2, l.getText());
                ps.setString(3, l.getTime());
                ps.setString(4, l.getType());
                ps.setLong(5, baseTs - (i * 1000L));
                ps.addBatch();
            }
            ps.executeBatch();
        }

        // Notifications
        List<NotificationItem> notifs = List.of(
            new NotificationItem("n1", "2 Live Matches Active", "Titan Strikers vs Obsidian Eleven & Coastal Titans vs Highland Knights.", "Now", false, "live"),
            new NotificationItem("n2", "1 Player Awaiting Verification", "Julian Cole (Kestrel City) profile is marked Pending.", "1h ago", false, "players"),
            new NotificationItem("n3", "Venue Maintenance Notice", "Horizon Racquet Center is marked under maintenance.", "1d ago", true, "venues")
        );
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO notifications(id, title, description, time_label, is_read, target_page) VALUES (?, ?, ?, ?, ?, ?)")) {
            for (NotificationItem n : notifs) {
                ps.setString(1, n.getId());
                ps.setString(2, n.getTitle());
                ps.setString(3, n.getDesc());
                ps.setString(4, n.getTime());
                ps.setInt(5, n.isRead() ? 1 : 0);
                ps.setString(6, n.getPage());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
