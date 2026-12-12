package com.arenax.core;

import com.arenax.core.api.ArenaHttpServer;
import com.arenax.core.db.DatabaseManager;
import com.arenax.core.model.*;
import com.arenax.core.service.ArenaService;
import org.junit.jupiter.api.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ArenaServiceTest {

    private Path tempDb;
    private ArenaService service;

    @BeforeEach
    void setUp() throws Exception {
        tempDb = Files.createTempFile("arenax-test-", ".db");
        Files.deleteIfExists(tempDb);
        service = new ArenaService(new DatabaseManager(tempDb));
    }

    @AfterEach
    void tearDown() throws Exception {
        Files.deleteIfExists(tempDb);
        Files.deleteIfExists(Path.of(tempDb.toString() + "-wal"));
        Files.deleteIfExists(Path.of(tempDb.toString() + "-shm"));
    }

    @Test
    void databaseInitializesSchemaAndSeedData() {
        assertEquals(DatabaseManager.SCHEMA_VERSION, service.getDatabaseManager().getSchemaVersion());
        WorkspaceSnapshot snap = service.getWorkspace();
        assertEquals(6, snap.getSports().size());
        assertEquals(5, snap.getVenues().size());
        assertEquals(4, snap.getTournaments().size());
        assertEquals(14, snap.getTeams().size());
        assertEquals(14, snap.getPlayers().size());
        assertEquals(12, snap.getMatches().size());
    }

    @Test
    void dataPersistsAcrossDatabaseReopen() {
        Tournament created = service.saveTournament(new Tournament(
            null, "Spring Invitational 2027", "Football", "League", "Upcoming",
            "2027-02-01", "2027-02-14", "2027-01-25", 8, "v1", false, "Test event"
        ));
        Team team = service.saveTeam(new Team(null, "Falcons United", "FAL", "#EA4C10", "Football", "Chris Lee", created.getId()));
        service.savePlayer(new Player(null, "Sam Park", team.getId(), "Football", "17", "Forward", "Pending"));

        // Reopen DB from same SQLite file
        ArenaService reopened = new ArenaService(new DatabaseManager(tempDb));
        assertTrue(reopened.listTournaments().stream().anyMatch(t -> "Spring Invitational 2027".equals(t.getName())));
        assertTrue(reopened.listTeams().stream().anyMatch(t -> "Falcons United".equals(t.getName())));
        assertTrue(reopened.listPlayers().stream().anyMatch(p -> "Sam Park".equals(p.getName()) && "Pending".equals(p.getStatus())));
    }

    @Test
    void validationGuardsEnforced() {
        assertThrows(ValidationException.class, () ->
            service.saveTournament(new Tournament(null, "Apex Champions Cup 2026", "Football", "League", "Active", "2026-12-10", "2026-12-12", "", 8, "v1", false, ""))
        );
        assertThrows(ValidationException.class, () ->
            service.saveTournament(new Tournament(null, "Bad Dates Cup", "Football", "League", "Active", "2026-12-20", "2026-12-10", "", 8, "v1", false, ""))
        );
        assertThrows(ValidationException.class, () ->
            service.saveTeam(new Team(null, "Solaris FC", "SOL", "#EA4C10", "Football", "X", "t1"))
        );
        assertThrows(ValidationException.class, () ->
            service.deleteTeam("tm7") // Playing in Live match m4
        );
        assertThrows(ValidationException.class, () ->
            service.savePlayer(new Player(null, "Bad Jersey", "tm1", "Football", "abc", "Forward", "Verified"))
        );
        assertFalse(service.checkVenueConflict("v5", "2026-12-15", "18:00").isEmpty()); // Maintenance venue
    }

    @Test
    void rbacEnforcesRolePermissions() {
        service.setActiveRole("Viewer");
        assertThrows(AuthorizationException.class, () -> service.adjustScore("m4", "A", 1));
        assertThrows(AuthorizationException.class, () -> service.verifyPlayer("p6"));

        service.setActiveRole("Referee");
        MatchFixture updated = service.adjustScore("m4", "A", 1);
        assertEquals(3, updated.getScoreA());
        assertThrows(AuthorizationException.class, () -> service.deleteTournament("t4"));
    }

    @Test
    void liveScoringFinalizeAdvancesBracketAndUpdatesStandings() {
        // m4 is Quarterfinal slot 4: tm7 (2) vs tm8 (1)
        MatchFixture scored = service.adjustScore("m4", "A", 1);
        assertEquals(3, scored.getScoreA());

        service.finalizeMatch("m4");
        MatchFixture sf2 = service.listMatches().stream()
            .filter(m -> "t1".equals(m.getTournamentId()) && "Semifinal".equals(m.getRound()) && m.getSlot() == 2)
            .findFirst().orElseThrow();
        assertEquals("tm7", sf2.getTeamBId());

        // Standings for t2 (Cricket)
        List<StandingRow> rows = service.computeStandings("t2", "points", "desc");
        assertFalse(rows.isEmpty());
        assertEquals("tm9", rows.get(0).getTeam().getId());
        assertEquals(3, rows.get(0).getPoints());

        // Undo restores m4 back to Live
        service.undoLastAction();
        MatchFixture restored = service.listMatches().stream().filter(m -> "m4".equals(m.getId())).findFirst().orElseThrow();
        assertEquals("Live", restored.getStatus());
    }

    @Test
    void smartSchedulerRejectsWhenAllTeamsAlreadyPaired() {
        assertThrows(ValidationException.class, () -> service.generateSmartFixtures("t3", "2026-12-19", "v2"));
    }

    @Test
    void smartSchedulerGeneratesUnplayedFixtures() {
        service.saveTeam(new Team(null, "Harbor Hawks", "HBK", "#0284C7", "Basketball", "Alex King", "t3"));
        List<MatchFixture> generated = service.generateSmartFixtures("t3", "2026-12-21", "v2");
        assertEquals(2, generated.size());
        String csv = service.exportStandingsCsv("t2");
        assertTrue(csv.contains("Deccan Royals"));
        String json = service.exportWorkspaceJson();
        assertTrue(json.contains("Apex Champions Cup 2026"));
    }

    @Test
    void embeddedHttpServerServesRestEndpoints() throws Exception {
        ArenaHttpServer server = new ArenaHttpServer(service, 0);
        server.start();
        try {
            HttpClient client = HttpClient.newHttpClient();
            HttpResponse<String> health = client.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getPort() + "/api/v1/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, health.statusCode());
            assertTrue(health.body().contains("\"status\":\"ok\""));

            HttpResponse<String> score = client.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getPort() + "/api/v1/matches/m4/score"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"side\":\"A\",\"delta\":1}"))
                    .build(),
                HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, score.statusCode());
            assertTrue(score.body().contains("\"scoreA\":3"));
        } finally {
            server.stop();
        }
    }
}
