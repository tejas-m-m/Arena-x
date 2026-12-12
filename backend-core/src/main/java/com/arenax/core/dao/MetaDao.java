package com.arenax.core.dao;

import com.arenax.core.db.DatabaseManager;
import com.arenax.core.model.*;
import com.google.gson.Gson;

import java.sql.*;
import java.util.*;

/** SQLite DAO for workspace metadata, activity audit logs, notifications, and snapshot restore. */
public class MetaDao {
    private static final Gson GSON = new Gson();
    private final DatabaseManager db;

    public MetaDao(DatabaseManager db) {
        this.db = db;
    }

    public AppSettings loadSettings() {
        AppSettings s = new AppSettings();
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT meta_key, meta_value FROM app_meta");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String k = rs.getString("meta_key");
                String v = rs.getString("meta_value");
                switch (k) {
                    case "isModified" -> s.setModified(Boolean.parseBoolean(v));
                    case "theme" -> s.setTheme(v);
                    case "sidebarCollapsed" -> s.setSidebarCollapsed(Boolean.parseBoolean(v));
                    case "activeRole" -> s.setActiveRole(v);
                    case "orgName" -> s.setOrgName(v);
                    case "userName" -> s.setUserName(v);
                    case "userEmail" -> s.setUserEmail(v);
                    case "hideQuickStart" -> s.setHideQuickStart(Boolean.parseBoolean(v));
                    default -> {}
                }
            }
            return s;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load settings", e);
        }
    }

    public void saveSettings(AppSettings s) {
        db.inTransaction(conn -> {
            String[][] pairs = {
                {"isModified", String.valueOf(s.isModified())},
                {"theme", nonNull(s.getTheme(), "obsidian")},
                {"sidebarCollapsed", String.valueOf(s.isSidebarCollapsed())},
                {"activeRole", nonNull(s.getActiveRole(), "Admin")},
                {"orgName", nonNull(s.getOrgName(), "Metro Athletics League")},
                {"userName", nonNull(s.getUserName(), "Alex Rivera")},
                {"userEmail", nonNull(s.getUserEmail(), "")},
                {"hideQuickStart", String.valueOf(s.isHideQuickStart())}
            };
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO app_meta(meta_key, meta_value) VALUES (?, ?) ON CONFLICT(meta_key) DO UPDATE SET meta_value=excluded.meta_value")) {
                for (String[] p : pairs) {
                    ps.setString(1, p[0]);
                    ps.setString(2, p[1]);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
    }

    public void markModified() {
        db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO app_meta(meta_key, meta_value) VALUES ('isModified', 'true') ON CONFLICT(meta_key) DO UPDATE SET meta_value='true'")) {
                ps.executeUpdate();
            }
            return null;
        });
    }

    public List<ActivityLog> loadActivity(int limit) {
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, text, time_label, type FROM activity_logs ORDER BY created_at DESC LIMIT ?")) {
            ps.setInt(1, limit);
            List<ActivityLog> list = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new ActivityLog(rs.getString("id"), rs.getString("text"), rs.getString("time_label"), rs.getString("type")));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load activity logs", e);
        }
    }

    public void addActivity(ActivityLog log) {
        db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO activity_logs(id, text, time_label, type, created_at) VALUES (?, ?, ?, ?, ?)")) {
                ps.setString(1, log.getId());
                ps.setString(2, log.getText());
                ps.setString(3, log.getTime());
                ps.setString(4, log.getType());
                ps.setLong(5, System.currentTimeMillis());
                ps.executeUpdate();
            }
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("DELETE FROM activity_logs WHERE id NOT IN (SELECT id FROM activity_logs ORDER BY created_at DESC LIMIT 30)");
            }
            return null;
        });
    }

    public List<NotificationItem> loadNotifications() {
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, title, description, time_label, is_read, target_page FROM notifications ORDER BY rowid ASC");
             ResultSet rs = ps.executeQuery()) {
            List<NotificationItem> list = new ArrayList<>();
            while (rs.next()) {
                list.add(new NotificationItem(
                    rs.getString("id"),
                    rs.getString("title"),
                    rs.getString("description"),
                    rs.getString("time_label"),
                    rs.getInt("is_read") == 1,
                    rs.getString("target_page")
                ));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load notifications", e);
        }
    }

    public void markAllNotificationsRead() {
        db.inTransaction(conn -> {
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("UPDATE notifications SET is_read = 1");
            }
            return null;
        });
    }

    public void markNotificationRead(String id) {
        db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("UPDATE notifications SET is_read = 1 WHERE id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public void replaceEntireWorkspace(WorkspaceSnapshot snap) {
        db.inTransaction(conn -> {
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

            if (snap.getSports() != null) {
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO sports(id, name, score_unit, increments_json, periods_json, quick_events_json, positions_json) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                    for (SportConfig s : snap.getSports()) {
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
            }

            if (snap.getVenues() != null) {
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO venues(id, name, location, capacity, sports_json, status) VALUES (?, ?, ?, ?, ?, ?)")) {
                    for (Venue v : snap.getVenues()) {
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
            }

            if (snap.getTournaments() != null) {
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO tournaments(id, name, sport, format, status, start_date, end_date, reg_deadline, max_teams, venue_id, featured, description) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    for (Tournament t : snap.getTournaments()) {
                        ps.setString(1, t.getId());
                        ps.setString(2, t.getName());
                        ps.setString(3, t.getSport());
                        ps.setString(4, t.getFormat());
                        ps.setString(5, t.getStatus());
                        ps.setString(6, t.getStartDate());
                        ps.setString(7, t.getEndDate());
                        ps.setString(8, t.getRegDeadline());
                        ps.setInt(9, t.getMaxTeams());
                        ps.setString(10, blankToNull(t.getVenueId()));
                        ps.setInt(11, t.isFeatured() ? 1 : 0);
                        ps.setString(12, t.getDescription());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
            }

            if (snap.getTeams() != null) {
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO teams(id, name, short_code, color, sport, captain, tournament_id) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                    for (Team tm : snap.getTeams()) {
                        ps.setString(1, tm.getId());
                        ps.setString(2, tm.getName());
                        ps.setString(3, tm.getShortCode());
                        ps.setString(4, tm.getColor());
                        ps.setString(5, tm.getSport());
                        ps.setString(6, tm.getCaptain());
                        ps.setString(7, blankToNull(tm.getTournamentId()));
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
            }

            if (snap.getPlayers() != null) {
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO players(id, name, team_id, sport, jersey, position, status) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                    for (Player p : snap.getPlayers()) {
                        ps.setString(1, p.getId());
                        ps.setString(2, p.getName());
                        ps.setString(3, blankToNull(p.getTeamId()));
                        ps.setString(4, p.getSport());
                        ps.setString(5, p.getJersey());
                        ps.setString(6, p.getPosition());
                        ps.setString(7, p.getStatus());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
            }

            if (snap.getMatches() != null) {
                try (PreparedStatement psM = conn.prepareStatement("INSERT INTO matches(id, tournament_id, sport, round, slot, team_a_id, team_b_id, score_a, score_b, status, match_date, match_time, venue_id, period, elapsed_sec) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
                     PreparedStatement psE = conn.prepareStatement("INSERT INTO match_events(match_id, event_time, event_text, created_at) VALUES (?, ?, ?, ?)")) {
                    long ts = System.currentTimeMillis();
                    for (MatchFixture m : snap.getMatches()) {
                        psM.setString(1, m.getId());
                        psM.setString(2, m.getTournamentId());
                        psM.setString(3, m.getSport());
                        psM.setString(4, m.getRound());
                        psM.setInt(5, m.getSlot());
                        psM.setString(6, blankToNull(m.getTeamAId()));
                        psM.setString(7, blankToNull(m.getTeamBId()));
                        psM.setInt(8, m.getScoreA());
                        psM.setInt(9, m.getScoreB());
                        psM.setString(10, m.getStatus());
                        psM.setString(11, m.getDate());
                        psM.setString(12, m.getTime());
                        psM.setString(13, blankToNull(m.getVenueId()));
                        psM.setString(14, m.getPeriod());
                        psM.setInt(15, m.getElapsedSec());
                        psM.addBatch();
                        if (m.getEvents() != null) {
                            for (MatchEvent ev : m.getEvents()) {
                                psE.setString(1, m.getId());
                                psE.setString(2, ev.getTime());
                                psE.setString(3, ev.getText());
                                psE.setLong(4, ts++);
                                psE.addBatch();
                            }
                        }
                    }
                    psM.executeBatch();
                    psE.executeBatch();
                }
            }

            if (snap.getActivity() != null) {
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO activity_logs(id, text, time_label, type, created_at) VALUES (?, ?, ?, ?, ?)")) {
                    long base = System.currentTimeMillis();
                    for (int i = 0; i < snap.getActivity().size(); i++) {
                        ActivityLog a = snap.getActivity().get(i);
                        ps.setString(1, a.getId());
                        ps.setString(2, a.getText());
                        ps.setString(3, a.getTime());
                        ps.setString(4, a.getType());
                        ps.setLong(5, base - (i * 1000L));
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
            }

            if (snap.getNotifications() != null) {
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO notifications(id, title, description, time_label, is_read, target_page) VALUES (?, ?, ?, ?, ?, ?)")) {
                    for (NotificationItem n : snap.getNotifications()) {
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
            return null;
        });
        if (snap.getMeta() != null) {
            saveSettings(snap.getMeta());
        }
    }

    private static String nonNull(String v, String fallback) {
        return v == null ? fallback : v;
    }

    private static String blankToNull(String v) {
        return (v == null || v.isBlank()) ? null : v;
    }
}
