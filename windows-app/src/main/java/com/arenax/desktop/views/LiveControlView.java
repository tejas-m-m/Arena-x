package com.arenax.desktop.views;

import com.arenax.core.model.*;
import com.arenax.core.service.ArenaService;
import com.arenax.desktop.*;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.util.List;

/** Broadcast Live Match Control Room with real-time clock, TV scorebug, pitch balance, and event timeline. */
public final class LiveControlView {
    private static Timeline clockTimeline;
    private static boolean timerRunning = false;
    private static boolean controlsLocked = false;

    private LiveControlView() {}

    public static void stopTimer() {
        if (clockTimeline != null) {
            clockTimeline.stop();
            clockTimeline = null;
        }
        timerRunning = false;
    }

    public static boolean isControlsLocked() { return controlsLocked; }
    public static void toggleLock() { controlsLocked = !controlsLocked; }

    public static Node build(DesktopContext ctx) {
        ArenaService svc = ctx.service();
        WorkspaceSnapshot ws = svc.getWorkspace();
        ThemeManager.ThemePalette p = ctx.palette();
        VBox page = new VBox(16);

        List<MatchFixture> selectable = ws.getMatches().stream().filter(m -> m.getTeamAId() != null && m.getTeamBId() != null).toList();
        MatchFixture match = selectable.stream().filter(m -> m.getId().equals(ctx.getSelectedLiveMatchId())).findFirst()
            .orElse(selectable.stream().filter(m -> "Live".equals(m.getStatus())).findFirst()
            .orElse(selectable.stream().filter(m -> "Scheduled".equals(m.getStatus())).findFirst()
            .orElse(selectable.isEmpty() ? null : selectable.get(0))));

        if (match == null) {
            page.getChildren().add(new Label("No matches with assigned teams available."));
            return page;
        }
        ctx.setSelectedLiveMatchId(match.getId());

        Team a = findTeam(ws, match.getTeamAId()), b = findTeam(ws, match.getTeamBId());
        Tournament t = ws.getTournaments().stream().filter(x -> x.getId().equals(match.getTournamentId())).findFirst().orElse(null);
        Venue v = ws.getVenues().stream().filter(x -> x.getId().equals(match.getVenueId())).findFirst().orElse(null);
        SportConfig sp = svc.getSportConfig(match.getSport());
        boolean disabledScore = !svc.canScore() || controlsLocked || "Completed".equals(match.getStatus());

        Button focusBtn = new Button(ctx.isCourtsideFocus() ? "Exit Focus" : "Courtside Focus");
        focusBtn.getStyleClass().add(ctx.isCourtsideFocus() ? "btn-primary" : "btn-secondary");
        focusBtn.setOnAction(e -> { ctx.setCourtsideFocus(!ctx.isCourtsideFocus()); ctx.refreshChrome(); ctx.refreshPage(); });

        Button undoBtn = new Button("↶ Undo Score"); undoBtn.getStyleClass().add("btn-secondary");
        undoBtn.setDisable(!svc.canUndo());
        undoBtn.setOnAction(e -> { svc.undoLastAction(); ctx.refreshChrome(); ctx.refreshPage(); ctx.toast("Previous score restored.", "info", false); });

        Button lockBtn = new Button(controlsLocked ? "🔒 Locked" : "🔓 Lock Controls");
        lockBtn.getStyleClass().add(controlsLocked ? "btn-primary" : "btn-secondary");
        lockBtn.setOnAction(e -> { controlsLocked = !controlsLocked; ctx.refreshPage(); ctx.toast(controlsLocked ? "Score controls locked." : "Score controls unlocked.", "info", false); });

        page.getChildren().add(UiHelper.pageHeader("Broadcast Control Room", "Live Match Center", null, p, focusBtn, undoBtn, lockBtn));

        // Switchable match strip
        HBox strip = new HBox(10);
        for (MatchFixture m : selectable.stream().limit(6).toList()) {
            Team ta = findTeam(ws, m.getTeamAId()), tb = findTeam(ws, m.getTeamBId());
            boolean sel = m.getId().equals(match.getId());
            VBox chip = new VBox(4);
            chip.setMinWidth(185);
            chip.setPadding(new Insets(9, 12, 9, 12));
            chip.setStyle("-fx-background-color: " + (sel ? p.accentSoft() : p.bgSurface()) + "; -fx-border-color: " + (sel ? p.accent() : p.borderSubtle()) + "; -fx-border-radius: 10; -fx-background-radius: 10; -fx-cursor: hand;");
            HBox r1 = new HBox(new Label(m.getSport().toUpperCase()) {{ setStyle("-fx-font-size:10px; -fx-font-weight:700; -fx-text-fill:" + p.textMuted() + ";"); }}, new Region(), UiHelper.statusBadge(m.getStatus(), p));
            HBox.setHgrow(r1.getChildren().get(1), Priority.ALWAYS);
            String scStr = "Scheduled".equals(m.getStatus()) ? m.getTime() : (m.getScoreA() + " – " + m.getScoreB());
            HBox r2 = new HBox(new Label(ta.getShortCode() + " vs " + tb.getShortCode()) {{ setStyle("-fx-font-weight:800; -fx-font-size:12.5px;"); }}, new Region(), new Label(scStr) {{ setStyle("-fx-font-weight:800;"); }});
            HBox.setHgrow(r2.getChildren().get(1), Priority.ALWAYS);
            chip.getChildren().addAll(r1, r2);
            chip.setOnMouseClicked(e -> { stopTimer(); ctx.setSelectedLiveMatchId(m.getId()); ctx.refreshPage(); });
            strip.getChildren().add(chip);
        }
        ScrollPane stripScroll = new ScrollPane(strip);
        stripScroll.setFitToHeight(true);
        stripScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        page.getChildren().add(stripScroll);

        // Broadcast TV Scorebug
        Label bugClock = new Label(ArenaService.formatTimer(match.getElapsedSec()));
        bugClock.setStyle("-fx-font-family: Consolas, monospace; -fx-font-weight: 800; -fx-text-fill: #FF9B70;");
        HBox bug = new HBox(14,
            UiHelper.statusBadge(match.getStatus(), p),
            new Label(match.getPeriod().toUpperCase()) {{ setStyle("-fx-text-fill:#9AA2B1; -fx-font-weight:700; -fx-font-size:11px;"); }},
            bugClock,
            new Region(),
            new Label(a.getShortCode() + "  " + match.getScoreA() + " — " + match.getScoreB() + "  " + b.getShortCode()) {{ setStyle("-fx-text-fill:#FFFFFF; -fx-font-weight:900; -fx-font-size:14px;"); }},
            new Region(),
            new Label("Broadcast Feed · " + (t != null ? t.getName() : "ARENA X")) {{ setStyle("-fx-text-fill:#9AA2B1; -fx-font-size:11px;"); }}
        );
        HBox.setHgrow(bug.getChildren().get(3), Priority.ALWAYS);
        HBox.setHgrow(bug.getChildren().get(5), Priority.ALWAYS);
        bug.setAlignment(Pos.CENTER_LEFT);
        bug.setPadding(new Insets(10, 16, 10, 16));
        bug.setStyle("-fx-background-color: #12151C; -fx-border-color: " + p.borderDefault() + "; -fx-background-radius: 10; -fx-border-radius: 10;");
        page.getChildren().add(bug);

        // Hero Broadcast Console
        VBox console = UiHelper.card(p);
        HBox topBar = new HBox(10);
        topBar.setAlignment(Pos.CENTER_LEFT);
        Label infoLbl = new Label((t != null ? t.getName() : "Match") + " · " + match.getRound() + " · " + (v != null ? v.getName() : "Venue TBD"));
        infoLbl.setStyle("-fx-font-weight: 700; -fx-text-fill: " + p.textSecondary() + ";");
        Region spTop = new Region(); HBox.setHgrow(spTop, Priority.ALWAYS);
        topBar.getChildren().addAll(infoLbl, spTop, UiHelper.statusBadge(match.getStatus(), p));

        if ("Scheduled".equals(match.getStatus())) {
            Button startM = new Button("Start Match"); startM.getStyleClass().add("btn-primary"); startM.setDisable(!svc.canScore());
            startM.setOnAction(e -> { svc.startMatch(match.getId()); ctx.refreshChrome(); ctx.refreshPage(); ctx.toast("Match is now Live!", "success", false); });
            topBar.getChildren().add(startM);
        } else if ("Live".equals(match.getStatus())) {
            Button finM = new Button("✓ Finalize Result"); finM.getStyleClass().add("btn-primary"); finM.setDisable(!svc.canScore());
            finM.setOnAction(e -> {
                if (UiHelper.confirm(ctx.stage(), "Finalize Match Result?", "Confirm final score: " + a.getName() + " " + match.getScoreA() + " – " + match.getScoreB() + " " + b.getName() + ".\nStandings and brackets will update automatically.")) {
                    stopTimer();
                    svc.finalizeMatch(match.getId());
                    ctx.refreshChrome(); ctx.refreshPage();
                    ctx.toast("Result finalized & synced!", "success", true);
                }
            });
            topBar.getChildren().add(finM);
        }

        // 3-Column Scoreboard
        GridPane sbGrid = new GridPane();
        sbGrid.setHgap(20);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(i == 1 ? 30 : 35);
            sbGrid.getColumnConstraints().add(cc);
        }

