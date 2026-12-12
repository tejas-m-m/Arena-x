package com.arenax.android.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.widget.*;

import com.arenax.android.data.ArenaRepository;
import com.arenax.android.model.ArenaModels.*;

import java.util.*;

/** Native Android dialogs for creating/editing tournaments, teams, players, matches, venues, and workspaces. */
public final class ArenaDialogs {
    private static final String[] COLORS = {"#EA4C10", "#0284C7", "#16A34A", "#9333EA", "#DC2626", "#CA8A04", "#0D9488", "#4F46E5"};

    private ArenaDialogs() {}

    public static void openTournamentDialog(Context c, ArenaRepository repo, Tournament existing, Runnable onDone) {
        if (!repo.canEdit()) { ArenaUi.toast(c, "Admin or Manager role required."); return; }
        ScrollView sv = new ScrollView(c);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = ArenaUi.dp(c, 16);
        box.setPadding(pad, pad, pad, pad);

        EditText nameIn = new EditText(c); nameIn.setHint("Tournament Name *");
        if (existing != null) nameIn.setText(existing.name);

        List<SportConfig> sports = repo.listSports();
        Spinner sportSpin = new Spinner(c);
        List<String> sportNames = sports.stream().map(s -> s.name).toList();
        sportSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, sportNames));
        if (existing != null) sportSpin.setSelection(Math.max(0, sportNames.indexOf(existing.sport)));

        List<String> formats = List.of("Single Elimination", "Double Elimination", "Round Robin", "League");
        Spinner fmtSpin = new Spinner(c);
        fmtSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, formats));
        if (existing != null) fmtSpin.setSelection(Math.max(0, formats.indexOf(existing.format)));

        List<String> statuses = List.of("Registration Open", "Active", "Upcoming", "Completed");
        Spinner stSpin = new Spinner(c);
        stSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, statuses));
        if (existing != null) stSpin.setSelection(Math.max(0, statuses.indexOf(existing.status)));

        EditText startIn = new EditText(c); startIn.setHint("Start Date (YYYY-MM-DD)");
        startIn.setText(existing != null ? existing.startDate : "2026-12-20");
        EditText endIn = new EditText(c); endIn.setHint("End Date (YYYY-MM-DD)");
        endIn.setText(existing != null ? existing.endDate : "2026-12-28");
        EditText maxIn = new EditText(c); maxIn.setHint("Max Teams (e.g. 8)");
        maxIn.setText(String.valueOf(existing != null ? existing.maxTeams : 8));
        EditText descIn = new EditText(c); descIn.setHint("Description");
        if (existing != null) descIn.setText(existing.description);
        CheckBox featCheck = new CheckBox(c); featCheck.setText("Feature on Overview Hero Stage");
        if (existing != null) featCheck.setChecked(existing.featured);

        box.addView(lbl(c, "Tournament Name *")); box.addView(nameIn);
        box.addView(lbl(c, "Sport")); box.addView(sportSpin);
        box.addView(lbl(c, "Format")); box.addView(fmtSpin);
        box.addView(lbl(c, "Status")); box.addView(stSpin);
        box.addView(lbl(c, "Start Date")); box.addView(startIn);
        box.addView(lbl(c, "End Date")); box.addView(endIn);
        box.addView(lbl(c, "Max Teams")); box.addView(maxIn);
        box.addView(lbl(c, "Description")); box.addView(descIn);
        box.addView(featCheck);
        sv.addView(box);

        new AlertDialog.Builder(c)
            .setTitle(existing != null ? "Edit Tournament" : "New Tournament")
            .setView(sv)
            .setNegativeButton("Cancel", null)
            .setPositiveButton(existing != null ? "Save" : "Create", (d, w) -> {
                try {
                    int maxT = Integer.parseInt(maxIn.getText().toString().trim());
                    List<Venue> vs = repo.listVenues();
                    Tournament t = new Tournament(
                        existing != null ? existing.id : null,
                        nameIn.getText().toString(),
                        sportSpin.getSelectedItem().toString(),
                        fmtSpin.getSelectedItem().toString(),
                        stSpin.getSelectedItem().toString(),
                        startIn.getText().toString().trim(),
                        endIn.getText().toString().trim(),
                        startIn.getText().toString().trim(),
                        maxT,
                        vs.isEmpty() ? "" : vs.get(0).id,
                        featCheck.isChecked(),
                        descIn.getText().toString()
                    );
                    repo.saveTournament(t);
                    ArenaUi.toast(c, existing != null ? "Tournament updated!" : "Tournament created!");
                    if (onDone != null) onDone.run();
                } catch (Exception ex) {
                    ArenaUi.toast(c, ex.getMessage());
                }
            }).show();
    }

    public static void openTournamentWorkspace(Context c, ArenaRepository repo, Tournament t, Runnable onJumpBracket, Runnable onScoreMatch) {
        List<Team> teams = repo.listTeams().stream().filter(tm -> t.id.equals(tm.tournamentId)).toList();
        List<MatchFixture> matches = repo.listMatches().stream().filter(m -> t.id.equals(m.tournamentId)).toList();
        List<StandingRow> standings = repo.computeStandings(t.id);
        long done = matches.stream().filter(m -> "Completed".equals(m.status)).count();

        StringBuilder sb = new StringBuilder();
        sb.append(t.sport).append(" · ").append(t.format).append(" (").append(t.status).append(")\n");
        sb.append("Window: ").append(t.startDate).append(" to ").append(t.endDate).append("\n\n");
        sb.append("Teams (").append(teams.size()).append("/").append(t.maxTeams).append("):\n");
        for (Team tm : teams) sb.append(" • ").append(tm.name).append(" (").append(tm.shortCode).append(")\n");
        sb.append("\nFixtures (").append(done).append("/").append(matches.size()).append(" done)\n");
        if (!standings.isEmpty()) {
            sb.append("\nTop Standings:\n");
            for (int i = 0; i < Math.min(4, standings.size()); i++) {
                StandingRow r = standings.get(i);
                sb.append(" #").append(i + 1).append(" ").append(r.team.name).append(" — ").append(r.points).append(" pts\n");
            }
        }
        new AlertDialog.Builder(c)
            .setTitle(t.name)
            .setMessage(sb.toString())
            .setNeutralButton("Open Bracket", (d, w) -> { if (onJumpBracket != null) onJumpBracket.run(); })
            .setPositiveButton("Close", null)
            .show();
    }

    public static void openTeamDialog(Context c, ArenaRepository repo, Team existing, Runnable onDone) {
        if (!repo.canEdit()) { ArenaUi.toast(c, "Admin or Manager role required."); return; }
        ScrollView sv = new ScrollView(c);
        LinearLayout box = new LinearLayout(c); box.setOrientation(LinearLayout.VERTICAL);
        int pad = ArenaUi.dp(c, 16); box.setPadding(pad, pad, pad, pad);

        EditText nameIn = new EditText(c); nameIn.setHint("Team Name *");
        EditText shortIn = new EditText(c); shortIn.setHint("Short Code (max 4) *");
        EditText capIn = new EditText(c); capIn.setHint("Captain *");
        if (existing != null) { nameIn.setText(existing.name); shortIn.setText(existing.shortCode); capIn.setText(existing.captain); }

        List<String> sportNames = repo.listSports().stream().map(s -> s.name).toList();
        Spinner sportSpin = new Spinner(c);
        sportSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, sportNames));
        if (existing != null) sportSpin.setSelection(Math.max(0, sportNames.indexOf(existing.sport)));

        List<Tournament> ts = repo.listTournaments();
        List<String> tNames = new ArrayList<>(); tNames.add("Unassigned");
        ts.forEach(t -> tNames.add(t.name));
        Spinner tSpin = new Spinner(c);
        tSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, tNames));
        if (existing != null && !existing.tournamentId.isEmpty()) {
            for (int i = 0; i < ts.size(); i++) if (ts.get(i).id.equals(existing.tournamentId)) tSpin.setSelection(i + 1);
        }

        Spinner colSpin = new Spinner(c);
        colSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, COLORS));
        if (existing != null) colSpin.setSelection(Math.max(0, Arrays.asList(COLORS).indexOf(existing.color)));

        box.addView(lbl(c, "Team Name *")); box.addView(nameIn);
        box.addView(lbl(c, "Short Code *")); box.addView(shortIn);
        box.addView(lbl(c, "Captain *")); box.addView(capIn);
        box.addView(lbl(c, "Sport")); box.addView(sportSpin);
        box.addView(lbl(c, "Tournament")); box.addView(tSpin);
        box.addView(lbl(c, "Club Color")); box.addView(colSpin);
        sv.addView(box);

        new AlertDialog.Builder(c)
            .setTitle(existing != null ? "Edit Team" : "Register Team")
            .setView(sv)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (d, w) -> {
                try {
                    int tIdx = tSpin.getSelectedItemPosition();
                    String tid = tIdx <= 0 ? "" : ts.get(tIdx - 1).id;
                    repo.saveTeam(new Team(
                        existing != null ? existing.id : null,
                        nameIn.getText().toString(),
                        shortIn.getText().toString(),
                        colSpin.getSelectedItem().toString(),
                        sportSpin.getSelectedItem().toString(),
                        capIn.getText().toString(),
                        tid
                    ));
                    ArenaUi.toast(c, "Team saved!");
                    if (onDone != null) onDone.run();
                } catch (Exception ex) { ArenaUi.toast(c, ex.getMessage()); }
            }).show();
    }

    public static void openPlayerDialog(Context c, ArenaRepository repo, Player existing, Runnable onDone) {
        if (!repo.canEdit()) { ArenaUi.toast(c, "Admin or Manager role required."); return; }
        ScrollView sv = new ScrollView(c);
        LinearLayout box = new LinearLayout(c); box.setOrientation(LinearLayout.VERTICAL);
        int pad = ArenaUi.dp(c, 16); box.setPadding(pad, pad, pad, pad);

        EditText nameIn = new EditText(c); nameIn.setHint("Full Name *");
        EditText posIn = new EditText(c); posIn.setHint("Position / Role"); posIn.setText("Forward");
        EditText jerIn = new EditText(c); jerIn.setHint("Jersey # (0-999)");
        if (existing != null) { nameIn.setText(existing.name); posIn.setText(existing.position); jerIn.setText(existing.jersey); }

        List<Team> teams = repo.listTeams();
        List<String> tmNames = new ArrayList<>(); tmNames.add("Unassigned");
        teams.forEach(t -> tmNames.add(t.name));
        Spinner tmSpin = new Spinner(c);
        tmSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, tmNames));
        if (existing != null && !existing.teamId.isEmpty()) {
            for (int i = 0; i < teams.size(); i++) if (teams.get(i).id.equals(existing.teamId)) tmSpin.setSelection(i + 1);
        }

        List<String> sportNames = repo.listSports().stream().map(s -> s.name).toList();
        Spinner spSpin = new Spinner(c);
        spSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, sportNames));
        if (existing != null) spSpin.setSelection(Math.max(0, sportNames.indexOf(existing.sport)));

        Spinner stSpin = new Spinner(c);
        stSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, List.of("Verified", "Pending")));
        if (existing != null && "Pending".equals(existing.status)) stSpin.setSelection(1);

        box.addView(lbl(c, "Full Name *")); box.addView(nameIn);
        box.addView(lbl(c, "Team")); box.addView(tmSpin);
        box.addView(lbl(c, "Sport")); box.addView(spSpin);
        box.addView(lbl(c, "Position")); box.addView(posIn);
        box.addView(lbl(c, "Jersey #")); box.addView(jerIn);
        box.addView(lbl(c, "Status")); box.addView(stSpin);
        sv.addView(box);

        new AlertDialog.Builder(c)
            .setTitle(existing != null ? "Edit Player" : "Add Player")
            .setView(sv)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (d, w) -> {
                try {
                    int idx = tmSpin.getSelectedItemPosition();
                    String teamId = idx <= 0 ? "" : teams.get(idx - 1).id;
                    repo.savePlayer(new Player(
                        existing != null ? existing.id : null,
                        nameIn.getText().toString(),
                        teamId,
                        spSpin.getSelectedItem().toString(),
                        jerIn.getText().toString(),
                        posIn.getText().toString(),
                        stSpin.getSelectedItem().toString()
                    ));
                    ArenaUi.toast(c, "Player saved!");
                    if (onDone != null) onDone.run();
                } catch (Exception ex) { ArenaUi.toast(c, ex.getMessage()); }
            }).show();
    }

    public static void openScheduleMatchDialog(Context c, ArenaRepository repo, Runnable onDone) {
        if (!repo.canEdit()) { ArenaUi.toast(c, "Admin or Manager role required."); return; }
        ScrollView sv = new ScrollView(c);
        LinearLayout box = new LinearLayout(c); box.setOrientation(LinearLayout.VERTICAL);
        int pad = ArenaUi.dp(c, 16); box.setPadding(pad, pad, pad, pad);

        List<Tournament> ts = repo.listTournaments();
        List<Team> tms = repo.listTeams();
        List<Venue> vs = repo.listVenues();
        if (ts.isEmpty() || tms.size() < 2) { ArenaUi.toast(c, "Need at least 1 tournament and 2 teams."); return; }

        Spinner tSpin = new Spinner(c); tSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, ts.stream().map(t -> t.name).toList()));
        Spinner aSpin = new Spinner(c); aSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, tms.stream().map(t -> t.name).toList()));
        Spinner bSpin = new Spinner(c); bSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, tms.stream().map(t -> t.name).toList()));
        bSpin.setSelection(1);
        Spinner vSpin = new Spinner(c); vSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, vs.stream().map(v -> v.name + " (" + v.status + ")").toList()));
        EditText dateIn = new EditText(c); dateIn.setText("2026-12-15");
        EditText timeIn = new EditText(c); timeIn.setText("18:30");
        EditText roundIn = new EditText(c); roundIn.setText("Group Stage");

        box.addView(lbl(c, "Tournament")); box.addView(tSpin);
        box.addView(lbl(c, "Team A")); box.addView(aSpin);
        box.addView(lbl(c, "Team B")); box.addView(bSpin);
        box.addView(lbl(c, "Date")); box.addView(dateIn);
        box.addView(lbl(c, "Time")); box.addView(timeIn);
        box.addView(lbl(c, "Venue")); box.addView(vSpin);
        box.addView(lbl(c, "Round")); box.addView(roundIn);
        sv.addView(box);

        new AlertDialog.Builder(c)
            .setTitle("Schedule Match")
            .setView(sv)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Schedule", (d, w) -> {
                try {
                    String tid = ts.get(tSpin.getSelectedItemPosition()).id;
                    String aId = tms.get(aSpin.getSelectedItemPosition()).id;
                    String bId = tms.get(bSpin.getSelectedItemPosition()).id;
                    String vid = vs.isEmpty() ? "" : vs.get(vSpin.getSelectedItemPosition()).id;
                    String conflict = repo.checkVenueConflict(vid, dateIn.getText().toString().trim(), timeIn.getText().toString().trim());
                    repo.scheduleMatch(tid, aId, bId, dateIn.getText().toString().trim(), timeIn.getText().toString().trim(), vid, roundIn.getText().toString());
                    ArenaUi.toast(c, conflict.isEmpty() ? "Match scheduled!" : "Scheduled (Note: " + conflict + ")");
                    if (onDone != null) onDone.run();
                } catch (Exception ex) { ArenaUi.toast(c, ex.getMessage()); }
            }).show();
    }

    public static void openSmartSchedulerDialog(Context c, ArenaRepository repo, Runnable onDone) {
        if (!repo.canEdit()) { ArenaUi.toast(c, "Admin or Manager role required."); return; }
        LinearLayout box = new LinearLayout(c); box.setOrientation(LinearLayout.VERTICAL);
        int pad = ArenaUi.dp(c, 16); box.setPadding(pad, pad, pad, pad);
        List<Tournament> ts = repo.listTournaments();
        List<Venue> vs = repo.listVenues().stream().filter(v -> !"Maintenance".equals(v.status)).toList();
        Spinner tSpin = new Spinner(c); tSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, ts.stream().map(t -> t.name).toList()));
        Spinner vSpin = new Spinner(c); vSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, vs.stream().map(v -> v.name).toList()));
        EditText dateIn = new EditText(c); dateIn.setText("2026-12-16");
        box.addView(lbl(c, "Tournament")); box.addView(tSpin);
        box.addView(lbl(c, "Preferred Venue")); box.addView(vSpin);
        box.addView(lbl(c, "Start Date")); box.addView(dateIn);

        new AlertDialog.Builder(c)
            .setTitle("Smart Scheduling Assistant")
            .setView(box)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create Pairings", (d, w) -> {
                try {
                    int n = repo.generateSmartFixtures(ts.get(tSpin.getSelectedItemPosition()).id, dateIn.getText().toString().trim(), vs.isEmpty() ? "" : vs.get(vSpin.getSelectedItemPosition()).id);
                    ArenaUi.toast(c, "Created " + n + " new fixture(s)!");
                    if (onDone != null) onDone.run();
                } catch (Exception ex) { ArenaUi.toast(c, ex.getMessage()); }
            }).show();
    }

    public static void openVenueDialog(Context c, ArenaRepository repo, Runnable onDone) {
        if (!repo.canEdit()) { ArenaUi.toast(c, "Admin or Manager role required."); return; }
        LinearLayout box = new LinearLayout(c); box.setOrientation(LinearLayout.VERTICAL);
        int pad = ArenaUi.dp(c, 16); box.setPadding(pad, pad, pad, pad);
        EditText nameIn = new EditText(c); nameIn.setHint("Venue Name *");
        EditText locIn = new EditText(c); locIn.setHint("Location *");
        EditText capIn = new EditText(c); capIn.setText("2500");
        Spinner stSpin = new Spinner(c); stSpin.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, List.of("Available", "In Use", "Maintenance")));
        box.addView(lbl(c, "Name *")); box.addView(nameIn);
        box.addView(lbl(c, "Location *")); box.addView(locIn);
        box.addView(lbl(c, "Capacity")); box.addView(capIn);
        box.addView(lbl(c, "Status")); box.addView(stSpin);

        new AlertDialog.Builder(c)
            .setTitle("Add Venue")
            .setView(box)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add", (d, w) -> {
                try {
                    repo.addVenue(nameIn.getText().toString(), locIn.getText().toString(), Integer.parseInt(capIn.getText().toString().trim()), stSpin.getSelectedItem().toString());
                    ArenaUi.toast(c, "Venue added!");
                    if (onDone != null) onDone.run();
                } catch (Exception ex) { ArenaUi.toast(c, ex.getMessage()); }
            }).show();
    }

    private static View lbl(Context c, String text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setPadding(0, ArenaUi.dp(c, 8), 0, ArenaUi.dp(c, 2));
        return tv;
    }
}
