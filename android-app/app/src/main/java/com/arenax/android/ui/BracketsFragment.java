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

/** Native Android Tournament Brackets with mobile round switcher and Match Inspector. */
public class BracketsFragment extends Fragment {
    private int selectedRound = 0;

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

        page.addView(ArenaUi.header(requireContext(), "Knockout & Format Engine", "Tournament Brackets", "Tap any match card to advance a winner or open the Live Control Room.", p));

        List<Tournament> ts = repo.listTournaments();
        if (ts.isEmpty()) { scroll.addView(page); return scroll; }
        Tournament tourney = ts.stream().filter(t -> t.id.equals(act.selectedBracketTournamentId)).findFirst().orElse(ts.get(0));
        act.selectedBracketTournamentId = tourney.id;

        Spinner tSpin = new Spinner(requireContext());
        tSpin.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, ts.stream().map(t -> t.name).toList()));
        tSpin.setSelection(ts.indexOf(tourney));
        tSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (!ts.get(pos).id.equals(act.selectedBracketTournamentId)) {
                    act.selectedBracketTournamentId = ts.get(pos).id;
                    act.reloadCurrent();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        page.addView(tSpin);

        List<MatchFixture> tMatches = repo.listMatches().stream().filter(m -> tourney.id.equals(m.tournamentId)).toList();
        if ("Single Elimination".equals(tourney.format)) {
            List<MatchFixture> qf = tMatches.stream().filter(m -> "Quarterfinal".equals(m.round)).sorted(Comparator.comparingInt(m -> m.slot)).toList();
            List<MatchFixture> sf = tMatches.stream().filter(m -> "Semifinal".equals(m.round)).sorted(Comparator.comparingInt(m -> m.slot)).toList();
            List<MatchFixture> fin = tMatches.stream().filter(m -> "Final".equals(m.round)).toList();

            LinearLayout roundTabs = new LinearLayout(requireContext());
            roundTabs.setPadding(0, ArenaUi.dp(requireContext(), 8), 0, ArenaUi.dp(requireContext(), 12));
            String[] rNames = {"Quarterfinals", "Semifinals", "Grand Final"};
            for (int i = 0; i < 3; i++) {
                int idx = i;
                MaterialButton rb = i == selectedRound ? ArenaUi.primaryButton(requireContext(), rNames[i], p) : ArenaUi.secondaryButton(requireContext(), rNames[i], p);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (i < 2) lp.rightMargin = ArenaUi.dp(requireContext(), 6);
                rb.setLayoutParams(lp);
                rb.setOnClickListener(v -> { selectedRound = idx; act.reloadCurrent(); });
                roundTabs.addView(rb);
            }
            page.addView(roundTabs);

            List<MatchFixture> activeList = selectedRound == 0 ? qf : selectedRound == 1 ? sf : fin;
            for (MatchFixture m : activeList) {
                Team a = repo.findTeam(m.teamAId), b = repo.findTeam(m.teamBId);
                LinearLayout card = ArenaUi.card(requireContext(), p);
                LinearLayout top = new LinearLayout(requireContext());
                top.addView(ArenaUi.label(requireContext(), m.round + " · " + m.date, 11, p.textMuted, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                top.addView(ArenaUi.statusBadge(requireContext(), m.status, p));
                card.addView(top);
                card.addView(nodeRow(a, "Scheduled".equals(m.status) ? "—" : String.valueOf(m.scoreA), "Completed".equals(m.status) && m.scoreA > m.scoreB, p));
                card.addView(nodeRow(b, "Scheduled".equals(m.status) ? "—" : String.valueOf(m.scoreB), "Completed".equals(m.status) && m.scoreB > m.scoreA, p));
                card.setOnClickListener(v -> openInspector(act, repo, m));
                page.addView(card);
            }

            if (selectedRound == 2 && !fin.isEmpty()) {
                MatchFixture fm = fin.get(0);
                Team champ = "Completed".equals(fm.status) ? repo.findTeam(fm.scoreA >= fm.scoreB ? fm.teamAId : fm.teamBId) : null;
                LinearLayout champBox = ArenaUi.card(requireContext(), p);
                champBox.setBackground(ArenaUi.roundBg(p.accentSoft, p.accent, ArenaUi.dp(requireContext(), 14)));
                champBox.setGravity(Gravity.CENTER);
                champBox.addView(ArenaUi.label(requireContext(), "🏆 TOURNAMENT CHAMPION", 11, p.accent, true));
                champBox.addView(ArenaUi.label(requireContext(), champ != null ? champ.name : "To Be Crowned", 17, p.textPrimary, true));
                page.addView(champBox);
            }
        } else {
            LinearLayout stCard = ArenaUi.card(requireContext(), p);
            stCard.addView(ArenaUi.label(requireContext(), tourney.format.toUpperCase() + " STANDINGS", 12, p.accent, true));
            List<StandingRow> rows = repo.computeStandings(tourney.id);
            for (int i = 0; i < rows.size(); i++) {
                StandingRow r = rows.get(i);
                LinearLayout row = ArenaUi.elevatedBox(requireContext(), p);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = ArenaUi.dp(requireContext(), 6);
                row.setLayoutParams(lp);
                row.addView(ArenaUi.label(requireContext(), "#" + (i + 1) + "  " + r.team.name, 13.5f, p.textPrimary, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(ArenaUi.label(requireContext(), r.won + "W-" + r.lost + "L  ·  " + r.points + " PTS", 12.5f, p.accent, true));
                stCard.addView(row);
            }
            page.addView(stCard);
        }

        scroll.addView(page);
        return scroll;
    }

    private LinearLayout nodeRow(Team tm, String score, boolean winner, ArenaUi.Palette p) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, ArenaUi.dp(requireContext(), 8), 0, ArenaUi.dp(requireContext(), 4));
        row.addView(ArenaUi.teamBadge(requireContext(), tm, 26));
        row.addView(ArenaUi.label(requireContext(), "  " + (tm != null ? tm.name : "Awaiting Winner"), 14, winner ? p.accent : p.textPrimary, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(ArenaUi.label(requireContext(), score, 15, winner ? p.accent : p.textSecondary, true));
        return row;
    }

    private void openInspector(MainActivity act, ArenaRepository repo, MatchFixture m) {
        Team a = repo.findTeam(m.teamAId), b = repo.findTeam(m.teamBId);
        AlertDialog.Builder bld = new AlertDialog.Builder(requireContext())
            .setTitle(m.round + " · Match Inspector")
            .setMessage((a != null ? a.name : "TBD") + "  " + m.scoreA + " – " + m.scoreB + "  " + (b != null ? b.name : "TBD"));
        if (a != null && b != null && !"Completed".equals(m.status) && repo.canScore()) {
            bld.setNeutralButton("Advance " + a.shortCode, (d, w) -> { repo.quickAdvanceBracketMatch(m.id, "A"); act.reloadCurrent(); });
            bld.setNegativeButton("Advance " + b.shortCode, (d, w) -> { repo.quickAdvanceBracketMatch(m.id, "B"); act.reloadCurrent(); });
        }
        if (a != null && b != null) {
            bld.setPositiveButton("Control Room", (d, w) -> { act.selectedLiveMatchId = m.id; act.openTab("live"); });
        } else {
            bld.setPositiveButton("Close", null);
        }
        bld.show();
    }
}
