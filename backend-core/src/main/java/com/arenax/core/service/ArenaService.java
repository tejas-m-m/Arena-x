package com.arenax.core.service;

import com.arenax.core.dao.*;
import com.arenax.core.db.DatabaseManager;
import com.arenax.core.model.*;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.time.LocalDate;
import java.util.*;

/**
 * Core ARENA X business service coordinating validation, RBAC permissions,
 * SQLite persistence, live scoring, bracket progression, smart fixture scheduling,
 * standings computation, and workspace import/export.
 */
public class ArenaService {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final List<String> VALID_ROLES = List.of("Admin", "Tournament Manager", "Referee", "Viewer");
    private static final List<String> VENUE_STATUS_CYCLE = List.of("Available", "In Use", "Maintenance");

    private final DatabaseManager db;
    private final SportDao sportDao;
    private final VenueDao venueDao;
    private final TournamentDao tournamentDao;
    private final TeamDao teamDao;
    private final PlayerDao playerDao;
    private final MatchDao matchDao;
    private final MetaDao metaDao;
    private final Deque<String> undoStack = new ArrayDeque<>();

    public ArenaService() {
        this(new DatabaseManager());
    }

    public ArenaService(DatabaseManager db) {
        this.db = db;
        this.sportDao = new SportDao(db);
        this.venueDao = new VenueDao(db);
        this.tournamentDao = new TournamentDao(db);
        this.teamDao = new TeamDao(db);
        this.playerDao = new PlayerDao(db);
        this.matchDao = new MatchDao(db);
        this.metaDao = new MetaDao(db);
    }

    public DatabaseManager getDatabaseManager() {
        return db;
    }

    public WorkspaceSnapshot getWorkspace() {
        WorkspaceSnapshot snap = new WorkspaceSnapshot();
        snap.setMeta(metaDao.loadSettings());
        snap.setSports(sportDao.findAll());
        snap.setVenues(venueDao.findAll());
        snap.setTournaments(tournamentDao.findAll());
        snap.setTeams(teamDao.findAll());
        snap.setPlayers(playerDao.findAll());
        snap.setMatches(matchDao.findAll());
        snap.setActivity(metaDao.loadActivity(25));
        snap.setNotifications(metaDao.loadNotifications());
        return snap;
    }

    public AppSettings getSettings() {
        return metaDao.loadSettings();
    }

    public boolean canEdit() {
        String role = metaDao.loadSettings().getActiveRole();
        return "Admin".equals(role) || "Tournament Manager".equals(role);
    }

    public boolean canScore() {
        String role = metaDao.loadSettings().getActiveRole();
        return !"Viewer".equals(role);
    }

    private void requireEdit() {
        if (!canEdit()) {
            throw new AuthorizationException("Active role (" + metaDao.loadSettings().getActiveRole() + ") cannot modify tournaments, teams, players, or venues.");
        }
    }

