package com.arenax.android.ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.arenax.android.MainActivity;
import com.arenax.android.data.ArenaRepository;
import com.arenax.android.model.ArenaModels.*;
import com.google.android.material.button.MaterialButton;

import java.util.*;

/** Native Android operations fragment handling Teams, Players, Fixtures, Leaderboards, Venues, and Settings. */
public class OperationsFragment extends Fragment {
    private static final String ARG_MODE = "mode";

    public static OperationsFragment newInstance(String mode) {
        OperationsFragment f = new OperationsFragment();
        Bundle b = new Bundle();
        b.putString(ARG_MODE, mode);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        String mode = getArguments() != null ? getArguments().getString(ARG_MODE, "teams") : "teams";
        MainActivity act = (MainActivity) requireActivity();
        ArenaRepository repo = act.repo();
        ArenaUi.Palette p = act.palette();

        ScrollView scroll = new ScrollView(requireContext());
        scroll.setBackgroundColor(p.canvas);
        LinearLayout page = new LinearLayout(requireContext());
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = ArenaUi.dp(requireContext(), 14);
        page.setPadding(pad, pad, pad, ArenaUi.dp(requireContext(), 28));

        // Quick Module Switcher Strip
        HorizontalScrollView navStrip = new HorizontalScrollView(requireContext());
        navStrip.setHorizontalScrollBarEnabled(false);
        LinearLayout navRow = new LinearLayout(requireContext());
        for (String[] item : List.of(new String[]{"teams", "Teams"}, new String[]{"players", "Players"}, new String[]{"fixtures", "Fixtures"}, new String[]{"leaderboards", "Standings"}, new String[]{"venues", "Venues"}, new String[]{"settings", "Settings"})) {
            MaterialButton b = item[0].equals(mode) ? ArenaUi.primaryButton(requireContext(), item[1], p) : ArenaUi.secondaryButton(requireContext(), item[1], p);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ArenaUi.dp(requireContext(), 6);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> act.openOperation(item[0]));
            navRow.addView(b);
        }
        navStrip.addView(navRow);
        page.addView(navStrip);

        switch (mode) {
            case "players" -> buildPlayers(act, repo, page, p);
            case "fixtures" -> buildFixtures(act, repo, page, p);
            case "leaderboards" -> buildLeaderboards(act, repo, page, p);
            case "venues" -> buildVenues(act, repo, page, p);
            case "settings" -> buildSettings(act, repo, page, p);
            default -> buildTeams(act, repo, page, p);
        }