        VBox teamACol = buildTeamScoreColumn(ctx, match, a, "A", sp, disabledScore, p);
        VBox teamBCol = buildTeamScoreColumn(ctx, match, b, "B", sp, disabledScore, p);

        // Center Clock & Period Controls
        VBox centerCol = new VBox(10);
        centerCol.setAlignment(Pos.CENTER);
        Label periodLbl = new Label(match.getPeriod().toUpperCase());
        periodLbl.setStyle("-fx-font-size: 11.5px; -fx-font-weight: 800; -fx-text-fill: " + p.accent() + ";");
        Button nextPer = new Button("Next Period →"); nextPer.getStyleClass().add("btn-ghost");
        nextPer.setVisible("Live".equals(match.getStatus())); nextPer.setManaged("Live".equals(match.getStatus()));
        nextPer.setDisable(disabledScore);
        nextPer.setOnAction(e -> { svc.nextPeriod(match.getId()); ctx.refreshPage(); });

        Label clockLbl = new Label(ArenaService.formatTimer(match.getElapsedSec()));
        clockLbl.setStyle("-fx-font-family: Consolas, monospace; -fx-font-size: 34px; -fx-font-weight: 900; -fx-background-color: " + p.bgElevated() + "; -fx-padding: 10 22; -fx-background-radius: 12; -fx-border-color: " + p.borderSubtle() + "; -fx-border-radius: 12;");

