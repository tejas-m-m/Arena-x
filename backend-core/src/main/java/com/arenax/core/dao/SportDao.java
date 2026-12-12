package com.arenax.core.dao;

import com.arenax.core.db.DatabaseManager;
import com.arenax.core.model.SportConfig;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** SQLite DAO for sport rule configurations. */
public class SportDao {
    private static final Gson GSON = new Gson();
    private static final Type INT_LIST = new TypeToken<List<Integer>>() {}.getType();
    private static final Type STR_LIST = new TypeToken<List<String>>() {}.getType();

    private final DatabaseManager db;

    public SportDao(DatabaseManager db) {
        this.db = db;
    }

    public List<SportConfig> findAll() {
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, name, score_unit, increments_json, periods_json, quick_events_json, positions_json FROM sports ORDER BY rowid ASC");
             ResultSet rs = ps.executeQuery()) {
            List<SportConfig> list = new ArrayList<>();
            while (rs.next()) {
                list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to list sports", e);
        }
    }

    public SportConfig findByName(String name) {
        if (name == null) return null;
        try (Connection conn = db.openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, name, score_unit, increments_json, periods_json, quick_events_json, positions_json FROM sports WHERE LOWER(name) = LOWER(?)")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to find sport " + name, e);
        }
    }

    public void insert(SportConfig s) {
        db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO sports(id, name, score_unit, increments_json, periods_json, quick_events_json, positions_json) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, s.getId());
                ps.setString(2, s.getName());
                ps.setString(3, s.getScoreUnit());
                ps.setString(4, GSON.toJson(s.getIncrements()));
                ps.setString(5, GSON.toJson(s.getPeriods()));
                ps.setString(6, GSON.toJson(s.getQuickEvents()));
                ps.setString(7, GSON.toJson(s.getPositions()));
                ps.executeUpdate();
            }
            return null;
        });
    }

    private SportConfig map(ResultSet rs) throws SQLException {
        return new SportConfig(
            rs.getString("id"),
            rs.getString("name"),
            rs.getString("score_unit"),
            GSON.fromJson(rs.getString("increments_json"), INT_LIST),
            GSON.fromJson(rs.getString("periods_json"), STR_LIST),
            GSON.fromJson(rs.getString("quick_events_json"), STR_LIST),
            GSON.fromJson(rs.getString("positions_json"), STR_LIST)
        );
    }
}
