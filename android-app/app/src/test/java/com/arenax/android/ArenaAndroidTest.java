package com.arenax.android;

import com.arenax.android.data.ArenaRepository;
import com.arenax.android.model.ArenaModels.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ArenaAndroidTest {

    @Test
    public void repositoryInitializesAndPersistsInAndroidSqlite() {
        ArenaRepository repo = new ArenaRepository(RuntimeEnvironment.getApplication());
        assertEquals(4, repo.listTournaments().size());
        assertEquals(14, repo.listTeams().size());
        assertEquals(12, repo.listMatches().size());

        repo.saveTournament(new Tournament(null, "Mobile Cup 2027", "Football", "League", "Upcoming",
            "2027-03-01", "2027-03-10", "2027-02-25", 8, "v1", false, "Mobile test"));

        ArenaRepository reopened = new ArenaRepository(RuntimeEnvironment.getApplication());
        assertTrue(reopened.listTournaments().stream().anyMatch(t -> "Mobile Cup 2027".equals(t.name)));
    }

    @Test
    public void liveScoringAndBracketProgressionWorkOnAndroid() {
        ArenaRepository repo = new ArenaRepository(RuntimeEnvironment.getApplication());
        repo.adjustScore("m4", "A", 1);
        MatchFixture updated = repo.getMatch("m4");
        assertNotNull(updated);
        assertEquals(3, updated.scoreA);

        repo.finalizeMatch("m4");
        MatchFixture sf2 = repo.getMatch("m6");
        assertNotNull(sf2);
        assertEquals("tm7", sf2.teamBId);

        List<StandingRow> rows = repo.computeStandings("t2");
        assertFalse(rows.isEmpty());
        assertEquals("tm9", rows.get(0).team.id);
    }

    @Test
    public void mainActivityLaunchesAndNavigatesCleanly() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertNotNull(activity);
        activity.openTab("tournaments");
        activity.openTab("live");
        activity.openTab("brackets");
        activity.openOperation("teams");
        activity.openOperation("players");
        activity.openOperation("leaderboards");
        activity.openOperation("settings");
    }
}