        scroll.addView(page);
        return scroll;
    }

    private void buildTeams(MainActivity act, ArenaRepository repo, LinearLayout page, ArenaUi.Palette p) {
        page.addView(ArenaUi.header(requireContext(), "Participants", "Teams", "Club rosters, captains, and W-L form.", p));
        MaterialButton addB = ArenaUi.primaryButton(requireContext(), "+ Register Team", p);
        addB.setEnabled(repo.canEdit());
        addB.setOnClickListener(v -> ArenaDialogs.openTeamDialog(requireContext(), repo, null, act::reloadCurrent));
        page.addView(addB);

        List<StandingRow> stList = repo.computeStandings("All");
        List<Player> players = repo.listPlayers();
        for (Team tm : repo.listTeams()) {
            long pCnt = players.stream().filter(pl -> tm.id.equals(pl.teamId)).count();
            StandingRow st = stList.stream().filter(r -> r.team.id.equals(tm.id)).findFirst().orElse(new StandingRow(tm));
            LinearLayout card = ArenaUi.card(requireContext(), p);
            LinearLayout top = new LinearLayout(requireContext());
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(ArenaUi.teamBadge(requireContext(), tm, 40));
            LinearLayout info = new LinearLayout(requireContext());
            info.setOrientation(LinearLayout.VERTICAL);
            info.setPadding(ArenaUi.dp(requireContext(), 10), 0, 0, 0);
            info.addView(ArenaUi.label(requireContext(), tm.name, 15.5f, p.textPrimary, true));
            info.addView(ArenaUi.label(requireContext(), tm.sport + " · Capt: " + tm.captain, 12, p.textSecondary, false));
            top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(ArenaUi.label(requireContext(), st.won + "W-" + st.lost + "L", 12.5f, p.accent, true));
            card.addView(top);

            card.addView(ArenaUi.label(requireContext(), pCnt + " registered players  ·  Form: " + (st.form.isEmpty() ? "—" : String.join(" ", st.form)), 12, p.textMuted, false));

            LinearLayout btns = new LinearLayout(requireContext());
            btns.setPadding(0, ArenaUi.dp(requireContext(), 8), 0, 0);
            MaterialButton ed = ArenaUi.secondaryButton(requireContext(), "Edit", p); ed.setEnabled(repo.canEdit());
            ed.setOnClickListener(v -> ArenaDialogs.openTeamDialog(requireContext(), repo, tm, act::reloadCurrent));
            MaterialButton del = ArenaUi.secondaryButton(requireContext(), "Remove", p); del.setTextColor(p.danger); del.setEnabled(repo.canEdit());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = ArenaUi.dp(requireContext(), 8); del.setLayoutParams(lp);
            del.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                .setTitle("Remove Team?").setMessage("Remove \"" + tm.name + "\"?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (d, w) -> {
                    try { repo.deleteTeam(tm.id); act.reloadCurrent(); } catch (Exception ex) { ArenaUi.toast(requireContext(), ex.getMessage()); }
                }).show());
            btns.addView(ed); btns.addView(del);
            card.addView(btns);
            page.addView(card);
        }
    }

    private void buildPlayers(MainActivity act, ArenaRepository repo, LinearLayout page, ArenaUi.Palette p) {
        page.addView(ArenaUi.header(requireContext(), "Athletes", "Players", "Roster verification and jersey numbers.", p));
        MaterialButton addB = ArenaUi.primaryButton(requireContext(), "+ Add Player", p);
        addB.setEnabled(repo.canEdit());
        addB.setOnClickListener(v -> ArenaDialogs.openPlayerDialog(requireContext(), repo, null, act::reloadCurrent));
        page.addView(addB);

        for (Player pl : repo.listPlayers()) {
            Team tm = repo.findTeam(pl.teamId);
            LinearLayout card = ArenaUi.card(requireContext(), p);
            LinearLayout top = new LinearLayout(requireContext());
            top.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout info = new LinearLayout(requireContext());
            info.setOrientation(LinearLayout.VERTICAL);
            info.addView(ArenaUi.label(requireContext(), pl.name + (pl.jersey.isEmpty() ? "" : "  #" + pl.jersey), 15, p.textPrimary, true));
            info.addView(ArenaUi.label(requireContext(), (tm != null ? tm.name : "Unassigned") + " · " + pl.sport + " · " + pl.position, 12, p.textSecondary, false));
            top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(ArenaUi.statusBadge(requireContext(), pl.status, p));
            card.addView(top);

            LinearLayout btns = new LinearLayout(requireContext());
            btns.setPadding(0, ArenaUi.dp(requireContext(), 8), 0, 0);
            if ("Pending".equals(pl.status)) {
                MaterialButton vb = ArenaUi.primaryButton(requireContext(), "Verify", p); vb.setEnabled(repo.canEdit());
                vb.setOnClickListener(v -> { repo.verifyPlayer(pl.id); act.reloadCurrent(); ArenaUi.toast(requireContext(), pl.name + " verified!"); });
                btns.addView(vb);
            }
            MaterialButton ed = ArenaUi.secondaryButton(requireContext(), "Edit", p); ed.setEnabled(repo.canEdit());
            ed.setOnClickListener(v -> ArenaDialogs.openPlayerDialog(requireContext(), repo, pl, act::reloadCurrent));
            MaterialButton del = ArenaUi.secondaryButton(requireContext(), "Del", p); del.setTextColor(p.danger); del.setEnabled(repo.canEdit());
            del.setOnClickListener(v -> { repo.deletePlayer(pl.id); act.reloadCurrent(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = ArenaUi.dp(requireContext(), 6);
            if ("Pending".equals(pl.status)) ed.setLayoutParams(lp);
            del.setLayoutParams(lp);
            btns.addView(ed); btns.addView(del);
            card.addView(btns);
            page.addView(card);
        }
    }

    private void buildFixtures(MainActivity act, ArenaRepository repo, LinearLayout page, ArenaUi.Palette p) {
        page.addView(ArenaUi.header(requireContext(), "Match Operations", "Fixtures & Schedule", "Schedule matches or run Smart Scheduler.", p));
        LinearLayout topBtns = new LinearLayout(requireContext());
        MaterialButton newM = ArenaUi.primaryButton(requireContext(), "+ Schedule Match", p); newM.setEnabled(repo.canEdit());
        newM.setOnClickListener(v -> ArenaDialogs.openScheduleMatchDialog(requireContext(), repo, act::reloadCurrent));
        MaterialButton smartB = ArenaUi.secondaryButton(requireContext(), "✦ Smart Scheduler", p); smartB.setEnabled(repo.canEdit());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = ArenaUi.dp(requireContext(), 8); smartB.setLayoutParams(lp);
        smartB.setOnClickListener(v -> ArenaDialogs.openSmartSchedulerDialog(requireContext(), repo, act::reloadCurrent));
        topBtns.addView(newM); topBtns.addView(smartB);
        page.addView(topBtns);

        for (MatchFixture m : repo.listMatches()) {
            Team a = repo.findTeam(m.teamAId), b = repo.findTeam(m.teamBId);
            LinearLayout card = ArenaUi.card(requireContext(), p);
            LinearLayout top = new LinearLayout(requireContext());
            top.addView(ArenaUi.label(requireContext(), m.date + " · " + m.time + " · " + m.round, 11.5f, p.textMuted, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(ArenaUi.statusBadge(requireContext(), m.status, p));
            card.addView(top);

            String mid = "Scheduled".equals(m.status) ? " vs " : (" " + m.scoreA + " – " + m.scoreB + " ");
            TextView vs = ArenaUi.label(requireContext(), (a != null ? a.name : "TBD") + mid + (b != null ? b.name : "TBD"), 15, p.textPrimary, true);
            vs.setPadding(0, ArenaUi.dp(requireContext(), 6), 0, ArenaUi.dp(requireContext(), 6));
            card.addView(vs);

            if (a != null && b != null) {
                MaterialButton open = ArenaUi.secondaryButton(requireContext(), "Live".equals(m.status) ? "Open Control Room" : "Score / Inspect", p);
                open.setOnClickListener(v -> { act.selectedLiveMatchId = m.id; act.openTab("live"); });
                card.addView(open);
            }
            page.addView(card);
        }
    }

    private void buildLeaderboards(MainActivity act, ArenaRepository repo, LinearLayout page, ArenaUi.Palette p) {
        page.addView(ArenaUi.header(requireContext(), "Standings", "Leaderboards", "Computed from completed results (Win = 3 pts, Draw = 1 pt).", p));
        List<Tournament> ts = repo.listTournaments();
        List<String> names = new ArrayList<>(); names.add("All Tournaments");
        ts.forEach(t -> names.add(t.name));
        Spinner tSpin = new Spinner(requireContext());
        tSpin.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, names));
        int defaultIdx = Math.min(2, names.size() - 1);
        tSpin.setSelection(defaultIdx);
        page.addView(tSpin);

        LinearLayout listHost = new LinearLayout(requireContext()); listHost.setOrientation(LinearLayout.VERTICAL);
        page.addView(listHost);
        tSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                listHost.removeAllViews();
                String tid = pos == 0 ? "All" : ts.get(pos - 1).id;
                List<StandingRow> rows = repo.computeStandings(tid);
                for (int i = 0; i < rows.size(); i++) {
                    StandingRow r = rows.get(i);
                    LinearLayout card = ArenaUi.card(requireContext(), p);
                    LinearLayout row = new LinearLayout(requireContext());
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.addView(ArenaUi.label(requireContext(), "#" + (i + 1) + "  ", 15, i == 0 ? p.accent : p.textMuted, true));
                    row.addView(ArenaUi.teamBadge(requireContext(), r.team, 30));
                    LinearLayout info = new LinearLayout(requireContext()); info.setOrientation(LinearLayout.VERTICAL);
                    info.setPadding(ArenaUi.dp(requireContext(), 10), 0, 0, 0);
                    info.addView(ArenaUi.label(requireContext(), r.team.name, 14.5f, p.textPrimary, true));
                    info.addView(ArenaUi.label(requireContext(), "P:" + r.played + " W:" + r.won + " D:" + r.drawn + " L:" + r.lost + " Diff:" + r.diff, 11.5f, p.textSecondary, false));
                    row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    row.addView(ArenaUi.label(requireContext(), r.points + " PTS", 15, p.accent, true));
                    card.addView(row);
                    listHost.addView(card);
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void buildVenues(MainActivity act, ArenaRepository repo, LinearLayout page, ArenaUi.Palette p) {
        page.addView(ArenaUi.header(requireContext(), "Facilities", "Venues", "Stadiums, capacities, and availability.", p));
        MaterialButton addB = ArenaUi.primaryButton(requireContext(), "+ Add Venue", p); addB.setEnabled(repo.canEdit());
        addB.setOnClickListener(v -> ArenaDialogs.openVenueDialog(requireContext(), repo, act::reloadCurrent));
        page.addView(addB);

        List<MatchFixture> matches = repo.listMatches();
        for (Venue v : repo.listVenues()) {
            long cnt = matches.stream().filter(m -> v.id.equals(m.venueId)).count();
            LinearLayout card = ArenaUi.card(requireContext(), p);
            LinearLayout top = new LinearLayout(requireContext());
            top.addView(new LinearLayout(requireContext()) {{
                setOrientation(VERTICAL);
                addView(ArenaUi.label(requireContext(), v.name, 15.5f, p.textPrimary, true));
                addView(ArenaUi.label(requireContext(), v.location + " · " + v.capacity + " seats · " + cnt + " fixtures", 12, p.textSecondary, false));
            }}, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(ArenaUi.statusBadge(requireContext(), v.status, p));
            card.addView(top);

            LinearLayout btns = new LinearLayout(requireContext());
            btns.setPadding(0, ArenaUi.dp(requireContext(), 8), 0, 0);
            MaterialButton cyc = ArenaUi.secondaryButton(requireContext(), "Cycle Status", p); cyc.setEnabled(repo.canEdit());
            cyc.setOnClickListener(vv -> { String nx = repo.cycleVenueStatus(v.id); act.reloadCurrent(); ArenaUi.toast(requireContext(), v.name + ": " + nx); });
            MaterialButton del = ArenaUi.secondaryButton(requireContext(), "Remove", p); del.setTextColor(p.danger); del.setEnabled(repo.canEdit());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = ArenaUi.dp(requireContext(), 8); del.setLayoutParams(lp);
            del.setOnClickListener(vv -> {
                try { repo.deleteVenue(v.id); act.reloadCurrent(); } catch (Exception ex) { ArenaUi.toast(requireContext(), ex.getMessage()); }
            });
            btns.addView(cyc); btns.addView(del);
            card.addView(btns);
            page.addView(card);
        }
    }

    private void buildSettings(MainActivity act, ArenaRepository repo, LinearLayout page, ArenaUi.Palette p) {
        page.addView(ArenaUi.header(requireContext(), "Configuration", "Settings", "Visual worlds, RBAC roles, profile, and SQLite database.", p));
        AppSettings meta = repo.getSettings();

        // Visual World Switcher
        LinearLayout themeCard = ArenaUi.card(requireContext(), p);
        themeCard.addView(ArenaUi.label(requireContext(), "VISUAL WORLD", 11.5f, p.accent, true));
        LinearLayout themeRow = new LinearLayout(requireContext());
        for (String[] w : List.of(new String[]{"obsidian", "Obsidian"}, new String[]{"marble", "Alabaster"}, new String[]{"carbon", "Telemetry"}, new String[]{"championship", "Gala"})) {
            MaterialButton wb = w[0].equals(meta.theme) ? ArenaUi.primaryButton(requireContext(), w[1], p) : ArenaUi.secondaryButton(requireContext(), w[1], p);
            wb.setMinimumWidth(0); wb.setMinWidth(0);
            wb.setPadding(ArenaUi.dp(requireContext(), 8), 0, ArenaUi.dp(requireContext(), 8), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = ArenaUi.dp(requireContext(), 4); wb.setLayoutParams(lp);
            wb.setOnClickListener(v -> { meta.theme = w[0]; repo.saveSettings(meta); act.applyThemeAndRefresh(); });
            themeRow.addView(wb);
        }
        themeCard.addView(themeRow);
        page.addView(themeCard);

        // Role & Profile Card
        LinearLayout profCard = ArenaUi.card(requireContext(), p);
        profCard.addView(ArenaUi.label(requireContext(), "ACCOUNT & ACTIVE ROLE", 11.5f, p.accent, true));
        EditText orgIn = new EditText(requireContext()); orgIn.setText(meta.orgName); orgIn.setTextColor(p.textPrimary);
        EditText usrIn = new EditText(requireContext()); usrIn.setText(meta.userName); usrIn.setTextColor(p.textPrimary);
        List<String> roles = List.of("Admin", "Tournament Manager", "Referee", "Viewer");
        Spinner roleSpin = new Spinner(requireContext());
        roleSpin.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, roles));
        roleSpin.setSelection(Math.max(0, roles.indexOf(meta.activeRole)));

        MaterialButton saveB = ArenaUi.primaryButton(requireContext(), "Save Settings", p);
        saveB.setOnClickListener(v -> {
            meta.orgName = orgIn.getText().toString().trim();
            meta.userName = usrIn.getText().toString().trim();
            meta.activeRole = roles.get(roleSpin.getSelectedItemPosition());
            repo.saveSettings(meta);
            act.applyThemeAndRefresh();
            ArenaUi.toast(requireContext(), "Settings saved to SQLite!");
        });
        profCard.addView(ArenaUi.label(requireContext(), "Organization", 12, p.textSecondary, false)); profCard.addView(orgIn);
        profCard.addView(ArenaUi.label(requireContext(), "Organizer", 12, p.textSecondary, false)); profCard.addView(usrIn);
        profCard.addView(ArenaUi.label(requireContext(), "Session Role", 12, p.textSecondary, false)); profCard.addView(roleSpin);
        profCard.addView(saveB);
        page.addView(profCard);

        // Reset SQLite Data
        LinearLayout dbCard = ArenaUi.card(requireContext(), p);
        dbCard.addView(ArenaUi.label(requireContext(), "LOCAL SQLITE DATABASE", 11.5f, p.textMuted, true));
        dbCard.addView(ArenaUi.label(requireContext(), "Standalone SQLite persistence active (arenax_mobile.db). All changes survive app restarts offline.", 12.5f, p.textSecondary, false));
        MaterialButton rstB = ArenaUi.secondaryButton(requireContext(), "↺ Reset Demo Data", p);
        rstB.setTextColor(p.danger);
        rstB.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
            .setTitle("Reset Demo Data?").setMessage("Restore default SQLite seed data?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Reset", (d, w) -> { repo.resetDemo(); act.applyThemeAndRefresh(); ArenaUi.toast(requireContext(), "Demo data restored."); })
            .show());
        dbCard.addView(rstB);
        page.addView(dbCard);
    }
}
