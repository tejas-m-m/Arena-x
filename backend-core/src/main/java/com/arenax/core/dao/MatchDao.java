package com.arenax.core.dao;

import com.arenax.core.db.DatabaseManager;
import com.arenax.core.model.MatchEvent;
import com.arenax.core.model.MatchFixture;

import java.sql.*;
import java.util.*;

/** SQLite DAO for match fixtures and timeline events. */
public class MatchDao {
    private final DatabaseManager db;

    public MatchDao(DatabaseManager db) {
        this.db = db;
    }

    public List<MatchFixture> findAll() {
        try (Connection conn = db.openConnection()) {
            Map<String, List<MatchEvent>> eventMap = loadAllEvents(conn);
            List<MatchFixture> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT id, tournament_id, sport, round, slot, team_a_id, team_b_id, score_a, score_b, status, match_date, match_time, venue_id, period, elapsed_sec FROM matches ORDER BY match_date ASC, slot ASC, rowid ASC");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String id = rs.getString("id");
                    list.add(map(rs, eventMap.getOrDefault(id, List.of())));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to list matches", e);
        }
    }

    public MatchFixture findById(String id) {
        if (id == null || id.isBlank()) return null;
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, tournament_id, sport, round, slot, team_a_id, team_b_id, score_a, score_b, status, match_date, match_time, venue_id, period, elapsed_sec FROM matches WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return map(rs, loadEventsForMatch(conn, id));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to find match " + id, e);
        }
    }

    public void save(MatchFixture m, boolean isNew) {
        db.inTransaction(conn -> {
            saveWithConn(conn, m, isNew);
            return null;
        });
    }

    public void saveBatch(List<MatchFixture> fixtures) {
        db.inTransaction(conn -> {
            for (MatchFixture m : fixtures) {
                saveWithConn(conn, m, true);
            }
            return null;
        });
    }

    public void appendEvent(String matchId, MatchEvent ev) {
        db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO match_events(match_id, event_time, event_text, created_at) VALUES (?, ?, ?, ?)")) {
                ps.setString(1, matchId);
                ps.setString(2, ev.getTime());
                ps.setString(3, ev.getText());
                ps.setLong(4, System.currentTimeMillis());
                ps.executeUpdate();
            }
            return null;
        });
    }

    public void saveWithConn(Connection conn, MatchFixture m, boolean isNew) throws SQLException {
        if (isNew) {
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO matches(id, tournament_id, sport, round, slot, team_a_id, team_b_id, score_a, score_b, status, match_date, match_time, venue_id, period, elapsed_sec) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, m.getId());
                ps.setString(2, m.getTournamentId());
                ps.setString(3, m.getSport());
                ps.setString(4, m.getRound());
                ps.setInt(5, m.getSlot());
                ps.setString(6, blankToNull(m.getTeamAId()));
                ps.setString(7, blankToNull(m.getTeamBId()));
                ps.setInt(8, m.getScoreA());
                ps.setInt(9, m.getScoreB());
                ps.setString(10, m.getStatus());
                ps.setString(11, m.getDate());
                ps.setString(12, m.getTime());
                ps.setString(13, blankToNull(m.getVenueId()));
                ps.setString(14, m.getPeriod());
                ps.setInt(15, m.getElapsedSec());
                ps.executeUpdate();
            }
        } else {
            try (PreparedStatement ps = conn.prepareStatement("UPDATE matches SET tournament_id=?, sport=?, round=?, slot=?, team_a_id=?, team_b_id=?, score_a=?, score_b=?, status=?, match_date=?, match_time=?, venue_id=?, period=?, elapsed_sec=? WHERE id=?")) {
                ps.setString(1, m.getTournamentId());
                ps.setString(2, m.getSport());
                ps.setString(3, m.getRound());
                ps.setInt(4, m.getSlot());
                ps.setString(5, blankToNull(m.getTeamAId()));
                ps.setString(6, blankToNull(m.getTeamBId()));
                ps.setInt(7, m.getScoreA());
                ps.setInt(8, m.getScoreB());
                ps.setString(9, m.getStatus());
                ps.setString(10, m.getDate());
                ps.setString(11, m.getTime());
                ps.setString(12, blankToNull(m.getVenueId()));
                ps.setString(13, m.getPeriod());
                ps.setInt(14, m.getElapsedSec());
                ps.setString(15, m.getId());
                ps.executeUpdate();
            }
        }
    }

    private Map<String, List<MatchEvent>> loadAllEvents(Connection conn) throws SQLException {
        Map<String, List<MatchEvent>> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT match_id, event_time, event_text FROM match_events ORDER BY id ASC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.computeIfAbsent(rs.getString("match_id"), k -> new ArrayList<>())
                   .add(new MatchEvent(rs.getString("event_time"), rs.getString("event_text")));
            }
        }
        return map;
    }

    private List<MatchEvent> loadEventsForMatch(Connection conn, String matchId) throws SQLException {
        List<MatchEvent> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT event_time, event_text FROM match_events WHERE match_id = ? ORDER BY id ASC")) {
            ps.setString(1, matchId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new MatchEvent(rs.getString("event_time"), rs.getString("event_text")));
                }
            }
        }
        return list;
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }

    private MatchFixture map(ResultSet rs, List<MatchEvent> events) throws SQLException {
        return new MatchFixture(
            rs.getString("id"),
            rs.getString("tournament_id"),
            rs.getString("sport"),
            rs.getString("round"),
            rs.getInt("slot"),
            rs.getString("team_a_id"),
            rs.getString("team_b_id"),
            rs.getInt("score_a"),
            rs.getInt("score_b"),
            rs.getString("status"),
            rs.getString("match_date"),
            rs.getString("match_time"),
            rs.getString("venue_id"),
            rs.getString("period"),
            rs.getInt("elapsed_sec"),
            events
        );
    }
}
