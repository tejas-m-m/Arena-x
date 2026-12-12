package com.arenax.core.dao;

import com.arenax.core.db.DatabaseManager;
import com.arenax.core.model.Venue;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** SQLite DAO for stadium and indoor court venues. */
public class VenueDao {
    private static final Gson GSON = new Gson();
    private static final Type STR_LIST = new TypeToken<List<String>>() {}.getType();
    private final DatabaseManager db;

    public VenueDao(DatabaseManager db) {
        this.db = db;
    }

    public List<Venue> findAll() {
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, name, location, capacity, sports_json, status FROM venues ORDER BY rowid ASC");
             ResultSet rs = ps.executeQuery()) {
            List<Venue> list = new ArrayList<>();
            while (rs.next()) list.add(map(rs));
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to list venues", e);
        }
    }

    public Venue findById(String id) {
        if (id == null || id.isBlank()) return null;
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, name, location, capacity, sports_json, status FROM venues WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to find venue", e);
        }
    }

    public void insert(Venue v) {
        db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO venues(id, name, location, capacity, sports_json, status) VALUES (?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, v.getId());
                ps.setString(2, v.getName());
                ps.setString(3, v.getLocation());
                ps.setInt(4, v.getCapacity());
                ps.setString(5, GSON.toJson(v.getSports()));
                ps.setString(6, v.getStatus());
                ps.executeUpdate();
            }
            return null;
        });
    }

    public void update(Venue v) {
        db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("UPDATE venues SET name=?, location=?, capacity=?, sports_json=?, status=? WHERE id=?")) {
                ps.setString(1, v.getName());
                ps.setString(2, v.getLocation());
                ps.setInt(3, v.getCapacity());
                ps.setString(4, GSON.toJson(v.getSports()));
                ps.setString(5, v.getStatus());
                ps.setString(6, v.getId());
                ps.executeUpdate();
            }
            return null;
        });
    }

    public void delete(String id) {
        db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM venues WHERE id=?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    private Venue map(ResultSet rs) throws SQLException {
        return new Venue(
            rs.getString("id"),
            rs.getString("name"),
            rs.getString("location"),
            rs.getInt("capacity"),
            GSON.fromJson(rs.getString("sports_json"), STR_LIST),
            rs.getString("status")
        );
    }
}
