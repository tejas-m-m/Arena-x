package com.arenax.android.ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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

/** Native Android Live Match Control Room with real-time clock, sport-specific scoring, and timeline. */
public class LiveFragment extends Fragment {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean timerRunning = false;
    private boolean locked = false;
    private Runnable tickRunnable;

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

        List<MatchFixture> selectable = repo.listMatches().stream().filter(m -> m.teamAId != null && m.teamBId != null).toList();
        MatchFixture match = selectable.stream().filter(m -> m.id.equals(act.selectedLiveMatchId)).findFirst()
            .orElse(selectable.stream().filter(m -> "Live".equals(m.status)).findFirst()
            .orElse(selectable.isEmpty() ? null : selectable.get(0)));

        if (match == null) {
            page.addView(ArenaUi.label(requireContext(), "No matches available.", 15, p.textSecondary, true));
            scroll.addView(page);
            return scroll;
        }
        act.selectedLiveMatchId = match.id;

        Team a = repo.findTeam(match.teamAId), b = repo.findTeam(match.teamBId);
        SportConfig sp = repo.getSportConfig(match.sport);
        boolean disabledScore = !repo.canScore() || locked || "Completed".equals(match.status);

        page.addView(ArenaUi.header(requireContext(), "Broadcast Control Room", "Live Match Center", match.sport + " · " + match.round, p));

        // Match Switcher Strip
        HorizontalScrollView strip = new HorizontalScrollView(requireContext());
        strip.setHorizontalScrollBarEnabled(false);
        LinearLayout stripRow = new LinearLayout(requireContext());
        stripRow.setOrientation(LinearLayout.HORIZONTAL);
        for (MatchFixture m : selectable.stream().limit(6).toList()) {
            Team ta = repo.findTeam(m.teamAId), tb = repo.findTeam(m.teamBId);
            boolean sel = m.id.equals(match.id);
            MaterialButton chip = ArenaUi.secondaryButton(requireContext(), (ta != null ? ta.shortCode : "?") + " " + m.scoreA + "–" + m.scoreB + " " + (tb != null ? tb.shortCode : "?"), p);
            if (sel) {
                chip.setBackgroundTintList(android.content.res.ColorStateList.valueOf(p.accentSoft));
                chip.setStrokeColor(android.content.res.ColorStateList.valueOf(p.accent));
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ArenaUi.dp(requireContext(), 8);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> { stopTimer(); act.selectedLiveMatchId = m.id; act.reloadCurrent(); });
            stripRow.addView(chip);
        }
        strip.addView(stripRow);
        page.addView(strip);

        // Lock & Undo Row
        LinearLayout ctrlRow = new LinearLayout(requireContext());
        ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
        ctrlRow.setPadding(0, ArenaUi.dp(requireContext(), 8), 0, ArenaUi.dp(requireContext(), 10));
        MaterialButton undoBtn = ArenaUi.secondaryButton(requireContext(), "↶ Undo", p);
        undoBtn.setEnabled(repo.canUndoScore());
        undoBtn.setOnClickListener(v -> { repo.undoLastScore(); act.reloadCurrent(); ArenaUi.toast(requireContext(), "Score restored."); });
        MaterialButton lockBtn = ArenaUi.secondaryButton(requireContext(), locked ? "🔒 Locked" : "🔓 Lock", p);
        lockBtn.setOnClickListener(v -> { locked = !locked; act.reloadCurrent(); });
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.leftMargin = ArenaUi.dp(requireContext(), 8);
        lockBtn.setLayoutParams(glp);
        ctrlRow.addView(undoBtn); ctrlRow.addView(lockBtn);
        if ("Scheduled".equals(match.status)) {
            MaterialButton startB = ArenaUi.primaryButton(requireContext(), "Start Match", p);
            startB.setEnabled(repo.canScore());
            startB.setLayoutParams(glp);
            startB.setOnClickListener(v -> { repo.startMatch(match.id); act.reloadCurrent(); });
            ctrlRow.addView(startB);
        } else if ("Live".equals(match.status)) {
            MaterialButton finB = ArenaUi.primaryButton(requireContext(), "✓ Finalize", p);
            finB.setEnabled(repo.canScore());
            finB.setLayoutParams(glp);
            finB.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                .setTitle("Finalize Match Result?")
                .setMessage("Confirm final score: " + a.name + " " + match.scoreA + " – " + match.scoreB + " " + b.name + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Finalize", (d, w) -> { stopTimer(); repo.finalizeMatch(match.id); act.reloadCurrent(); ArenaUi.toast(requireContext(), "Result finalized & bracket updated!"); })
                .show());
            ctrlRow.addView(finB);
        }
        page.addView(ctrlRow);

