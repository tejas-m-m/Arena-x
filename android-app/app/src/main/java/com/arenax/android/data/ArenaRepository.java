package com.arenax.android.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.arenax.android.model.ArenaModels.*;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.*;

/**
 * Native Android SQLite repository implementing complete ARENA X business rules:
 * validation, RBAC role checks, bracket progression, smart scheduling, standings, and undo.
 */
public class ArenaRepository {
    private static final Gson GSON = new Gson();
    private static final Type INT_LIST = new TypeToken<List<Integer>>() {}.getType();
    private static final Type STR_LIST = new TypeToken<List<String>>() {}.getType();

    private final ArenaDatabaseHelper helper;
    private MatchFixture lastScoreUndoMatch = null;

    public ArenaRepository(Context context) {
        this.helper = new ArenaDatabaseHelper(context.getApplicationContext());
    }

    public AppSettings getSettings() {
        AppSettings s = new AppSettings();
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT meta_key, meta_value FROM app_meta", null)) {
            while (c.moveToNext()) {
                String k = c.getString(0), v = c.getString(1);
                switch (k) {
                    case "theme" -> s.theme = v;
                    case "activeRole" -> s.activeRole = v;
                    case "orgName" -> s.orgName = v;
                    case "userName" -> s.userName = v;
                    case "userEmail" -> s.userEmail = v;
                }
            }
        }
        return s;
    }

    public void saveSettings(AppSettings s) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            upsertMeta(db, "theme", s.theme);
            upsertMeta(db, "activeRole", s.activeRole);
            upsertMeta(db, "orgName", s.orgName);
            upsertMeta(db, "userName", s.userName);
            upsertMeta(db, "userEmail", s.userEmail);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private void upsertMeta(SQLiteDatabase db, String k, String v) {
        ContentValues cv = new ContentValues();
        cv.put("meta_key", k);
        cv.put("meta_value", v == null ? "" : v);
        db.insertWithOnConflict("app_meta", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public boolean canEdit() {
        String r = getSettings().activeRole;
        return "Admin".equals(r) || "Tournament Manager".equals(r);
    }

    public boolean canScore() {
        return !"Viewer".equals(getSettings().activeRole);
    }

    public List<SportConfig> listSports() {
        List<SportConfig> out = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery("SELECT id, name, score_unit, increments_json, periods_json, quick_events_json, positions_json FROM sports ORDER BY rowid ASC", null)) {
            while (c.moveToNext()) {
                out.add(new SportConfig(
                    c.getString(0), c.getString(1), c.getString(2),
                    GSON.fromJson(c.getString(3), INT_LIST),
                    GSON.fromJson(c.getString(4), STR_LIST),
                    GSON.fromJson(c.getString(5), STR_LIST),
                    GSON.fromJson(c.getString(6), STR_LIST)
                ));
            }
        }
        return out;
    }

    public SportConfig getSportConfig(String name) {
        for (SportConfig sc : listSports()) {
            if (sc.name.equalsIgnoreCase(name)) return sc;
        }
        return new SportConfig("custom", name == null ? "Custom" : name, "Points", List.of(1), List.of("Period 1", "Period 2", "Final"), List.of("Score", "Foul", "Timeout"), List.of("Player"));
    }

    public void addCustomSport(String name, String unit, List<Integer> incs) {
        if (!canEdit()) throw new IllegalStateException("Admin or Manager role required.");
        if (name == null || name.trim().isEmpty()) throw new IllegalArgumentException("Sport name is required.");
        String clean = name.trim();
        for (SportConfig sc : listSports()) {
            if (sc.name.equalsIgnoreCase(clean)) throw new IllegalArgumentException("Sport already exists.");
        }
        ContentValues cv = new ContentValues();
        cv.put("id", "sp_" + UUID.randomUUID().toString().substring(0, 7));
        cv.put("name", clean);
        cv.put("score_unit", (unit == null || unit.isBlank()) ? "Points" : unit.trim());
        cv.put("increments_json", GSON.toJson((incs == null || incs.isEmpty()) ? List.of(1) : incs));
        cv.put("periods_json", GSON.toJson(List.of("Period 1", "Period 2", "Final")));
        cv.put("quick_events_json", GSON.toJson(List.of("Score", "Foul", "Timeout")));
        cv.put("positions_json", GSON.toJson(List.of("Player", "Captain")));
        helper.getWritableDatabase().insertOrThrow("sports", null, cv);
        addActivity("Added custom sport \"" + clean + "\"", "info");
    }

    public List<Venue> listVenues() {
        List<Venue> out = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery("SELECT id, name, location, capacity, sports_json, status FROM venues ORDER BY rowid ASC", null)) {
            while (c.moveToNext()) {
                out.add(new Venue(c.getString(0), c.getString(1), c.getString(2), c.getInt(3), GSON.fromJson(c.getString(4), STR_LIST), c.getString(5)));
            }
        }
        return out;
    }

    public void addVenue(String name, String location, int capacity, String status) {
        if (!canEdit()) throw new IllegalStateException("Admin or Manager role required.");
        if (name == null || name.trim().isEmpty()) throw new IllegalArgumentException("Venue name is required.");
        if (location == null || location.trim().isEmpty()) throw new IllegalArgumentException("Location is required.");
        ContentValues cv = new ContentValues();
        cv.put("id", "v_" + UUID.randomUUID().toString().substring(0, 7));
        cv.put("name", name.trim());
        cv.put("location", location.trim());
        cv.put("capacity", Math.max(50, capacity));
        cv.put("sports_json", GSON.toJson(List.of("Football", "Basketball")));
        cv.put("status", status == null ? "Available" : status);
        helper.getWritableDatabase().insertOrThrow("venues", null, cv);
        addActivity("Added venue \"" + name.trim() + "\"", "info");
    }

    public String cycleVenueStatus(String venueId) {
        if (!canEdit()) throw new IllegalStateException("Admin or Manager role required.");
        List<String> order = List.of("Available", "In Use", "Maintenance");
        Venue target = listVenues().stream().filter(v -> v.id.equals(venueId)).findFirst().orElse(null);
        if (target == null) return "";
        String next = order.get((order.indexOf(target.status) + 1) % order.size());
        ContentValues cv = new ContentValues();
        cv.put("status", next);
        helper.getWritableDatabase().update("venues", cv, "id=?", new String[]{venueId});
        addActivity("Venue \"" + target.name + "\" marked " + next, "info");
        return next;
    }

    public void deleteVenue(String venueId) {
        if (!canEdit()) throw new IllegalStateException("Admin or Manager role required.");
        boolean inUse = listMatches().stream().anyMatch(m -> venueId.equals(m.venueId) && !"Completed".equals(m.status));
        if (inUse) throw new IllegalStateException("Venue has active or scheduled fixtures.");
        helper.getWritableDatabase().delete("venues", "id=?", new String[]{venueId});
    }

    public List<Tournament> listTournaments() {
        List<Tournament> out = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery("SELECT id, name, sport, format, status, start_date, end_date, reg_deadline, max_teams, venue_id, featured, description FROM tournaments ORDER BY featured DESC, start_date ASC", null)) {
            while (c.moveToNext()) {
                out.add(new Tournament(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5), c.getString(6), c.getString(7), c.getInt(8), c.getString(9), c.getInt(10) == 1, c.getString(11)));
            }
        }
        return out;
    }

    public void saveTournament(Tournament t) {
        if (!canEdit()) throw new IllegalStateException("Admin or Manager role required.");
        if (t.name == null || t.name.trim().isEmpty()) throw new IllegalArgumentException("Tournament name is required.");
        String cleanName = t.name.trim();
        boolean isNew = t.id == null || t.id.isBlank();
        String id = isNew ? "t_" + UUID.randomUUID().toString().substring(0, 7) : t.id;
        for (Tournament ex : listTournaments()) {
            if (ex.name.equalsIgnoreCase(cleanName) && !ex.id.equals(id)) {
                throw new IllegalArgumentException("A tournament named '" + cleanName + "' already exists.");
            }
        }
        if (t.startDate != null && t.endDate != null && !t.startDate.isBlank() && !t.endDate.isBlank() && t.endDate.compareTo(t.startDate) < 0) {
            throw new IllegalArgumentException("End date must be on or after start date.");
        }
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            if (t.featured) {
                ContentValues clear = new ContentValues(); clear.put("featured", 0);
                db.update("tournaments", clear, null, null);
            }
            ContentValues cv = new ContentValues();
            cv.put("id", id); cv.put("name", cleanName); cv.put("sport", t.sport);
            cv.put("format", t.format); cv.put("status", t.status);
            cv.put("start_date", t.startDate); cv.put("end_date", t.endDate); cv.put("reg_deadline", t.regDeadline);
            cv.put("max_teams", t.maxTeams > 0 ? t.maxTeams : 8);
            if (t.venueId != null && !t.venueId.isBlank()) cv.put("venue_id", t.venueId); else cv.putNull("venue_id");
            cv.put("featured", t.featured ? 1 : 0);
            cv.put("description", t.description == null ? "" : t.description.trim());
            if (isNew) db.insertOrThrow("tournaments", null, cv);
            else db.update("tournaments", cv, "id=?", new String[]{id});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        addActivity((isNew ? "Launched " : "Updated ") + "\"" + cleanName + "\"", "info");
    }

    public void deleteTournament(String id) {
        if (!canEdit()) throw new IllegalStateException("Admin or Manager role required.");
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues cv = new ContentValues(); cv.putNull("tournament_id");
            db.update("teams", cv, "tournament_id=?", new String[]{id});
            db.delete("tournaments", "id=?", new String[]{id});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<Team> listTeams() {
        List<Team> out = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery("SELECT id, name, short_code, color, sport, captain, tournament_id FROM teams ORDER BY rowid ASC", null)) {
            while (c.moveToNext()) {
                out.add(new Team(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5), c.isNull(6) ? "" : c.getString(6)));
            }
        }
        return out;
    }

    public void saveTeam(Team tm) {
        if (!canEdit()) throw new IllegalStateException("Admin or Manager role required.");
        if (tm.name == null || tm.name.trim().isEmpty()) throw new IllegalArgumentException("Team name is required.");
        if (tm.shortCode == null || tm.shortCode.trim().isEmpty()) throw new IllegalArgumentException("Short code is required.");
        if (tm.captain == null || tm.captain.trim().isEmpty()) throw new IllegalArgumentException("Captain is required.");
        String cleanName = tm.name.trim();
        String code = tm.shortCode.trim().toUpperCase(Locale.ROOT);
        if (code.length() > 4) code = code.substring(0, 4);
        boolean isNew = tm.id == null || tm.id.isBlank();
        String id = isNew ? "tm_" + UUID.randomUUID().toString().substring(0, 7) : tm.id;
        for (Team ex : listTeams()) {
            if (ex.name.equalsIgnoreCase(cleanName) && !ex.id.equals(id)) {
                throw new IllegalArgumentException("A team named '" + cleanName + "' already exists.");
            }
        }
        ContentValues cv = new ContentValues();
        cv.put("id", id); cv.put("name", cleanName); cv.put("short_code", code);
        cv.put("color", tm.color == null ? "#EA4C10" : tm.color);
        cv.put("sport", tm.sport); cv.put("captain", tm.captain.trim());
        if (tm.tournamentId != null && !tm.tournamentId.isBlank()) cv.put("tournament_id", tm.tournamentId); else cv.putNull("tournament_id");
        if (isNew) helper.getWritableDatabase().insertOrThrow("teams", null, cv);
        else helper.getWritableDatabase().update("teams", cv, "id=?", new String[]{id});
        addActivity((isNew ? "Registered team " : "Updated team ") + "\"" + cleanName + "\"", "team");
    }

    public void deleteTeam(String teamId) {
        if (!canEdit()) throw new IllegalStateException("Admin or Manager role required.");
        boolean inLive = listMatches().stream().anyMatch(m -> "Live".equals(m.status) && (teamId.equals(m.teamAId) || teamId.equals(m.teamBId)));
        if (inLive) throw new IllegalStateException("Cannot remove a team playing in a Live match.");
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues cv = new ContentValues(); cv.putNull("team_id");
            db.update("players", cv, "team_id=?", new String[]{teamId});
            db.delete("teams", "id=?", new String[]{teamId});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<Player> listPlayers() {
        List<Player> out = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery("SELECT id, name, team_id, sport, jersey, position, status FROM players ORDER BY rowid ASC", null)) {
            while (c.moveToNext()) {
                out.add(new Player(c.getString(0), c.getString(1), c.isNull(2) ? "" : c.getString(2), c.getString(3), c.isNull(4) ? "" : c.getString(4), c.getString(5), c.getString(6)));
            }
        }
        return out;
    }

    public void savePlayer(Player p) {
        if (!canEdit()) throw new IllegalStateException("Admin or Manager role required.");
        if (p.name == null || p.name.trim().isEmpty()) throw new IllegalArgumentException("Player name is required.");
        String jer = p.jersey == null ? "" : p.jersey.trim();
        if (!jer.isEmpty()) {
            try {
                int j = Integer.parseInt(jer);
                if (j < 0 || j > 999) throw new IllegalArgumentException("Jersey must be 0–999.");
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Jersey must be numeric.");
            }
        }
        boolean isNew = p.id == null || p.id.isBlank();
        String id = isNew ? "p_" + UUID.randomUUID().toString().substring(0, 7) : p.id;
        ContentValues cv = new ContentValues();
        cv.put("id", id); cv.put("name", p.name.trim());
        if (p.teamId != null && !p.teamId.isBlank()) cv.put("team_id", p.teamId); else cv.putNull("team_id");
        cv.put("sport", p.sport); cv.put("jersey", jer);
        cv.put("position", (p.position == null || p.position.isBlank()) ? "Player" : p.position.trim());
        cv.put("status", "Pending".equals(p.status) ? "Pending" : "Verified");
        if (isNew) helper.getWritableDatabase().insertOrThrow("players", null, cv);
        else helper.getWritableDatabase().update("players", cv, "id=?", new String[]{id});
        addActivity((isNew ? "Registered player " : "Updated player ") + p.name.trim(), "info");
    }

    public void verifyPlayer(String id) {
        if (!canEdit()) throw new IllegalStateException("Admin or Manager role required.");
        ContentValues cv = new ContentValues(); cv.put("status", "Verified");
        helper.getWritableDatabase().update("players", cv, "id=?", new String[]{id});
        addActivity("Verified player profile", "info");
    }

    public void deletePlayer(String id) {
        if (!canEdit()) throw new IllegalStateException("Admin or Manager role required.");
        helper.getWritableDatabase().delete("players", "id=?", new String[]{id});
    }

    public List<MatchFixture> listMatches() {
        Map<String, List<MatchEvent>> evMap = new HashMap<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor ec = db.rawQuery("SELECT match_id, event_time, event_text FROM match_events ORDER BY id ASC", null)) {
            while (ec.moveToNext()) {
                evMap.computeIfAbsent(ec.getString(0), k -> new ArrayList<>()).add(new MatchEvent(ec.getString(1), ec.getString(2)));
            }
        }
        List<MatchFixture> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id, tournament_id, sport, round, slot, team_a_id, team_b_id, score_a, score_b, status, match_date, match_time, venue_id, period, elapsed_sec FROM matches ORDER BY match_date ASC, slot ASC, rowid ASC", null)) {
            while (c.moveToNext()) {
                String id = c.getString(0);
                out.add(new MatchFixture(id, c.getString(1), c.getString(2), c.getString(3), c.getInt(4), c.getString(5), c.getString(6), c.getInt(7), c.getInt(8), c.getString(9), c.getString(10), c.getString(11), c.getString(12), c.getString(13), c.getInt(14), evMap.getOrDefault(id, List.of())));
            }
        }
        return out;
    }

    public MatchFixture getMatch(String id) {
        for (MatchFixture m : listMatches()) if (m.id.equals(id)) return m;
        return null;
    }

    public String checkVenueConflict(String venueId, String date, String time) {
        Venue v = listVenues().stream().filter(x -> x.id.equals(venueId)).findFirst().orElse(null);
        if (v != null && "Maintenance".equals(v.status)) return "Venue " + v.name + " is under Maintenance.";
        boolean clash = listMatches().stream().anyMatch(m -> venueId.equals(m.venueId) && date.equals(m.date) && time.equals(m.time));
        if (clash && v != null) return "Conflict: " + v.name + " already hosts a match at " + time + " on " + date;
        return "";
    }

    public void scheduleMatch(String tournamentId, String teamAId, String teamBId, String date, String time, String venueId, String round) {
        if (!canEdit()) throw new IllegalStateException("Admin or Manager role required.");
        if (teamAId == null || teamBId == null || teamAId.equals(teamBId)) throw new IllegalArgumentException("Select two different teams.");
        Tournament t = listTournaments().stream().filter(x -> x.id.equals(tournamentId)).findFirst().orElse(null);
        if (t == null) throw new IllegalArgumentException("Select a valid tournament.");
        ContentValues cv = new ContentValues();
        cv.put("id", "m_" + UUID.randomUUID().toString().substring(0, 7));
        cv.put("tournament_id", t.id); cv.put("sport", t.sport);
        cv.put("round", (round == null || round.isBlank()) ? "Match" : round.trim());
        cv.put("slot", listMatches().size() + 1);
        cv.put("team_a_id", teamAId); cv.put("team_b_id", teamBId);
        cv.put("score_a", 0); cv.put("score_b", 0); cv.put("status", "Scheduled");
        cv.put("match_date", date); cv.put("match_time", time);
        if (venueId != null && !venueId.isBlank()) cv.put("venue_id", venueId);
        cv.put("period", "Not Started"); cv.put("elapsed_sec", 0);
        helper.getWritableDatabase().insertOrThrow("matches", null, cv);
        addActivity("Scheduled new match in " + t.name, "info");
    }

    public int generateSmartFixtures(String tournamentId, String startDate, String venueId) {
        if (!canEdit()) throw new IllegalStateException("Admin or Manager role required.");
        Tournament t = listTournaments().stream().filter(x -> x.id.equals(tournamentId)).findFirst().orElse(null);
        if (t == null) throw new IllegalArgumentException("Tournament not found.");
        List<Team> teams = listTeams().stream().filter(tm -> tournamentId.equals(tm.tournamentId)).toList();
        List<MatchFixture> existing = listMatches().stream().filter(m -> tournamentId.equals(m.tournamentId)).toList();
        List<Team[]> pairs = new ArrayList<>();
        for (int i = 0; i < teams.size(); i++) {
            for (int j = i + 1; j < teams.size(); j++) {
                Team a = teams.get(i), b = teams.get(j);
                boolean played = existing.stream().anyMatch(m -> (a.id.equals(m.teamAId) && b.id.equals(m.teamBId)) || (b.id.equals(m.teamAId) && a.id.equals(m.teamBId)));
                if (!played && pairs.size() < 4) pairs.add(new Team[]{a, b});
            }
        }
        if (pairs.isEmpty()) throw new IllegalStateException("No unplayed team pairings available.");
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < pairs.size(); i++) {
                ContentValues cv = new ContentValues();
                cv.put("id", "m_" + UUID.randomUUID().toString().substring(0, 7));
                cv.put("tournament_id", t.id); cv.put("sport", t.sport);
                cv.put("round", "League".equals(t.format) ? "League Match " + (existing.size() + i + 1) : "Scheduled Round");
                cv.put("slot", i + 1);
                cv.put("team_a_id", pairs.get(i)[0].id); cv.put("team_b_id", pairs.get(i)[1].id);
                cv.put("score_a", 0); cv.put("score_b", 0); cv.put("status", "Scheduled");
                cv.put("match_date", startDate); cv.put("match_time", (17 + i) + ":30");
                if (venueId != null && !venueId.isBlank()) cv.put("venue_id", venueId);
                cv.put("period", "Not Started"); cv.put("elapsed_sec", 0);
                db.insertOrThrow("matches", null, cv);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        addActivity("Smart Scheduler created " + pairs.size() + " fixture(s)", "info");
        return pairs.size();
    }

    public boolean canUndoScore() { return lastScoreUndoMatch != null; }

    public void undoLastScore() {
        if (lastScoreUndoMatch == null) return;
        ContentValues cv = new ContentValues();
        cv.put("score_a", lastScoreUndoMatch.scoreA);
        cv.put("score_b", lastScoreUndoMatch.scoreB);
        cv.put("status", lastScoreUndoMatch.status);
        cv.put("period", lastScoreUndoMatch.period);
        helper.getWritableDatabase().update("matches", cv, "id=?", new String[]{lastScoreUndoMatch.id});
        lastScoreUndoMatch = null;
    }

    public void startMatch(String matchId) {
        if (!canScore()) throw new IllegalStateException("Viewer role cannot start matches.");
        MatchFixture m = getMatch(matchId);
        if (m == null) return;
        SportConfig sp = getSportConfig(m.sport);
        ContentValues cv = new ContentValues();
        cv.put("status", "Live");
        cv.put("period", sp.periods.isEmpty() ? "Live" : sp.periods.get(0));
        helper.getWritableDatabase().update("matches", cv, "id=?", new String[]{matchId});
        addActivity("Match started (" + m.round + ")", "live");
    }

    public void adjustScore(String matchId, String side, int delta) {
        if (!canScore()) throw new IllegalStateException("Viewer role cannot score matches.");
        MatchFixture m = getMatch(matchId);
        if (m == null || "Completed".equals(m.status)) return;
        lastScoreUndoMatch = new MatchFixture(m.id, m.tournamentId, m.sport, m.round, m.slot, m.teamAId, m.teamBId, m.scoreA, m.scoreB, m.status, m.date, m.time, m.venueId, m.period, m.elapsedSec, m.events);
        SportConfig sp = getSportConfig(m.sport);
        if ("Scheduled".equals(m.status)) {
            m.status = "Live";
            m.period = sp.periods.isEmpty() ? "Live" : sp.periods.get(0);
        }
        if ("A".equalsIgnoreCase(side)) m.scoreA = Math.max(0, m.scoreA + delta);
        else m.scoreB = Math.max(0, m.scoreB + delta);

        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("score_a", m.scoreA); cv.put("score_b", m.scoreB);
        cv.put("status", m.status); cv.put("period", m.period);
        db.update("matches", cv, "id=?", new String[]{matchId});

        if (delta > 0) {
            Team tm = findTeam("A".equalsIgnoreCase(side) ? m.teamAId : m.teamBId);
            addMatchEvent(matchId, m.elapsedSec, "+" + delta + " " + sp.scoreUnit + " — " + (tm != null ? tm.name + " (" + tm.shortCode + ")" : side));
        }
    }

    public void nextPeriod(String matchId) {
        if (!canScore()) return;
        MatchFixture m = getMatch(matchId); if (m == null) return;
        List<String> periods = getSportConfig(m.sport).periods;
        if (periods.isEmpty()) return;
        String next = periods.get((periods.indexOf(m.period) + 1) % periods.size());
        ContentValues cv = new ContentValues(); cv.put("period", next);
        helper.getWritableDatabase().update("matches", cv, "id=?", new String[]{matchId});
    }

    public void updateElapsed(String matchId, int elapsedSec) {
        ContentValues cv = new ContentValues(); cv.put("elapsed_sec", Math.max(0, elapsedSec));
        helper.getWritableDatabase().update("matches", cv, "id=?", new String[]{matchId});
    }

    public void addMatchEvent(String matchId, int elapsedSec, String text) {
        if (!canScore() || text == null || text.trim().isEmpty()) return;
        ContentValues cv = new ContentValues();
        cv.put("match_id", matchId);
        cv.put("event_time", formatTimer(elapsedSec));
        cv.put("event_text", text.trim());
        cv.put("created_at", System.currentTimeMillis());
        helper.getWritableDatabase().insert("match_events", null, cv);
    }

    public void finalizeMatch(String matchId) {
        if (!canScore()) throw new IllegalStateException("Viewer role cannot finalize matches.");
        MatchFixture m = getMatch(matchId); if (m == null) return;
        lastScoreUndoMatch = new MatchFixture(m.id, m.tournamentId, m.sport, m.round, m.slot, m.teamAId, m.teamBId, m.scoreA, m.scoreB, m.status, m.date, m.time, m.venueId, m.period, m.elapsedSec, m.events);
        ContentValues cv = new ContentValues();
        cv.put("status", "Completed"); cv.put("period", "Full Time");
        helper.getWritableDatabase().update("matches", cv, "id=?", new String[]{matchId});
        m.status = "Completed";
        advanceBracketWinner(m);
        Team a = findTeam(m.teamAId), b = findTeam(m.teamBId);
        addActivity("Final: " + (a != null ? a.name : "TBD") + " " + m.scoreA + "–" + m.scoreB + " " + (b != null ? b.name : "TBD"), "result");
    }

    public void quickAdvanceBracketMatch(String matchId, String side) {
        if (!canScore()) throw new IllegalStateException("Viewer role cannot advance brackets.");
        MatchFixture m = getMatch(matchId); if (m == null || m.teamAId == null || m.teamBId == null) return;
        if ("A".equalsIgnoreCase(side)) m.scoreA = Math.max(m.scoreA, m.scoreB + 1);
        else m.scoreB = Math.max(m.scoreB, m.scoreA + 1);
        ContentValues cv = new ContentValues();
        cv.put("score_a", m.scoreA); cv.put("score_b", m.scoreB);
        cv.put("status", "Completed"); cv.put("period", "Full Time");
        helper.getWritableDatabase().update("matches", cv, "id=?", new String[]{matchId});
        m.status = "Completed";
        advanceBracketWinner(m);
    }

    private void advanceBracketWinner(MatchFixture match) {
        if (match.scoreA == match.scoreB) return;
        String winnerId = match.scoreA > match.scoreB ? match.teamAId : match.teamBId;
        List<MatchFixture> all = listMatches();
        if ("Quarterfinal".equals(match.round)) {
            int slot = (int) Math.ceil(Math.max(1, match.slot) / 2.0);
            for (MatchFixture x : all) {
                if (match.tournamentId.equals(x.tournamentId) && "Semifinal".equals(x.round) && x.slot == slot) {
                    ContentValues cv = new ContentValues();
                    cv.put(match.slot % 2 == 1 ? "team_a_id" : "team_b_id", winnerId);
                    helper.getWritableDatabase().update("matches", cv, "id=?", new String[]{x.id});
                    break;
                }
            }
        } else if ("Semifinal".equals(match.round)) {
            for (MatchFixture x : all) {
                if (match.tournamentId.equals(x.tournamentId) && "Final".equals(x.round)) {
                    ContentValues cv = new ContentValues();
                    cv.put(match.slot == 1 ? "team_a_id" : "team_b_id", winnerId);
                    helper.getWritableDatabase().update("matches", cv, "id=?", new String[]{x.id});
                    break;
                }
            }
        }
    }

    public List<StandingRow> computeStandings(String tournamentId) {
        boolean all = tournamentId == null || tournamentId.isBlank() || "All".equals(tournamentId);
        List<Team> teams = listTeams().stream().filter(t -> all || tournamentId.equals(t.tournamentId)).toList();
        List<MatchFixture> done = listMatches().stream().filter(m -> "Completed".equals(m.status) && (all || tournamentId.equals(m.tournamentId))).toList();
        Map<String, StandingRow> map = new LinkedHashMap<>();
        for (Team t : teams) map.put(t.id, new StandingRow(t));
        for (MatchFixture m : done) {
            StandingRow a = map.get(m.teamAId), b = map.get(m.teamBId);
            if (a == null || b == null) continue;
            a.played++; b.played++;
            a.scored += m.scoreA; a.conceded += m.scoreB;
            b.scored += m.scoreB; b.conceded += m.scoreA;
            if (m.scoreA > m.scoreB) { a.won++; a.points += 3; a.form.add("W"); b.lost++; b.form.add("L"); }
            else if (m.scoreB > m.scoreA) { b.won++; b.points += 3; b.form.add("W"); a.lost++; a.form.add("L"); }
            else { a.drawn++; a.points += 1; a.form.add("D"); b.drawn++; b.points += 1; b.form.add("D"); }
        }
        List<StandingRow> rows = new ArrayList<>(map.values());
        for (StandingRow r : rows) {
            r.diff = r.scored - r.conceded;
            if (r.form.size() > 5) r.form = new ArrayList<>(r.form.subList(r.form.size() - 5, r.form.size()));
        }
        rows.sort((x, y) -> y.points != x.points ? y.points - x.points : (y.diff != x.diff ? y.diff - x.diff : y.scored - x.scored));
        return rows;
    }

    public List<ActivityLog> listActivity(int limit) {
        List<ActivityLog> out = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery("SELECT id, text, time_label, type FROM activity_logs ORDER BY created_at DESC LIMIT ?", new String[]{String.valueOf(limit)})) {
            while (c.moveToNext()) out.add(new ActivityLog(c.getString(0), c.getString(1), c.getString(2), c.getString(3)));
        }
        return out;
    }

    private void addActivity(String text, String type) {
        ContentValues cv = new ContentValues();
        cv.put("id", "a_" + UUID.randomUUID().toString().substring(0, 7));
        cv.put("text", text); cv.put("time_label", "Just now");
        cv.put("type", type); cv.put("created_at", System.currentTimeMillis());
        helper.getWritableDatabase().insert("activity_logs", null, cv);
    }

    public Team findTeam(String id) {
        if (id == null) return null;
        for (Team t : listTeams()) if (t.id.equals(id)) return t;
        return null;
    }

    public void resetDemo() {
        lastScoreUndoMatch = null;
        helper.resetSeedData(helper.getWritableDatabase());
    }

    public static String formatTimer(int sec) {
        int s = Math.max(0, sec);
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }
}
