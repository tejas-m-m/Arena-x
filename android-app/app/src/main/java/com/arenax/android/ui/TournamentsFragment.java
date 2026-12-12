package com.arenax.android.ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.arenax.android.MainActivity;
import com.arenax.android.data.ArenaRepository;
import com.arenax.android.model.ArenaModels.*;
import com.google.android.material.button.MaterialButton;

import java.util.List;

/** Native Android Tournaments catalog with search, status filter, workspace, bracket, edit, and delete. */
public class TournamentsFragment extends Fragment {
    private String query = "";
    private String statusFilter = "All";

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

        page.addView(ArenaUi.header(requireContext(), "Competitions", "Tournaments", "Tap Workspace to view readiness, teams, fixtures, and standings.", p));

        LinearLayout ctrlRow = new LinearLayout(requireContext());
        ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
        ctrlRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText search = new EditText(requireContext());
        search.setHint("Search tournaments...");
        search.setText(query);
        search.setTextColor(p.textPrimary);
        search.setHintTextColor(p.textMuted);
        ctrlRow.addView(search, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        MaterialButton newBtn = ArenaUi.primaryButton(requireContext(), "+ New", p);
        newBtn.setEnabled(repo.canEdit());
        newBtn.setOnClickListener(v -> ArenaDialogs.openTournamentDialog(requireContext(), repo, null, act::reloadCurrent));
        ctrlRow.addView(newBtn);
        page.addView(ctrlRow);

        Spinner stSpin = new Spinner(requireContext());
        List<String> statuses = List.of("All", "Active", "Registration Open", "Upcoming", "Completed");
        stSpin.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, statuses));
        stSpin.setSelection(Math.max(0, statuses.indexOf(statusFilter)));
        page.addView(stSpin);

        LinearLayout listHost = new LinearLayout(requireContext());
        listHost.setOrientation(LinearLayout.VERTICAL);
        listHost.setPadding(0, ArenaUi.dp(requireContext(), 10), 0, 0);
        page.addView(listHost);

        Runnable renderList = () -> {
            listHost.removeAllViews();
            List<Tournament> allT = repo.listTournaments();
            List<Team> allTeams = repo.listTeams();
            List<Venue> allVenues = repo.listVenues();
            for (Tournament t : allT) {
                if (!query.isBlank() && !t.name.toLowerCase().contains(query.toLowerCase()) && !t.sport.toLowerCase().contains(query.toLowerCase())) continue;
                if (!"All".equals(statusFilter) && !t.status.equals(statusFilter)) continue;

                long cnt = allTeams.stream().filter(tm -> t.id.equals(tm.tournamentId)).count();
                int pct = (int) Math.min(100, Math.round((cnt * 100.0) / Math.max(1, t.maxTeams)));
                Venue venue = allVenues.stream().filter(v -> v.id.equals(t.venueId)).findFirst().orElse(null);

                LinearLayout card = ArenaUi.card(requireContext(), p);
                LinearLayout top = new LinearLayout(requireContext());
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);
                top.addView(ArenaUi.label(requireContext(), t.sport.toUpperCase() + " · " + t.format, 11, p.accent, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                top.addView(ArenaUi.statusBadge(requireContext(), t.status, p));
                card.addView(top);

                TextView title = ArenaUi.label(requireContext(), t.name, 17, p.textPrimary, true);
                title.setPadding(0, ArenaUi.dp(requireContext(), 4), 0, ArenaUi.dp(requireContext(), 4));
                card.addView(title);
                card.addView(ArenaUi.label(requireContext(), t.description, 12.5f, p.textSecondary, false));
                card.addView(ArenaUi.label(requireContext(), "Teams: " + cnt + " / " + t.maxTeams + " (" + pct + "%) · " + (venue != null ? venue.name : "TBD"), 11.5f, p.textMuted, true));
                card.addView(ArenaUi.progressBar(requireContext(), pct, p));

                LinearLayout row = new LinearLayout(requireContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, ArenaUi.dp(requireContext(), 10), 0, 0);
                MaterialButton wsB = ArenaUi.primaryButton(requireContext(), "Workspace", p);
                wsB.setOnClickListener(v -> ArenaDialogs.openTournamentWorkspace(requireContext(), repo, t, () -> { act.selectedBracketTournamentId = t.id; act.openTab("brackets"); }, null));
                MaterialButton brB = ArenaUi.secondaryButton(requireContext(), "Bracket", p);
                brB.setOnClickListener(v -> { act.selectedBracketTournamentId = t.id; act.openTab("brackets"); });
                MaterialButton edB = ArenaUi.secondaryButton(requireContext(), "Edit", p);
                edB.setEnabled(repo.canEdit());
                edB.setOnClickListener(v -> ArenaDialogs.openTournamentDialog(requireContext(), repo, t, act::reloadCurrent));
                MaterialButton delB = ArenaUi.secondaryButton(requireContext(), "Del", p);
                delB.setTextColor(p.danger);
                delB.setEnabled(repo.canEdit());
                delB.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                    .setTitle("Delete Tournament?")
                    .setMessage("Delete \"" + t.name + "\" and its scheduled fixtures?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (d, w) -> { repo.deleteTournament(t.id); act.reloadCurrent(); ArenaUi.toast(requireContext(), "Deleted \"" + t.name + "\""); })
                    .show());

                LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                gap.leftMargin = ArenaUi.dp(requireContext(), 6);
                brB.setLayoutParams(gap); edB.setLayoutParams(gap); delB.setLayoutParams(gap);
                row.addView(wsB); row.addView(brB); row.addView(edB); row.addView(delB);
                card.addView(row);
                listHost.addView(card);
            }
        };
        renderList.run();

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { query = s.toString(); renderList.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        stSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) { statusFilter = statuses.get(pos); renderList.run(); }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        scroll.addView(page);
        return scroll;
    }
}