        // Scoreboard Console Card
        LinearLayout console = ArenaUi.card(requireContext(), p);
        LinearLayout statusRow = new LinearLayout(requireContext());
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.addView(ArenaUi.statusBadge(requireContext(), match.status, p));
        TextView perLbl = ArenaUi.label(requireContext(), "  " + match.period.toUpperCase(), 11.5f, p.accent, true);
        statusRow.addView(perLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if ("Live".equals(match.status)) {
            MaterialButton npBtn = ArenaUi.secondaryButton(requireContext(), "Next Period →", p);
            npBtn.setEnabled(!disabledScore);
            npBtn.setOnClickListener(v -> { repo.nextPeriod(match.id); act.reloadCurrent(); });
            statusRow.addView(npBtn);
        }
        console.addView(statusRow);

        // Clock
        TextView clockLbl = ArenaUi.label(requireContext(), ArenaRepository.formatTimer(match.elapsedSec), 32, p.textPrimary, true);
        clockLbl.setGravity(Gravity.CENTER);
        clockLbl.setPadding(0, ArenaUi.dp(requireContext(), 8), 0, ArenaUi.dp(requireContext(), 6));
        console.addView(clockLbl);

        LinearLayout clockBtns = new LinearLayout(requireContext());
        clockBtns.setGravity(Gravity.CENTER);
        MaterialButton tglClock = ArenaUi.secondaryButton(requireContext(), timerRunning ? "⏸ Pause Clock" : "▶ Start Clock", p);
        tglClock.setEnabled(!"Completed".equals(match.status) && repo.canScore());
        tglClock.setOnClickListener(v -> toggleClock(act, repo, match, clockLbl));
        MaterialButton rstClock = ArenaUi.secondaryButton(requireContext(), "Reset", p);
        rstClock.setEnabled(!"Completed".equals(match.status) && repo.canScore());
        rstClock.setLayoutParams(glp);
        rstClock.setOnClickListener(v -> { stopTimer(); repo.updateElapsed(match.id, 0); act.reloadCurrent(); });
        clockBtns.addView(tglClock); clockBtns.addView(rstClock);
        console.addView(clockBtns);

        // Team A vs Team B Score Columns
        LinearLayout teamsRow = new LinearLayout(requireContext());
        teamsRow.setOrientation(LinearLayout.HORIZONTAL);
        teamsRow.setPadding(0, ArenaUi.dp(requireContext(), 14), 0, 0);
        teamsRow.addView(teamScoreColumn(act, repo, match, a, "A", sp, disabledScore, p));
        teamsRow.addView(teamScoreColumn(act, repo, match, b, "B", sp, disabledScore, p));
        console.addView(teamsRow);

        // Momentum bar
        int total = Math.max(1, match.scoreA + match.scoreB);
        int pctA = (match.scoreA == 0 && match.scoreB == 0) ? 50 : (int) Math.round((match.scoreA * 100.0) / total);
        TextView momLbl = ArenaUi.label(requireContext(), a.shortCode + " " + pctA + "% Momentum  ·  " + (100 - pctA) + "% " + b.shortCode, 11.5f, p.textSecondary, true);
        momLbl.setGravity(Gravity.CENTER);
        momLbl.setPadding(0, ArenaUi.dp(requireContext(), 10), 0, ArenaUi.dp(requireContext(), 4));
        console.addView(momLbl);
        console.addView(ArenaUi.progressBar(requireContext(), pctA, p));
        page.addView(console);

        // Quick Events Card
        LinearLayout evCard = ArenaUi.card(requireContext(), p);
        evCard.addView(ArenaUi.label(requireContext(), "QUICK MATCH EVENTS", 11.5f, p.accent, true));
        Spinner evTeamSpin = new Spinner(requireContext());
        evTeamSpin.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, List.of(a.shortCode, b.shortCode)));
        evCard.addView(evTeamSpin);

        HorizontalScrollView qScroll = new HorizontalScrollView(requireContext());
        qScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout qRow = new LinearLayout(requireContext());
        for (String qev : sp.quickEvents) {
            MaterialButton qb = ArenaUi.secondaryButton(requireContext(), "+ " + qev, p);
            qb.setEnabled(repo.canScore() && !"Completed".equals(match.status));
            LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            qlp.rightMargin = ArenaUi.dp(requireContext(), 6);
            qb.setLayoutParams(qlp);
            qb.setOnClickListener(v -> {
                repo.addMatchEvent(match.id, match.elapsedSec, qev + " (" + evTeamSpin.getSelectedItem() + ")");
                act.reloadCurrent();
            });
            qRow.addView(qb);
        }
        qScroll.addView(qRow);
        evCard.addView(qScroll);

        LinearLayout customRow = new LinearLayout(requireContext());
        customRow.setPadding(0, ArenaUi.dp(requireContext(), 8), 0, 0);
        EditText noteIn = new EditText(requireContext()); noteIn.setHint("Custom event note...");
        noteIn.setTextColor(p.textPrimary); noteIn.setHintTextColor(p.textMuted);
        MaterialButton logBtn = ArenaUi.primaryButton(requireContext(), "Log", p);
        logBtn.setEnabled(repo.canScore() && !"Completed".equals(match.status));
        logBtn.setOnClickListener(v -> {
            String txt = noteIn.getText().toString().trim();
            if (!txt.isEmpty()) {
                repo.addMatchEvent(match.id, match.elapsedSec, txt + " (" + evTeamSpin.getSelectedItem() + ")");
                act.reloadCurrent();
            }
        });
        customRow.addView(noteIn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        customRow.addView(logBtn);
        evCard.addView(customRow);
        page.addView(evCard);

        // Live Timeline Card
        LinearLayout tlCard = ArenaUi.card(requireContext(), p);
        tlCard.addView(ArenaUi.label(requireContext(), "LIVE TIMELINE (" + match.events.size() + ")", 11.5f, p.textMuted, true));
        for (int i = match.events.size() - 1; i >= 0; i--) {
            MatchEvent ev = match.events.get(i);
            TextView row = ArenaUi.label(requireContext(), ev.time + "   " + ev.text, 12.5f, p.textPrimary, false);
            row.setPadding(0, ArenaUi.dp(requireContext(), 6), 0, 0);
            tlCard.addView(row);
        }
        if (match.events.isEmpty()) {
            tlCard.addView(ArenaUi.label(requireContext(), "Events appear here as you score.", 12, p.textMuted, false));
        }
        page.addView(tlCard);

        scroll.addView(page);
        return scroll;
    }

    private LinearLayout teamScoreColumn(MainActivity act, ArenaRepository repo, MatchFixture match, Team tm, String side,
                                         SportConfig sp, boolean disabledScore, ArenaUi.Palette p) {
        LinearLayout col = new LinearLayout(requireContext());
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        col.addView(ArenaUi.teamBadge(requireContext(), tm, 42));
        TextView nm = ArenaUi.label(requireContext(), tm.name, 13.5f, p.textPrimary, true);
        nm.setGravity(Gravity.CENTER);
        nm.setPadding(0, ArenaUi.dp(requireContext(), 6), 0, 0);
        col.addView(nm);

        int sc = "A".equals(side) ? match.scoreA : match.scoreB;
        TextView scLbl = ArenaUi.label(requireContext(), String.valueOf(sc), 42, p.textPrimary, true);
        col.addView(scLbl);

        LinearLayout btns = new LinearLayout(requireContext());
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setGravity(Gravity.CENTER);
        for (int inc : sp.increments) {
            MaterialButton b = ArenaUi.primaryButton(requireContext(), "+" + inc, p);
            b.setEnabled(!disabledScore);
            b.setMinimumWidth(0); b.setMinWidth(0);
            b.setPadding(ArenaUi.dp(requireContext(), 10), 0, ArenaUi.dp(requireContext(), 10), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ArenaUi.dp(requireContext(), 4);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> { repo.adjustScore(match.id, side, inc); act.reloadCurrent(); });
            btns.addView(b);
        }
        MaterialButton dec = ArenaUi.secondaryButton(requireContext(), "-1", p);
        dec.setEnabled(!disabledScore && sc > 0);
        dec.setMinimumWidth(0); dec.setMinWidth(0);
        dec.setPadding(ArenaUi.dp(requireContext(), 10), 0, ArenaUi.dp(requireContext(), 10), 0);
        dec.setOnClickListener(v -> { repo.adjustScore(match.id, side, -1); act.reloadCurrent(); });
        btns.addView(dec);
        col.addView(btns);
        return col;
    }

    private void toggleClock(MainActivity act, ArenaRepository repo, MatchFixture match, TextView clockLbl) {
        if (timerRunning) {
            stopTimer();
            repo.updateElapsed(match.id, match.elapsedSec);
            act.reloadCurrent();
        } else {
            if ("Scheduled".equals(match.status)) repo.startMatch(match.id);
            timerRunning = true;
            tickRunnable = new Runnable() {
                @Override public void run() {
                    if (!timerRunning) return;
                    match.elapsedSec++;
                    clockLbl.setText(ArenaRepository.formatTimer(match.elapsedSec));
                    if (match.elapsedSec % 5 == 0) repo.updateElapsed(match.id, match.elapsedSec);
                    handler.postDelayed(this, 1000);
                }
            };
            handler.postDelayed(tickRunnable, 1000);
            act.reloadCurrent();
        }
    }

    public void stopTimer() {
        timerRunning = false;
        if (tickRunnable != null) handler.removeCallbacks(tickRunnable);
    }

    @Override
    public void onDestroyView() {
        stopTimer();
        super.onDestroyView();
    }
}