        Button timerBtn = new Button(timerRunning ? "⏸ Pause" : "▶ Start"); timerBtn.getStyleClass().add("btn-secondary");
        timerBtn.setDisable("Completed".equals(match.getStatus()) || !svc.canScore());
        timerBtn.setOnAction(e -> toggleClock(ctx, match, clockLbl, bugClock));

        Button resetBtn = new Button("Reset"); resetBtn.getStyleClass().add("btn-ghost");
        resetBtn.setDisable("Completed".equals(match.getStatus()) || !svc.canScore());
        resetBtn.setOnAction(e -> { stopTimer(); svc.updateElapsed(match.getId(), 0); ctx.refreshPage(); });

        centerCol.getChildren().addAll(new HBox(6, periodLbl, nextPer) {{ setAlignment(Pos.CENTER); }}, clockLbl, new HBox(8, timerBtn, resetBtn) {{ setAlignment(Pos.CENTER); }});

        sbGrid.add(teamACol, 0, 0);
        sbGrid.add(centerCol, 1, 0);
        sbGrid.add(teamBCol, 2, 0);

        // Pitch Momentum Bar
        int totalPts = Math.max(1, match.getScoreA() + match.getScoreB());
        int pctA = (match.getScoreA() == 0 && match.getScoreB() == 0) ? 50 : (int) Math.round((match.getScoreA() * 100.0) / totalPts);
        HBox momentum = new HBox(10);
        momentum.setAlignment(Pos.CENTER_LEFT);
        momentum.setPadding(new Insets(10, 14, 10, 14));
        momentum.setStyle("-fx-background-color: " + p.bgElevated() + "; -fx-border-color: " + p.borderSubtle() + "; -fx-border-radius: 10; -fx-background-radius: 10;");
        Label mA = new Label(a.getShortCode() + " · " + pctA + "% Momentum"); mA.setStyle("-fx-font-weight:800; -fx-font-size:12px;");
        Region mSp1 = new Region(); HBox.setHgrow(mSp1, Priority.ALWAYS);
        Label mMid = new Label("LIVE PITCH BALANCE"); mMid.setStyle("-fx-font-size:10.5px; -fx-font-weight:700; -fx-text-fill:" + p.textMuted() + ";");
        Region mSp2 = new Region(); HBox.setHgrow(mSp2, Priority.ALWAYS);
        Label mB = new Label((100 - pctA) + "% · " + b.getShortCode()); mB.setStyle("-fx-font-weight:800; -fx-font-size:12px;");
        momentum.getChildren().addAll(mA, mSp1, mMid, mSp2, mB);