    private void requireScore() {
        if (!canScore()) {
            throw new AuthorizationException("Viewer role has read-only access and cannot score or modify matches.");
        }
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public void pushUndoSnapshot() {
        undoStack.push(GSON.toJson(getWorkspace()));
        while (undoStack.size() > 15) {
            undoStack.removeLast();
        }
    }

    public WorkspaceSnapshot undoLastAction() {
        if (undoStack.isEmpty()) {
            throw new ValidationException("Nothing to undo.");
        }
        String json = undoStack.pop();
        WorkspaceSnapshot prev = GSON.fromJson(json, WorkspaceSnapshot.class);
        metaDao.replaceEntireWorkspace(prev);
        return getWorkspace();
    }

    // ---------- Settings & Preferences ----------

    public AppSettings updateSettings(AppSettings updated) {
        AppSettings current = metaDao.loadSettings();
        if (updated.getOrgName() != null && !updated.getOrgName().isBlank()) current.setOrgName(updated.getOrgName().trim());
        if (updated.getUserName() != null && !updated.getUserName().isBlank()) current.setUserName(updated.getUserName().trim());
        if (updated.getUserEmail() != null) current.setUserEmail(updated.getUserEmail().trim());
        if (updated.getTheme() != null && !updated.getTheme().isBlank()) current.setTheme(updated.getTheme().trim());
        if (updated.getActiveRole() != null) {
            if (!VALID_ROLES.contains(updated.getActiveRole())) {
                throw new ValidationException("Unsupported role: " + updated.getActiveRole());
            }
            current.setActiveRole(updated.getActiveRole());
        }
        current.setSidebarCollapsed(updated.isSidebarCollapsed());
        current.setHideQuickStart(updated.isHideQuickStart());
        current.setModified(true);
        metaDao.saveSettings(current);
        return current;
    }

    public void setTheme(String theme) {
        AppSettings s = metaDao.loadSettings();
        s.setTheme(theme);
        metaDao.saveSettings(s);
    }

    public void setActiveRole(String role) {
        if (!VALID_ROLES.contains(role)) {
            throw new ValidationException("Unsupported role: " + role);
        }
        AppSettings s = metaDao.loadSettings();
        s.setActiveRole(role);
        metaDao.saveSettings(s);
    }

    public void setHideQuickStart(boolean hide) {
        AppSettings s = metaDao.loadSettings();
        s.setHideQuickStart(hide);
        metaDao.saveSettings(s);
    }

    public void markAllNotificationsRead() {
        metaDao.markAllNotificationsRead();
    }

    public void markNotificationRead(String id) {
        metaDao.markNotificationRead(id);
    }

    // ---------- Sports ----------

    public List<SportConfig> listSports() {
        return sportDao.findAll();
    }

    public SportConfig getSportConfig(String name) {
        SportConfig found = sportDao.findByName(name);
        if (found != null) return found;
        return new SportConfig("custom", name == null ? "Custom" : name, "Points", List.of(1), List.of("Period 1", "Period 2", "Final"), List.of("Score", "Foul", "Timeout"), List.of("Player"));
    }

    public SportConfig addCustomSport(String name, String scoreUnit, List<Integer> increments) {
        requireEdit();
        String cleanName = requireNonBlank(name, "Sport name is required.");
        if (sportDao.findByName(cleanName) != null) {
            throw new ValidationException("Sport '" + cleanName + "' already exists.");
        }
        String unit = (scoreUnit == null || scoreUnit.isBlank()) ? "Points" : scoreUnit.trim();
        List<Integer> validIncs = new ArrayList<>();
        if (increments != null) {
            for (Integer i : increments) {
                if (i != null && i > 0) validIncs.add(i);
            }
        }
        if (validIncs.isEmpty()) validIncs.add(1);
        SportConfig sc = new SportConfig(
            "sp_" + UUID.randomUUID().toString().substring(0, 7),
            cleanName,
            unit,
            validIncs,
            List.of("Period 1", "Period 2", "Final"),
            List.of("Score", "Foul", "Timeout"),
            List.of("Player", "Captain")
        );
        sportDao.insert(sc);
        recordActivity("Added custom sport \"" + cleanName + "\"", "info");
        return sc;
    }

    // ---------- Tournaments ----------

    public List<Tournament> listTournaments() {
        return tournamentDao.findAll();
    }

    public Tournament saveTournament(Tournament input) {
        requireEdit();
        String name = requireNonBlank(input.getName(), "Tournament name is required.");
        boolean isNew = input.getId() == null || input.getId().isBlank() || tournamentDao.findById(input.getId()) == null;
        String id = isNew ? "t_" + UUID.randomUUID().toString().substring(0, 7) : input.getId();

        if (tournamentDao.existsByNameIgnoreCase(name, isNew ? "" : id)) {
            throw new ValidationException("A tournament named '" + name + "' already exists.");
        }
        if (input.getStartDate() != null && !input.getStartDate().isBlank()
            && input.getEndDate() != null && !input.getEndDate().isBlank()
            && input.getEndDate().compareTo(input.getStartDate()) < 0) {
            throw new ValidationException("End date must be on or after start date.");
        }
        int maxTeams = input.getMaxTeams() > 0 ? input.getMaxTeams() : 8;
        Tournament entity = new Tournament(
            id,
            name,
            requireNonBlank(input.getSport(), "Sport is required."),
            requireNonBlank(input.getFormat(), "Format is required."),
            requireNonBlank(input.getStatus(), "Status is required."),
            input.getStartDate(),
            input.getEndDate(),
            input.getRegDeadline(),
            maxTeams,
            input.getVenueId(),
            input.isFeatured(),
            input.getDescription() == null ? "" : input.getDescription().trim()
        );
        tournamentDao.save(entity, isNew);
        recordActivity((isNew ? "Launched " + entity.getSport() + " tournament " : "Updated tournament ") + "\"" + name + "\"", "info");
        return entity;
    }

    public void deleteTournament(String id) {
        requireEdit();
        Tournament t = tournamentDao.findById(id);
        if (t == null) throw new ValidationException("Tournament not found.");
        pushUndoSnapshot();
        tournamentDao.delete(id);
        recordActivity("Deleted tournament \"" + t.getName() + "\"", "info");
    }

    // ---------- Teams ----------

    public List<Team> listTeams() {
        return teamDao.findAll();
    }

    public Team saveTeam(Team input) {
        requireEdit();
        String name = requireNonBlank(input.getName(), "Team name is required.");
        String shortCode = requireNonBlank(input.getShortCode(), "Short code is required.").toUpperCase(Locale.ROOT);
        if (shortCode.length() > 4) shortCode = shortCode.substring(0, 4);
        String captain = requireNonBlank(input.getCaptain(), "Captain name is required.");
        boolean isNew = input.getId() == null || input.getId().isBlank() || teamDao.findById(input.getId()) == null;
        String id = isNew ? "tm_" + UUID.randomUUID().toString().substring(0, 7) : input.getId();

        if (teamDao.existsByNameIgnoreCase(name, isNew ? "" : id)) {
            throw new ValidationException("A team named '" + name + "' already exists.");
        }
        String color = (input.getColor() == null || input.getColor().isBlank()) ? "#EA4C10" : input.getColor().trim();
        Team tm = new Team(id, name, shortCode, color, requireNonBlank(input.getSport(), "Sport is required."), captain, input.getTournamentId());
        teamDao.save(tm, isNew);
        recordActivity((isNew ? "Registered team " : "Updated team ") + "\"" + name + "\"", "team");
        return tm;
    }

    public void deleteTeam(String id) {
        requireEdit();
        Team tm = teamDao.findById(id);
        if (tm == null) throw new ValidationException("Team not found.");
        boolean inLive = matchDao.findAll().stream()
            .anyMatch(m -> "Live".equals(m.getStatus()) && (id.equals(m.getTeamAId()) || id.equals(m.getTeamBId())));
        if (inLive) {
            throw new ValidationException("Cannot remove a team currently playing in a Live match.");
        }
        pushUndoSnapshot();
        teamDao.delete(id);
        recordActivity("Removed team \"" + tm.getName() + "\"", "info");
    }

    // ---------- Players ----------

    public List<Player> listPlayers() {
        return playerDao.findAll();
    }

    public Player savePlayer(Player input) {
        requireEdit();
        String name = requireNonBlank(input.getName(), "Player name is required.");
        String jersey = input.getJersey() == null ? "" : input.getJersey().trim();
        if (!jersey.isEmpty()) {
            try {
                int num = Integer.parseInt(jersey);
                if (num < 0 || num > 999) throw new ValidationException("Jersey number must be between 0 and 999.");
            } catch (NumberFormatException e) {
                throw new ValidationException("Jersey number must be numeric.");
            }
        }
        String status = ("Pending".equals(input.getStatus())) ? "Pending" : "Verified";
        boolean isNew = input.getId() == null || input.getId().isBlank() || playerDao.findById(input.getId()) == null;
        String id = isNew ? "p_" + UUID.randomUUID().toString().substring(0, 7) : input.getId();

        Player p = new Player(
            id,
            name,
            input.getTeamId(),
            requireNonBlank(input.getSport(), "Sport is required."),
            jersey,
            (input.getPosition() == null || input.getPosition().isBlank()) ? "Player" : input.getPosition().trim(),
            status
        );
        playerDao.save(p, isNew);
        recordActivity((isNew ? "Registered player " : "Updated player ") + "\"" + name + "\"", "info");
        return p;
    }

    public Player verifyPlayer(String id) {
        requireEdit();
        Player p = playerDao.findById(id);
        if (p == null) throw new ValidationException("Player not found.");
        p.setStatus("Verified");
        playerDao.save(p, false);
        recordActivity("Verified player profile for " + p.getName(), "info");
        return p;
    }

    public void deletePlayer(String id) {
        requireEdit();
        Player p = playerDao.findById(id);
        if (p == null) throw new ValidationException("Player not found.");
        pushUndoSnapshot();
        playerDao.delete(id);
        recordActivity("Removed player \"" + p.getName() + "\"", "info");
    }

    // ---------- Venues ----------

    public List<Venue> listVenues() {
        return venueDao.findAll();
    }

    public Venue addVenue(Venue input) {
        requireEdit();
        String name = requireNonBlank(input.getName(), "Venue name is required.");
        String location = requireNonBlank(input.getLocation(), "Location is required.");
        int cap = input.getCapacity() > 0 ? input.getCapacity() : 1000;
        String status = VENUE_STATUS_CYCLE.contains(input.getStatus()) ? input.getStatus() : "Available";
        List<String> sports = (input.getSports() == null || input.getSports().isEmpty()) ? List.of("Football", "Basketball") : input.getSports();
        Venue v = new Venue("v_" + UUID.randomUUID().toString().substring(0, 7), name, location, cap, sports, status);
        venueDao.insert(v);
        recordActivity("Added venue \"" + name + "\"", "info");
        return v;
    }

    public Venue cycleVenueStatus(String id) {
        requireEdit();
        Venue v = venueDao.findById(id);
        if (v == null) throw new ValidationException("Venue not found.");
        int idx = VENUE_STATUS_CYCLE.indexOf(v.getStatus());
        v.setStatus(VENUE_STATUS_CYCLE.get((idx + 1) % VENUE_STATUS_CYCLE.size()));
        venueDao.update(v);
        recordActivity("Venue \"" + v.getName() + "\" marked " + v.getStatus(), "info");
        return v;
    }

    public void deleteVenue(String id) {
        requireEdit();
        Venue v = venueDao.findById(id);
        if (v == null) throw new ValidationException("Venue not found.");
        boolean inUse = matchDao.findAll().stream()
            .anyMatch(m -> id.equals(m.getVenueId()) && !"Completed".equals(m.getStatus()));
        if (inUse) {
            throw new ValidationException("Venue has active or scheduled fixtures and cannot be removed.");
        }
        pushUndoSnapshot();
        venueDao.delete(id);
        recordActivity("Removed venue \"" + v.getName() + "\"", "info");
    }

    // ---------- Matches, Scheduling & Live Scoring ----------

    public List<MatchFixture> listMatches() {
        return matchDao.findAll();
    }

    public String checkVenueConflict(String venueId, String date, String time) {
        if (venueId == null || venueId.isBlank()) return "";
        Venue v = venueDao.findById(venueId);
        if (v != null && "Maintenance".equals(v.getStatus())) {
            return "Selected venue (" + v.getName() + ") is currently under Maintenance.";
        }
        if (date != null && time != null) {
            boolean clash = matchDao.findAll().stream()
                .anyMatch(m -> venueId.equals(m.getVenueId()) && date.equals(m.getDate()) && time.equals(m.getTime()));
            if (clash && v != null) {
                return "Scheduling conflict: " + v.getName() + " already hosts a match at " + time + " on " + date + ".";
            }
        }
        return "";
    }

    public MatchFixture scheduleMatch(MatchFixture input) {
        requireEdit();
        Tournament t = tournamentDao.findById(input.getTournamentId());
        if (t == null) throw new ValidationException("Select a valid tournament.");
        if (input.getTeamAId() == null || input.getTeamBId() == null || input.getTeamAId().equals(input.getTeamBId())) {
            throw new ValidationException("Select two different teams.");
        }
        int nextSlot = matchDao.findAll().size() + 1;
        MatchFixture m = new MatchFixture(
            "m_" + UUID.randomUUID().toString().substring(0, 7),
            t.getId(),
            t.getSport(),
            (input.getRound() == null || input.getRound().isBlank()) ? "Match" : input.getRound().trim(),
            nextSlot,
            input.getTeamAId(),
            input.getTeamBId(),
            0,
            0,
            "Scheduled",
            input.getDate(),
            input.getTime(),
            input.getVenueId(),
            "Not Started",
            0,
            List.of()
        );
        matchDao.save(m, true);
        Team a = teamDao.findById(m.getTeamAId());
        Team b = teamDao.findById(m.getTeamBId());
        recordActivity("Scheduled " + (a != null ? a.getName() : "TBD") + " vs " + (b != null ? b.getName() : "TBD"), "info");
        return m;
    }

    public List<List<Team>> previewSmartPairings(String tournamentId) {
        List<Team> teams = teamDao.findAll().stream().filter(tm -> tournamentId.equals(tm.getTournamentId())).toList();
        List<MatchFixture> existing = matchDao.findAll().stream().filter(m -> tournamentId.equals(m.getTournamentId())).toList();
        List<List<Team>> pairs = new ArrayList<>();
        for (int i = 0; i < teams.size(); i++) {
            for (int j = i + 1; j < teams.size(); j++) {
                Team t1 = teams.get(i);
                Team t2 = teams.get(j);
                boolean played = existing.stream().anyMatch(m ->
                    (t1.getId().equals(m.getTeamAId()) && t2.getId().equals(m.getTeamBId())) ||
                    (t2.getId().equals(m.getTeamAId()) && t1.getId().equals(m.getTeamBId()))
                );
                if (!played && pairs.size() < 4) {
                    pairs.add(List.of(t1, t2));
                }
            }
        }
        return pairs;
    }

    public List<MatchFixture> generateSmartFixtures(String tournamentId, String startDateIso, String venueId) {
        requireEdit();
        Tournament t = tournamentDao.findById(tournamentId);
        if (t == null) throw new ValidationException("Tournament not found.");
        List<List<Team>> pairs = previewSmartPairings(tournamentId);
        if (pairs.isEmpty()) {
            throw new ValidationException("No new pairings available for this tournament (or fewer than 2 teams assigned).");
        }
        LocalDate base = LocalDate.parse((startDateIso == null || startDateIso.isBlank()) ? "2026-12-16" : startDateIso);
        int baseCount = matchDao.findAll().size();
        List<MatchFixture> created = new ArrayList<>();
        for (int i = 0; i < pairs.size(); i++) {
            Team a = pairs.get(i).get(0);
            Team b = pairs.get(i).get(1);
            String round = "League".equals(t.getFormat()) ? ("League Match " + (baseCount + i + 1)) : "Scheduled Round";
            created.add(new MatchFixture(
                "m_" + UUID.randomUUID().toString().substring(0, 7),
                t.getId(),
                t.getSport(),
                round,
                i + 1,
                a.getId(),
                b.getId(),
                0,
                0,
                "Scheduled",
                base.plusDays(i).toString(),
                "18:30",
                venueId,
                "Not Started",
                0,
                List.of()
            ));
        }
        matchDao.saveBatch(created);
        recordActivity("Smart Scheduler created " + created.size() + " fixture(s) for " + t.getName(), "info");
        return created;
    }

    public MatchFixture startMatch(String matchId) {
        requireScore();
        MatchFixture m = requireMatch(matchId);
        if ("Completed".equals(m.getStatus())) {
            throw new ValidationException("Completed matches cannot be restarted.");
        }
        SportConfig sp = getSportConfig(m.getSport());
        m.setStatus("Live");
        if (m.getPeriod() == null || "Not Started".equals(m.getPeriod())) {
            m.setPeriod(sp.getPeriods().isEmpty() ? "Live" : sp.getPeriods().get(0));
        }
        matchDao.save(m, false);
        Team a = teamDao.findById(m.getTeamAId());
        Team b = teamDao.findById(m.getTeamBId());
        recordActivity("Match started: " + (a != null ? a.getName() : "TBD") + " vs " + (b != null ? b.getName() : "TBD"), "live");
        return matchDao.findById(matchId);
    }

    public MatchFixture adjustScore(String matchId, String side, int delta) {
        requireScore();
        MatchFixture m = requireMatch(matchId);
        if ("Completed".equals(m.getStatus())) {
            throw new ValidationException("Cannot adjust score of a completed match.");
        }
        pushUndoSnapshot();
        SportConfig sp = getSportConfig(m.getSport());
        if ("Scheduled".equals(m.getStatus())) {
            m.setStatus("Live");
            m.setPeriod(sp.getPeriods().isEmpty() ? "Live" : sp.getPeriods().get(0));
        }
        if ("A".equalsIgnoreCase(side)) {
            m.setScoreA(Math.max(0, m.getScoreA() + delta));
        } else if ("B".equalsIgnoreCase(side)) {
            m.setScoreB(Math.max(0, m.getScoreB() + delta));
        } else {
            throw new ValidationException("Side must be 'A' or 'B'.");
        }
        matchDao.save(m, false);
        if (delta > 0) {
            Team tm = teamDao.findById("A".equalsIgnoreCase(side) ? m.getTeamAId() : m.getTeamBId());
            String label = "+" + delta + " " + sp.getScoreUnit() + " — " + (tm != null ? tm.getName() + " (" + tm.getShortCode() + ")" : side);
            matchDao.appendEvent(matchId, new MatchEvent(formatTimer(m.getElapsedSec()), label));
        }
        metaDao.markModified();
        return matchDao.findById(matchId);
    }

    public MatchFixture nextPeriod(String matchId) {
        requireScore();
        MatchFixture m = requireMatch(matchId);
        List<String> periods = getSportConfig(m.getSport()).getPeriods();
        if (!periods.isEmpty()) {
            int idx = periods.indexOf(m.getPeriod());
            m.setPeriod(periods.get((idx + 1) % periods.size()));
            matchDao.save(m, false);
            metaDao.markModified();
        }
        return matchDao.findById(matchId);
    }

    public MatchFixture updateElapsed(String matchId, int elapsedSec) {
        requireScore();
        MatchFixture m = requireMatch(matchId);
        m.setElapsedSec(Math.max(0, elapsedSec));
        matchDao.save(m, false);
        return m;
    }

    public MatchFixture addMatchEvent(String matchId, String eventText) {
        requireScore();
        MatchFixture m = requireMatch(matchId);
        if ("Completed".equals(m.getStatus())) {
            throw new ValidationException("Cannot log events on a completed match.");
        }
        String text = requireNonBlank(eventText, "Event description is required.");
        matchDao.appendEvent(matchId, new MatchEvent(formatTimer(m.getElapsedSec()), text));
        metaDao.markModified();
        return matchDao.findById(matchId);
    }

    public MatchFixture finalizeMatch(String matchId) {
        requireScore();
        MatchFixture m = requireMatch(matchId);
        if (m.getTeamAId() == null || m.getTeamBId() == null) {
            throw new ValidationException("Both teams must be assigned before finalizing.");
        }
        pushUndoSnapshot();
        m.setStatus("Completed");
        m.setPeriod("Full Time");
        matchDao.save(m, false);
        advanceBracketWinner(m);
        Team a = teamDao.findById(m.getTeamAId());
        Team b = teamDao.findById(m.getTeamBId());
        recordActivity("Final: " + (a != null ? a.getName() : "TBD") + " " + m.getScoreA() + "–" + m.getScoreB() + " " + (b != null ? b.getName() : "TBD"), "result");
        return matchDao.findById(matchId);
    }

    public MatchFixture quickAdvanceBracketMatch(String matchId, String winnerSide) {
        requireScore();
        MatchFixture m = requireMatch(matchId);
        if (m.getTeamAId() == null || m.getTeamBId() == null) {
            throw new ValidationException("Match does not have both teams assigned.");
        }
        pushUndoSnapshot();
        if ("A".equalsIgnoreCase(winnerSide)) {
            m.setScoreA(Math.max(m.getScoreA(), m.getScoreB() + 1));
        } else {
            m.setScoreB(Math.max(m.getScoreB(), m.getScoreA() + 1));
        }
        m.setStatus("Completed");
        m.setPeriod("Full Time");
        matchDao.save(m, false);
        advanceBracketWinner(m);
        Team win = teamDao.findById("A".equalsIgnoreCase(winnerSide) ? m.getTeamAId() : m.getTeamBId());
        recordActivity((win != null ? win.getName() : "Team") + " advanced in " + m.getRound(), "result");
        return matchDao.findById(matchId);
    }

    private void advanceBracketWinner(MatchFixture match) {
        if (match.getScoreA() == match.getScoreB()) return;
        String winnerId = match.getScoreA() > match.getScoreB() ? match.getTeamAId() : match.getTeamBId();
        List<MatchFixture> all = matchDao.findAll();
        if ("Quarterfinal".equals(match.getRound())) {
            int targetSlot = (int) Math.ceil(Math.max(1, match.getSlot()) / 2.0);
            all.stream()
                .filter(x -> match.getTournamentId().equals(x.getTournamentId()) && "Semifinal".equals(x.getRound()) && x.getSlot() == targetSlot)
                .findFirst()
                .ifPresent(semi -> {
                    if (match.getSlot() % 2 == 1) semi.setTeamAId(winnerId);
                    else semi.setTeamBId(winnerId);
                    matchDao.save(semi, false);
                });
        } else if ("Semifinal".equals(match.getRound())) {
            all.stream()
                .filter(x -> match.getTournamentId().equals(x.getTournamentId()) && "Final".equals(x.getRound()))
                .findFirst()
                .ifPresent(fin -> {
                    if (match.getSlot() == 1) fin.setTeamAId(winnerId);
                    else fin.setTeamBId(winnerId);
                    matchDao.save(fin, false);
                });
        }
    }

    // ---------- Standings & Exports ----------

    public List<StandingRow> computeStandings(String tournamentId, String sortBy, String sortDir) {
        boolean all = tournamentId == null || tournamentId.isBlank() || "All".equals(tournamentId);
        List<Team> teams = teamDao.findAll().stream()
            .filter(t -> all || tournamentId.equals(t.getTournamentId()))
            .toList();
        List<MatchFixture> completed = matchDao.findAll().stream()
            .filter(m -> "Completed".equals(m.getStatus()) && (all || tournamentId.equals(m.getTournamentId())))
            .toList();

        Map<String, StandingRow> map = new LinkedHashMap<>();
        for (Team t : teams) {
            map.put(t.getId(), new StandingRow(t));
        }
        for (MatchFixture m : completed) {
            StandingRow a = map.get(m.getTeamAId());
            StandingRow b = map.get(m.getTeamBId());
            if (a == null || b == null) continue;
            a.setPlayed(a.getPlayed() + 1);
            b.setPlayed(b.getPlayed() + 1);
            a.setScored(a.getScored() + m.getScoreA());
            a.setConceded(a.getConceded() + m.getScoreB());
            b.setScored(b.getScored() + m.getScoreB());
            b.setConceded(b.getConceded() + m.getScoreA());
            if (m.getScoreA() > m.getScoreB()) {
                a.setWon(a.getWon() + 1); a.setPoints(a.getPoints() + 3); a.getForm().add("W");
                b.setLost(b.getLost() + 1); b.getForm().add("L");
            } else if (m.getScoreB() > m.getScoreA()) {
                b.setWon(b.getWon() + 1); b.setPoints(b.getPoints() + 3); b.getForm().add("W");
                a.setLost(a.getLost() + 1); a.getForm().add("L");
            } else {
                a.setDrawn(a.getDrawn() + 1); a.setPoints(a.getPoints() + 1); a.getForm().add("D");
                b.setDrawn(b.getDrawn() + 1); b.setPoints(b.getPoints() + 1); b.getForm().add("D");
            }
        }
        List<StandingRow> rows = new ArrayList<>(map.values());
        for (StandingRow r : rows) {
            r.setDiff(r.getScored() - r.getConceded());
            if (r.getForm().size() > 5) {
                r.setForm(new ArrayList<>(r.getForm().subList(r.getForm().size() - 5, r.getForm().size())));
            }
        }
        String key = (sortBy == null || sortBy.isBlank()) ? "points" : sortBy;
        int dir = "asc".equalsIgnoreCase(sortDir) ? 1 : -1;
        rows.sort((x, y) -> {
            int vx = metric(x, key), vy = metric(y, key);
            if (vx != vy) return (vx - vy) * dir;
            if (y.getDiff() != x.getDiff()) return y.getDiff() - x.getDiff();
            return y.getScored() - x.getScored();
        });
        return rows;
    }

    private int metric(StandingRow r, String key) {
        return switch (key) {
            case "played" -> r.getPlayed();
            case "won" -> r.getWon();
            case "drawn" -> r.getDrawn();
            case "lost" -> r.getLost();
            case "diff" -> r.getDiff();
            default -> r.getPoints();
        };
    }

    public String exportStandingsCsv(String tournamentId) {
        List<StandingRow> rows = computeStandings(tournamentId, "points", "desc");
        StringBuilder sb = new StringBuilder("Rank,Team,Sport,Played,Won,Drawn,Lost,Diff,Points\n");
        for (int i = 0; i < rows.size(); i++) {
            StandingRow r = rows.get(i);
            sb.append(i + 1).append(',')
              .append('"').append(r.getTeam().getName().replace("\"", "\"\"")).append('"').append(',')
              .append('"').append(r.getTeam().getSport()).append('"').append(',')
              .append(r.getPlayed()).append(',')
              .append(r.getWon()).append(',')
              .append(r.getDrawn()).append(',')
              .append(r.getLost()).append(',')
              .append(r.getDiff()).append(',')
              .append(r.getPoints()).append('\n');
        }
        return sb.toString();
    }

    public String exportWorkspaceJson() {
        return GSON.toJson(getWorkspace());
    }

    public WorkspaceSnapshot importWorkspaceJson(String json) {
        WorkspaceSnapshot snap;
        try {
            snap = GSON.fromJson(json, WorkspaceSnapshot.class);
        } catch (Exception e) {
            throw new ValidationException("Invalid workspace JSON format.");
        }
        if (snap == null || snap.getTournaments() == null) {
            throw new ValidationException("Workspace JSON is missing tournaments array.");
        }
        pushUndoSnapshot();
        metaDao.replaceEntireWorkspace(snap);
        return getWorkspace();
    }

    public WorkspaceSnapshot resetDemo() {
        undoStack.clear();
        db.resetToSeedData();
        return getWorkspace();
    }

    // ---------- Helpers ----------

    private MatchFixture requireMatch(String id) {
        MatchFixture m = matchDao.findById(id);
        if (m == null) throw new ValidationException("Match not found: " + id);
        return m;
    }

    private String requireNonBlank(String val, String msg) {
        if (val == null || val.trim().isEmpty()) throw new ValidationException(msg);
        return val.trim();
    }

    private void recordActivity(String text, String type) {
        metaDao.markModified();
        metaDao.addActivity(new ActivityLog("a_" + UUID.randomUUID().toString().substring(0, 7), text, "Just now", type));
    }

    public static String formatTimer(int sec) {
        int safe = Math.max(0, sec);
        return String.format("%02d:%02d", safe / 60, safe % 60);
    }
}
