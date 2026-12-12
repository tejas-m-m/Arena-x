package com.arenax.core.dao;

import com.arenax.core.db.DatabaseManager;
import com.arenax.core.model.Tournament;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** SQLite DAO for tournaments with featured-flag transaction safety. */
public class TournamentDao {
    private final DatabaseManager db;

    public TournamentDao(DatabaseManager db) {
        this.db = db;
    }

    public List<Tournament> findAll() {
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, name, sport, format, status, start_date, end_date, reg_deadline, max_teams, venue_id, featured, description FROM tournaments ORDER BY featured DESC, start_date ASC");
             ResultSet rs = ps.executeQuery()) {
            List<Tournament> list = new ArrayList<>();
            while (rs.next()) list.add(map(rs));
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to list tournaments", e);
        }
    }

    public Tournament findById(String id) {
        if (id == null || id.isBlank()) return null;
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, name, sport, format, status, start_date, end_date, reg_deadline, max_teams, venue_id, featured, description FROM tournaments WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to find tournament", e);
        }
    }

    public boolean existsByNameIgnoreCase(String name, String excludeId) {
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM tournaments WHERE LOWER(name) = LOWER(?) AND id != ?")) {
            ps.setString(1, name);
            ps.setString(2, excludeId == null ? "" : excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to check tournament uniqueness", e);
        }
    }

    public void save(Tournament t, boolean isNew) {
        db.inTransaction(conn -> {
            if (t.isFeatured()) {
                try (Statement st = conn.createStatement()) {
                    st.executeUpdate("UPDATE tournaments SET featured = 0");
                }
            }
            if (isNew) {
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO tournaments(id, name, sport, format, status, start_date, end_date, reg_deadline, max_teams, venue_id, featured, description) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    bind(ps, t);
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps = conn.prepareStatement("UPDATE tournaments SET name=?, sport=?, format=?, status=?, start_date=?, end_date=?, reg_deadline=?, max_teams=?, venue_id=?, featured=?, description=? WHERE id=?")) {
                    ps.setString(1, t.getName());
                    ps.setString(2, t.getSport());
                    ps.setString(3, t.getFormat());
                    ps.setString(4, t.getStatus());
                    ps.setString(5, t.getStartDate());
                    ps.setString(6, t.getEndDate());
                    ps.setString(7, t.getRegDeadline());
                    ps.setInt(8, t.getMaxTeams());
                    ps.setString(9, blankToNull(t.getVenueId()));
                    ps.setInt(10, t.isFeatured() ? 1 : 0);
                    ps.setString(11, t.getDescription());
                    ps.setString(12, t.getId());
                    ps.executeUpdate();
                }
            }
            return null;
        });
    }

    public void delete(String id) {
        db.inTransaction(conn -> {
            try (PreparedStatement ps1 = conn.prepareStatement("UPDATE teams SET tournament_id = NULL WHERE tournament_id = ?");
                 PreparedStatement ps2 = conn.prepareStatement("DELETE FROM tournaments WHERE id = ?")) {
                ps1.setString(1, id);
                ps1.executeUpdate();
                ps2.setString(1, id);
                ps2.executeUpdate();
            }
            return null;
        });
    }

    private void bind(PreparedStatement ps, Tournament t) throws SQLException {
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
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }

    private Tournament map(ResultSet rs) throws SQLException {
        return new Tournament(
            rs.getString("id"),
            rs.getString("name"),
            rs.getString("sport"),
            rs.getString("format"),
            rs.getString("status"),
            rs.getString("start_date"),
            rs.getString("end_date"),
            rs.getString("reg_deadline"),
            rs.getInt("max_teams"),
            rs.getString("venue_id"),
            rs.getInt("featured") == 1,
            rs.getString("description")
        );
    }
}
