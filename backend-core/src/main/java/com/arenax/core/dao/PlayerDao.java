package com.arenax.core.dao;

import com.arenax.core.db.DatabaseManager;
import com.arenax.core.model.Player;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** SQLite DAO for athletes and verification workflows. */
public class PlayerDao {
    private final DatabaseManager db;

    public PlayerDao(DatabaseManager db) {
        this.db = db;
    }

    public List<Player> findAll() {
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, name, team_id, sport, jersey, position, status FROM players ORDER BY rowid ASC");
             ResultSet rs = ps.executeQuery()) {
            List<Player> list = new ArrayList<>();
            while (rs.next()) list.add(map(rs));
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to list players", e);
        }
    }

    public Player findById(String id) {
        if (id == null || id.isBlank()) return null;
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, name, team_id, sport, jersey, position, status FROM players WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to find player", e);
        }
    }

    public void save(Player p, boolean isNew) {
        db.inTransaction(conn -> {
            String teamId = (p.getTeamId() == null || p.getTeamId().isBlank()) ? null : p.getTeamId();
            if (isNew) {
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO players(id, name, team_id, sport, jersey, position, status) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                    ps.setString(1, p.getId());
                    ps.setString(2, p.getName());
                    ps.setString(3, teamId);
                    ps.setString(4, p.getSport());
                    ps.setString(5, p.getJersey());
                    ps.setString(6, p.getPosition());
                    ps.setString(7, p.getStatus());
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps = conn.prepareStatement("UPDATE players SET name=?, team_id=?, sport=?, jersey=?, position=?, status=? WHERE id=?")) {
                    ps.setString(1, p.getName());
                    ps.setString(2, teamId);
                    ps.setString(3, p.getSport());
                    ps.setString(4, p.getJersey());
                    ps.setString(5, p.getPosition());
                    ps.setString(6, p.getStatus());
                    ps.setString(7, p.getId());
                    ps.executeUpdate();
                }
            }
            return null;
        });
    }

    public void delete(String id) {
        db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM players WHERE id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    private Player map(ResultSet rs) throws SQLException {
        String teamId = rs.getString("team_id");
        return new Player(
            rs.getString("id"),
            rs.getString("name"),
            teamId == null ? "" : teamId,
            rs.getString("sport"),
            rs.getString("jersey") == null ? "" : rs.getString("jersey"),
            rs.getString("position"),
            rs.getString("status")
        );
    }
}