        console.getChildren().addAll(topBar, sbGrid, momentum);
        page.getChildren().add(console);

        // Quick-Tap Events + Live Timeline
        HBox bottom = new HBox(16);
        VBox evBox = UiHelper.card(p); HBox.setHgrow(evBox, Priority.ALWAYS); evBox.setPrefWidth(400);
        evBox.getChildren().add(new Label("Quick Match Events") {{ setStyle("-fx-font-size:15px; -fx-font-weight:800;"); }});
        ComboBox<String> evTeam = new ComboBox<>();
        evTeam.getItems().addAll(a.getShortCode(), b.getShortCode());
        evTeam.setValue(a.getShortCode());

        List<Player> roster = ws.getPlayers().stream().filter(pl -> a.getId().equals(pl.getTeamId()) || b.getId().equals(pl.getTeamId())).toList();
        ComboBox<String> evPlayer = new ComboBox<>();
        evPlayer.getItems().add("Player (Optional)");
        roster.forEach(pl -> evPlayer.getItems().add(pl.getName() + " (#" + pl.getJersey() + ")"));
        evPlayer.setValue("Player (Optional)");

        FlowPane quickEvs = new FlowPane(7, 7);
        for (String qev : sp.getQuickEvents()) {
            Button qb = new Button("+ " + qev); qb.getStyleClass().add("btn-secondary");
            qb.setDisable(!svc.canScore() || "Completed".equals(match.getStatus()));
            qb.setOnAction(e -> {
                String plTxt = "Player (Optional)".equals(evPlayer.getValue()) ? "" : " — " + evPlayer.getValue();
                svc.addMatchEvent(match.getId(), qev + plTxt + " (" + evTeam.getValue() + ")");
                ctx.refreshPage();
            });
            quickEvs.getChildren().add(qb);
        }

        TextField noteIn = new TextField(); noteIn.setPromptText("Custom event note..."); HBox.setHgrow(noteIn, Priority.ALWAYS);
        Button logBtn = new Button("Log"); logBtn.getStyleClass().add("btn-primary");
        logBtn.setDisable(!svc.canScore() || "Completed".equals(match.getStatus()));
        logBtn.setOnAction(e -> {
            String note = noteIn.getText().trim();
            if (note.isEmpty()) return;
            String plTxt = "Player (Optional)".equals(evPlayer.getValue()) ? "" : " — " + evPlayer.getValue();
            svc.addMatchEvent(match.getId(), note + plTxt + " (" + evTeam.getValue() + ")");
            ctx.refreshPage();
        });
        evBox.getChildren().addAll(quickEvs, new HBox(8, evTeam, evPlayer), new HBox(8, noteIn, logBtn));

