package com.arenax.core.dao;

import com.arenax.core.db.DatabaseManager;
import com.arenax.core.model.Team;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** SQLite DAO for registered clubs and squads. */
public class TeamDao {
    private final DatabaseManager db;

    public TeamDao(DatabaseManager db) {
        this.db = db;
    }

    public List<Team> findAll() {
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, name, short_code, color, sport, captain, tournament_id FROM teams ORDER BY rowid ASC");
             ResultSet rs = ps.executeQuery()) {
            List<Team> list = new ArrayList<>();
            while (rs.next()) list.add(map(rs));
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to list teams", e);
        }
    }

    public Team findById(String id) {
        if (id == null || id.isBlank()) return null;
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, name, short_code, color, sport, captain, tournament_id FROM teams WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to find team", e);
        }
    }

    public boolean existsByNameIgnoreCase(String name, String excludeId) {
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM teams WHERE LOWER(name) = LOWER(?) AND id != ?")) {
            ps.setString(1, name);
            ps.setString(2, excludeId == null ? "" : excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to check team name", e);
        }
    }

    public void save(Team tm, boolean isNew) {
        db.inTransaction(conn -> {
            String tid = (tm.getTournamentId() == null || tm.getTournamentId().isBlank()) ? null : tm.getTournamentId();
            if (isNew) {
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO teams(id, name, short_code, color, sport, captain, tournament_id) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                    ps.setString(1, tm.getId());
                    ps.setString(2, tm.getName());
                    ps.setString(3, tm.getShortCode());
                    ps.setString(4, tm.getColor());
                    ps.setString(5, tm.getSport());
                    ps.setString(6, tm.getCaptain());
                    ps.setString(7, tid);
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps = conn.prepareStatement("UPDATE teams SET name=?, short_code=?, color=?, sport=?, captain=?, tournament_id=? WHERE id=?")) {
                    ps.setString(1, tm.getName());
                    ps.setString(2, tm.getShortCode());
                    ps.setString(3, tm.getColor());
                    ps.setString(4, tm.getSport());
                    ps.setString(5, tm.getCaptain());
                    ps.setString(6, tid);
                    ps.setString(7, tm.getId());
                    ps.executeUpdate();
                }
            }
            return null;
        });
    }

    public void delete(String id) {
        db.inTransaction(conn -> {
            try (PreparedStatement ps1 = conn.prepareStatement("UPDATE players SET team_id = NULL WHERE team_id = ?");
                 PreparedStatement ps2 = conn.prepareStatement("DELETE FROM teams WHERE id = ?")) {
                ps1.setString(1, id);
                ps1.executeUpdate();
                ps2.setString(1, id);
                ps2.executeUpdate();
            }
            return null;
        });
    }

    private Team map(ResultSet rs) throws SQLException {
        String tid = rs.getString("tournament_id");
        return new Team(
            rs.getString("id"),
            rs.getString("name"),
            rs.getString("short_code"),
            rs.getString("color"),
            rs.getString("sport"),
            rs.getString("captain"),
            tid == null ? "" : tid
        );
    }
}
