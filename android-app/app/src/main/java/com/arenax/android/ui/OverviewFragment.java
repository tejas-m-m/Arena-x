package com.arenax.android.ui;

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

/** Native Android Overview (Command Center) screen adapted for mobile viewports. */
public class OverviewFragment extends Fragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        MainActivity act = (MainActivity) requireActivity();
        ArenaRepository repo = act.repo();
        ArenaUi.Palette p = act.palette();

        ScrollView scroll = new ScrollView(requireContext());
        scroll.setBackgroundColor(p.canvas);
        LinearLayout page = new LinearLayout(requireContext());
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = ArenaUi.dp(requireContext(), 14);
        page.setPadding(pad, pad, pad, ArenaUi.dp(requireContext(), 28));

        AppSettings meta = repo.getSettings();
        List<Tournament> tournaments = repo.listTournaments();
        List<Team> teams = repo.listTeams();
        List<Player> players = repo.listPlayers();
        List<MatchFixture> matches = repo.listMatches();
        List<Venue> venues = repo.listVenues();
        long liveCount = matches.stream().filter(m -> "Live".equals(m.status)).count();
        long pendingPlayers = players.stream().filter(pl -> "Pending".equals(pl.status)).count();

        String first = meta.userName == null ? "Organizer" : meta.userName.split("\\s+")[0];
        page.addView(ArenaUi.header(requireContext(), meta.orgName + " · Command Center", "Good afternoon, " + first, null, p));

        // Operational Alerts Strip
        HorizontalScrollView opsScroll = new HorizontalScrollView(requireContext());
        opsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout opsRow = new LinearLayout(requireContext());
        opsRow.setOrientation(LinearLayout.HORIZONTAL);
        if (liveCount > 0) {
            MaterialButton b = ArenaUi.secondaryButton(requireContext(), "● " + liveCount + " Live Match(es)", p);
            b.setTextColor(p.danger);
            b.setOnClickListener(v -> act.openTab("live"));
            opsRow.addView(b);
        }
        if (pendingPlayers > 0) {
            MaterialButton b = ArenaUi.secondaryButton(requireContext(), "▲ " + pendingPlayers + " Pending Player", p);
            b.setTextColor(p.warning);
            b.setOnClickListener(v -> act.openOperation("players"));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = ArenaUi.dp(requireContext(), 8);
            b.setLayoutParams(lp);
            opsRow.addView(b);
        }
        MaterialButton smartB = ArenaUi.secondaryButton(requireContext(), "✦ Smart Scheduler", p);
        smartB.setTextColor(p.accent);
        smartB.setOnClickListener(v -> ArenaDialogs.openSmartSchedulerDialog(requireContext(), repo, act::reloadCurrent));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = ArenaUi.dp(requireContext(), 8);
        smartB.setLayoutParams(slp);
        opsRow.addView(smartB);
        opsScroll.addView(opsRow);
        LinearLayout.LayoutParams osp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        osp.bottomMargin = ArenaUi.dp(requireContext(), 12);
        opsScroll.setLayoutParams(osp);
        page.addView(opsScroll);

        // Featured Tournament Hero Card
        Tournament featured = tournaments.stream().filter(t -> t.featured).findFirst().orElse(tournaments.isEmpty() ? null : tournaments.get(0));
        if (featured != null) {
            LinearLayout hero = ArenaUi.card(requireContext(), p);
            hero.setBackground(ArenaUi.roundBg(0xFF0A0D14, p.accent, ArenaUi.dp(requireContext(), 16)));
            LinearLayout top = new LinearLayout(requireContext());
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView tag = ArenaUi.label(requireContext(), "✦ FEATURED · " + featured.sport.toUpperCase(), 11, p.accent, true);
            top.addView(tag, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(ArenaUi.statusBadge(requireContext(), featured.status, p));
            hero.addView(top);

            TextView title = ArenaUi.label(requireContext(), featured.name, 21, 0xFFFFFFFF, true);
            title.setPadding(0, ArenaUi.dp(requireContext(), 8), 0, ArenaUi.dp(requireContext(), 4));
            hero.addView(title);

            TextView desc = ArenaUi.label(requireContext(), featured.description, 12.5f, 0xFFCBD5E1, false);
            hero.addView(desc);

            long fTeams = teams.stream().filter(tm -> featured.id.equals(tm.tournamentId)).count();
            int pct = (int) Math.min(100, Math.round((fTeams * 100.0) / Math.max(1, featured.maxTeams)));
            TextView capLbl = ArenaUi.label(requireContext(), "Roster Capacity: " + fTeams + " / " + featured.maxTeams + " (" + pct + "%)", 11.5f, 0xFFE2E8F0, true);
            capLbl.setPadding(0, ArenaUi.dp(requireContext(), 10), 0, ArenaUi.dp(requireContext(), 4));
            hero.addView(capLbl);
            hero.addView(ArenaUi.progressBar(requireContext(), pct, p));

            LinearLayout btns = new LinearLayout(requireContext());
            btns.setOrientation(LinearLayout.HORIZONTAL);
            btns.setPadding(0, ArenaUi.dp(requireContext(), 12), 0, 0);
            MaterialButton brBtn = ArenaUi.primaryButton(requireContext(), "Knockout Bracket", p);
            brBtn.setOnClickListener(v -> { act.selectedBracketTournamentId = featured.id; act.openTab("brackets"); });
            MaterialButton wsBtn = ArenaUi.secondaryButton(requireContext(), "Workspace", p);
            wsBtn.setOnClickListener(v -> ArenaDialogs.openTournamentWorkspace(requireContext(), repo, featured, () -> {
                act.selectedBracketTournamentId = featured.id;
                act.openTab("brackets");
            }, null));
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wlp.leftMargin = ArenaUi.dp(requireContext(), 8);
            wsBtn.setLayoutParams(wlp);
            btns.addView(brBtn); btns.addView(wsBtn);
            hero.addView(btns);
            page.addView(hero);
        }

        // 2x3 Metric Grid
        String[][] metrics = {
            {"TOURNAMENTS", String.valueOf(tournaments.size()), "tournaments"},
            {"CLUBS", String.valueOf(teams.size()), "op:teams"},
            {"ATHLETES", String.valueOf(players.size()), "op:players"},
            {"FIXTURES", String.valueOf(matches.stream().filter(m -> "Scheduled".equals(m.status)).count()), "op:fixtures"},
            {"LIVE FEED", String.valueOf(liveCount), "live"},
            {"VENUES", String.valueOf(venues.size()), "op:venues"}
        };
        for (int row = 0; row < 3; row++) {
            LinearLayout rBox = new LinearLayout(requireContext());
            rBox.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 2; col++) {
                String[] m = metrics[row * 2 + col];
                LinearLayout cell = ArenaUi.elevatedBox(requireContext(), p);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (col == 0) clp.rightMargin = ArenaUi.dp(requireContext(), 8);
                clp.bottomMargin = ArenaUi.dp(requireContext(), 8);
                cell.setLayoutParams(clp);
                cell.addView(ArenaUi.label(requireContext(), m[0], 10.5f, p.textMuted, true));
                int valColor = "live".equals(m[2]) && liveCount > 0 ? p.danger : p.textPrimary;
                cell.addView(ArenaUi.label(requireContext(), m[1], 24, valColor, true));
                cell.setOnClickListener(v -> {
                    if (m[2].startsWith("op:")) act.openOperation(m[2].substring(3));
                    else act.openTab(m[2]);
                });
                rBox.addView(cell);
            }
            page.addView(rBox);
        }

        // Match-Day Feed
        LinearLayout feedCard = ArenaUi.card(requireContext(), p);
        feedCard.addView(ArenaUi.label(requireContext(), "ON-AIR · MATCH-DAY FEED", 11.5f, p.accent, true));
        List<MatchFixture> feed = matches.stream()
            .filter(m -> "Live".equals(m.status) || "Scheduled".equals(m.status))
            .sorted(Comparator.comparing((MatchFixture m) -> "Live".equals(m.status) ? 0 : 1).thenComparing(m -> m.date == null ? "" : m.date))
            .limit(4).toList();
        for (MatchFixture m : feed) {
            Team a = repo.findTeam(m.teamAId), b = repo.findTeam(m.teamBId);
            LinearLayout row = ArenaUi.elevatedBox(requireContext(), p);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = ArenaUi.dp(requireContext(), 8);
            row.setLayoutParams(rlp);

            row.addView(ArenaUi.teamBadge(requireContext(), a, 28));
            TextView vs = ArenaUi.label(requireContext(), "  " + (a != null ? a.shortCode : "TBD") + " vs " + (b != null ? b.shortCode : "TBD"), 13, p.textPrimary, true);
            row.addView(vs, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            String sc = "Scheduled".equals(m.status) ? m.time : (m.scoreA + "–" + m.scoreB);
            TextView scLbl = ArenaUi.label(requireContext(), sc + "  ", 13, "Live".equals(m.status) ? p.accent : p.textSecondary, true);
            row.addView(scLbl);
            row.addView(ArenaUi.statusBadge(requireContext(), m.status, p));
            row.setOnClickListener(v -> { act.selectedLiveMatchId = m.id; act.openTab("live"); });
            feedCard.addView(row);
        }
        page.addView(feedCard);

        // Activity Timeline
        LinearLayout actCard = ArenaUi.card(requireContext(), p);
        actCard.addView(ArenaUi.label(requireContext(), "ACTIVITY TIMELINE", 11.5f, p.textMuted, true));
        for (ActivityLog log : repo.listActivity(5)) {
            TextView line = ArenaUi.label(requireContext(), "• " + log.text + "  (" + log.time + ")", 12.5f, p.textSecondary, false);
            line.setPadding(0, ArenaUi.dp(requireContext(), 6), 0, 0);
            actCard.addView(line);
        }
        page.addView(actCard);

        scroll.addView(page);
        return scroll;
    }
}