        VBox tlBox = UiHelper.card(p); HBox.setHgrow(tlBox, Priority.ALWAYS); tlBox.setPrefWidth(400);
        tlBox.getChildren().add(new Label("Live Timeline (" + match.getEvents().size() + " events)") {{ setStyle("-fx-font-size:15px; -fx-font-weight:800;"); }});
        VBox tlList = new VBox(7);
        List<MatchEvent> evs = match.getEvents();
        if (evs.isEmpty()) {
            tlList.getChildren().add(new Label("Events appear here in real time as you score.") {{ setStyle("-fx-text-fill:" + p.textMuted() + ";"); }});
        } else {
            for (int i = evs.size() - 1; i >= 0; i--) {
                MatchEvent ev = evs.get(i);
                HBox row = new HBox(10,
                    new Label(ev.getTime()) {{ setStyle("-fx-font-family:Consolas, monospace; -fx-font-weight:800; -fx-text-fill:" + p.accent() + ";"); }},
                    new Label(ev.getText()) {{ setWrapText(true); }}
                );
                row.setPadding(new Insets(7, 10, 7, 10));
                row.setStyle("-fx-background-color: " + p.bgElevated() + "; -fx-background-radius: 8;");
                tlList.getChildren().add(row);
            }
        }
        ScrollPane tlScroll = new ScrollPane(tlList); tlScroll.setFitToWidth(true); tlScroll.setMaxHeight(190);
        tlBox.getChildren().add(tlScroll);

        bottom.getChildren().addAll(evBox, tlBox);
        page.getChildren().add(bottom);
        return page;
    }

    private static VBox buildTeamScoreColumn(DesktopContext ctx, MatchFixture match, Team tm, String side,
                                            SportConfig sp, boolean disabledScore, ThemeManager.ThemePalette p) {
        VBox col = new VBox(10);
        col.setAlignment(Pos.CENTER);
        Label nameLbl = new Label(tm.getName());
        nameLbl.setStyle("-fx-font-size: 19px; -fx-font-weight: 800;");
        int score = "A".equals(side) ? match.getScoreA() : match.getScoreB();
        Label scoreLbl = new Label(String.valueOf(score));
        scoreLbl.setStyle("-fx-font-size: 58px; -fx-font-weight: 900;");

        HBox btns = new HBox(6);
        btns.setAlignment(Pos.CENTER);
        for (int inc : sp.getIncrements()) {
            Button b = new Button("+" + inc); b.getStyleClass().add("btn-primary");
            b.setDisable(disabledScore);
            b.setOnAction(e -> {
                ctx.service().adjustScore(match.getId(), side, inc);
                ctx.refreshChrome(); ctx.refreshPage();
            });
            btns.getChildren().add(b);
        }
        Button dec = new Button("-1"); dec.getStyleClass().add("btn-secondary");
        dec.setDisable(disabledScore || score <= 0);
        dec.setOnAction(e -> {
            ctx.service().adjustScore(match.getId(), side, -1);
            ctx.refreshChrome(); ctx.refreshPage();
        });
        btns.getChildren().add(dec);

        col.getChildren().addAll(UiHelper.teamBadge(tm, 52), nameLbl, scoreLbl, btns);
        return col;
    }

    private static void toggleClock(DesktopContext ctx, MatchFixture match, Label clockLbl, Label bugClock) {
        if (timerRunning) {
            stopTimer();
            ctx.service().updateElapsed(match.getId(), match.getElapsedSec());
        } else {
            if ("Scheduled".equals(match.getStatus())) {
                ctx.service().startMatch(match.getId());
            }
            timerRunning = true;
            clockTimeline = new Timeline(new KeyFrame(Duration.seconds(1), ev -> {
                match.setElapsedSec(match.getElapsedSec() + 1);
                String tStr = ArenaService.formatTimer(match.getElapsedSec());
                clockLbl.setText(tStr);
                bugClock.setText(tStr);
                if (match.getElapsedSec() % 5 == 0) {
                    ctx.service().updateElapsed(match.getId(), match.getElapsedSec());
                }
            }));
            clockTimeline.setCycleCount(Timeline.INDEFINITE);
            clockTimeline.play();
        }
        ctx.refreshPage();
    }

    private static Team findTeam(WorkspaceSnapshot ws, String id) {
        if (id == null) return null;
        return ws.getTeams().stream().filter(t -> t.getId().equals(id)).findFirst().orElse(null);
    }
}
