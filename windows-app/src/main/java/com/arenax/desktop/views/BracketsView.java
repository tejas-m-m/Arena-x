package com.arenax.desktop.views;

import com.arenax.core.model.*;
import com.arenax.desktop.*;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Polyline;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.*;

/** Interactive Tournament Brackets view with connector lines, path highlighting, and match inspector. */
public final class BracketsView {
    private static String formatOverride = "auto";
    private static boolean compactMode = false;

    private BracketsView() {}

    public static Node build(DesktopContext ctx) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        ThemeManager.ThemePalette p = ctx.palette();
        VBox page = new VBox(16);

        Tournament tourney = ws.getTournaments().stream()
            .filter(t -> t.getId().equals(ctx.getSelectedBracketTournamentId())).findFirst()
            .orElse(ws.getTournaments().isEmpty() ? null : ws.getTournaments().get(0));
        if (tourney == null) {
            page.getChildren().add(new Label("No tournaments available."));
            return page;
        }
        ctx.setSelectedBracketTournamentId(tourney.getId());
        String activeFormat = "auto".equals(formatOverride) ? tourney.getFormat() : formatOverride;

        ComboBox<Tournament> tBox = new ComboBox<>();
        tBox.getItems().addAll(ws.getTournaments());
        tBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Tournament t) { return t == null ? "" : t.getName(); }
            @Override public Tournament fromString(String s) { return null; }
        });
        tBox.setValue(tourney);
        tBox.setOnAction(e -> {
            if (tBox.getValue() != null) {
                ctx.setSelectedBracketTournamentId(tBox.getValue().getId());
                formatOverride = "auto";
                ctx.refreshPage();
            }
        });

        Button compactBtn = new Button(compactMode ? "Expanded" : "Compact");
        compactBtn.getStyleClass().add("btn-secondary");
        compactBtn.setOnAction(e -> { compactMode = !compactMode; ctx.refreshPage(); });

        HBox fmtTabs = new HBox(4);
        for (String fmt : List.of("Single Elimination", "Double Elimination", "Round Robin", "League")) {
            Button fb = new Button(fmt.replace(" Elimination", " Elim"));
            fb.getStyleClass().add(fmt.equals(activeFormat) ? "btn-primary" : "btn-secondary");
            fb.setOnAction(e -> { formatOverride = fmt; ctx.refreshPage(); });
            fmtTabs.getChildren().add(fb);
        }

        page.getChildren().add(UiHelper.pageHeader("Knockout & Format Engine", "Tournament Brackets", "Hover any team to highlight their path, or click a match node to inspect or advance.", p, tBox, compactBtn, fmtTabs));

        List<MatchFixture> tMatches = ws.getMatches().stream().filter(m -> tourney.getId().equals(m.getTournamentId())).toList();
        List<Team> tTeams = ws.getTeams().stream().filter(tm -> tourney.getId().equals(tm.getTournamentId())).toList();

        if ("Single Elimination".equals(activeFormat)) {
            List<MatchFixture> qf = tMatches.stream().filter(m -> "Quarterfinal".equals(m.getRound())).sorted(Comparator.comparingInt(MatchFixture::getSlot)).toList();
            List<MatchFixture> sf = tMatches.stream().filter(m -> "Semifinal".equals(m.getRound())).sorted(Comparator.comparingInt(MatchFixture::getSlot)).toList();
            List<MatchFixture> fin = tMatches.stream().filter(m -> "Final".equals(m.getRound())).toList();

            if (qf.isEmpty() && sf.isEmpty() && fin.isEmpty()) {
                VBox empty = UiHelper.card(p);
                empty.getChildren().add(new Label("No knockout bracket seeded for " + tourney.getName() + ". Switch to Apex Champions Cup 2026 to view the live 8-team bracket."));
                page.getChildren().add(empty);
                return page;
            }

            VBox canvasCard = UiHelper.card(p);
            Pane overlayPane = new Pane();
            Pane linesLayer = new Pane();
            linesLayer.setMouseTransparent(true);

            HBox cols = new HBox(compactMode ? 42 : 70);
            cols.setPadding(new Insets(16));

            Map<String, VBox> nodeBoxes = new LinkedHashMap<>();
            VBox qfCol = roundColumn("QUARTERFINALS", qf, ws, p, nodeBoxes, ctx);
            VBox sfCol = roundColumn("SEMIFINALS", sf, ws, p, nodeBoxes, ctx);
            VBox finCol = roundColumn("GRAND FINAL", fin, ws, p, nodeBoxes, ctx);

            MatchFixture champMatch = fin.isEmpty() ? null : fin.get(0);
            Team champ = (champMatch != null && "Completed".equals(champMatch.getStatus()))
                ? findTeam(ws, champMatch.getScoreA() >= champMatch.getScoreB() ? champMatch.getTeamAId() : champMatch.getTeamBId())
                : null;
            VBox champCard = new VBox(6,
                new Label("🏆 TOURNAMENT CHAMPION") {{ setStyle("-fx-font-size:10.5px; -fx-font-weight:800; -fx-text-fill:" + p.accent() + ";"); }},
                new Label(champ != null ? champ.getName() : "To Be Crowned") {{ setStyle("-fx-font-size:16px; -fx-font-weight:900;"); }}
            );
            champCard.setAlignment(Pos.CENTER);
            champCard.setPadding(new Insets(16));
            champCard.setStyle("-fx-background-color: " + p.accentSoft() + "; -fx-border-color: " + p.accent() + "; -fx-border-radius: 12; -fx-background-radius: 12;");
            finCol.getChildren().add(champCard);

            cols.getChildren().addAll(qfCol, sfCol, finCol);
            overlayPane.getChildren().addAll(linesLayer, cols);

            Platform.runLater(() -> drawLines(linesLayer, overlayPane, qf, sf, fin, nodeBoxes, p));
            ScrollPane sp = new ScrollPane(overlayPane);
            sp.setFitToHeight(true);
            canvasCard.getChildren().add(sp);
            page.getChildren().add(canvasCard);
        } else if ("Double Elimination".equals(activeFormat)) {
            HBox split = new HBox(16);
            VBox upper = UiHelper.card(p); HBox.setHgrow(upper, Priority.ALWAYS);
            upper.getChildren().add(new Label("Upper Bracket (Winners · 0 Losses)") {{ setStyle("-fx-font-size:15px; -fx-font-weight:800;"); }});
            String s0 = tTeams.size() > 0 ? tTeams.get(0).getName() : "Seed #1";
            String s1 = tTeams.size() > 1 ? tTeams.get(1).getName() : "Seed #4";
            String s2 = tTeams.size() > 2 ? tTeams.get(2).getName() : "Seed #2";
            String s3 = tTeams.size() > 3 ? tTeams.get(3).getName() : "Seed #3";
            upper.getChildren().addAll(simplePairBox(s0, s1, p), simplePairBox(s2, s3, p));

            VBox lower = UiHelper.card(p); HBox.setHgrow(lower, Priority.ALWAYS);
            lower.getChildren().add(new Label("Lower Bracket (Elimination)") {{ setStyle("-fx-font-size:15px; -fx-font-weight:800;"); }});
            lower.getChildren().add(simplePairBox("Loser of Upper Match 1", "Loser of Upper Match 2", p));
            lower.getChildren().add(new Label("Lower Bracket champion meets Upper Bracket champion in the Grand Final.") {{ setStyle("-fx-text-fill:" + p.textSecondary() + ";"); setWrapText(true); }});
            split.getChildren().addAll(upper, lower);
            page.getChildren().add(split);
        } else if ("Round Robin".equals(activeFormat)) {
            VBox card = UiHelper.card(p);
            List<Team> rr = tTeams.stream().limit(6).toList();
            if (rr.size() < 2) {
                card.getChildren().add(new Label("Assign at least 2 teams to view the Round Robin head-to-head matrix."));
            } else {
                GridPane matrix = new GridPane();
                matrix.setHgap(6); matrix.setVgap(6);
                matrix.add(new Label("Head-to-Head") {{ setStyle("-fx-font-weight:800;"); }}, 0, 0);
                for (int c = 0; c < rr.size(); c++) {
                    Label h = new Label(rr.get(c).getShortCode()); h.setStyle("-fx-font-weight:800; -fx-padding:6;");
                    matrix.add(h, c + 1, 0);
                }
                for (int r = 0; r < rr.size(); r++) {
                    Team rt = rr.get(r);
                    matrix.add(new Label(rt.getName()) {{ setStyle("-fx-font-weight:700; -fx-padding:6;"); }}, 0, r + 1);
                    for (int c = 0; c < rr.size(); c++) {
                        Team ct = rr.get(c);
                        if (rt.getId().equals(ct.getId())) {
                            matrix.add(new Label("—") {{ setStyle("-fx-padding:6; -fx-text-fill:" + p.textMuted() + ";"); }}, c + 1, r + 1);
                        } else {
                            MatchFixture m = tMatches.stream().filter(x -> (rt.getId().equals(x.getTeamAId()) && ct.getId().equals(x.getTeamBId())) || (rt.getId().equals(x.getTeamBId()) && ct.getId().equals(x.getTeamAId()))).findFirst().orElse(null);
                            String txt = m == null ? "—" : ("Scheduled".equals(m.getStatus()) ? m.getDate() : ((rt.getId().equals(m.getTeamAId()) ? m.getScoreA() : m.getScoreB()) + "–" + (rt.getId().equals(m.getTeamAId()) ? m.getScoreB() : m.getScoreA())));
                            matrix.add(new Label(txt) {{ setStyle("-fx-padding:6; -fx-font-weight:700;"); }}, c + 1, r + 1);
                        }
                    }
                }
                card.getChildren().add(matrix);
            }
            page.getChildren().add(card);
        } else {
            page.getChildren().add(LeaderboardsView.buildStandingsTable(ctx, tourney.getId()));
        }

        return page;
    }

    private static VBox roundColumn(String title, List<MatchFixture> matches, WorkspaceSnapshot ws, ThemeManager.ThemePalette p, Map<String, VBox> nodeBoxes, DesktopContext ctx) {
        VBox col = new VBox(compactMode ? 14 : 24);
        col.setAlignment(Pos.CENTER);
        col.setMinWidth(235);
        Label hdr = new Label(title);
        hdr.setStyle("-fx-font-size: 11px; -fx-font-weight: 800; -fx-text-fill: " + p.textMuted() + ";");
        col.getChildren().add(hdr);

        for (MatchFixture m : matches) {
            Team a = findTeam(ws, m.getTeamAId()), b = findTeam(ws, m.getTeamBId());
            boolean aWin = "Completed".equals(m.getStatus()) && m.getScoreA() > m.getScoreB();
            boolean bWin = "Completed".equals(m.getStatus()) && m.getScoreB() > m.getScoreA();

            VBox node = new VBox();
            node.setMinWidth(230);
            node.setStyle("-fx-background-color: " + p.bgSurface() + "; -fx-border-color: " + p.borderDefault() + "; -fx-border-radius: 10; -fx-background-radius: 10; -fx-cursor: hand;");

            HBox top = new HBox(new Label(m.getDate()) {{ setStyle("-fx-font-size:10.5px; -fx-text-fill:" + p.textMuted() + ";"); }}, new Region(), new Label(m.getStatus()) {{ setStyle("-fx-font-size:10.5px; -fx-font-weight:800; -fx-text-fill:" + ("Live".equals(m.getStatus()) ? p.danger() : p.textMuted()) + ";"); }});
            HBox.setHgrow(top.getChildren().get(1), Priority.ALWAYS);
            top.setPadding(new Insets(5, 10, 5, 10));
            top.setStyle("-fx-background-color: " + p.bgElevated() + "; -fx-background-radius: 10 10 0 0;");

            HBox rowA = teamNodeRow(a, "Scheduled".equals(m.getStatus()) ? "—" : String.valueOf(m.getScoreA()), aWin, p);
            HBox rowB = teamNodeRow(b, "Scheduled".equals(m.getStatus()) ? "—" : String.valueOf(m.getScoreB()), bWin, p);
            rowB.setStyle(rowB.getStyle() + "-fx-border-color: " + p.borderSubtle() + " transparent transparent transparent;");

            node.getChildren().addAll(top, rowA, rowB);
            node.setOnMouseClicked(e -> openBracketInspector(ctx, m));
            nodeBoxes.put(m.getId(), node);
            col.getChildren().add(node);
        }
        return col;
    }

    private static HBox teamNodeRow(Team tm, String scoreTxt, boolean winner, ThemeManager.ThemePalette p) {
        HBox row = new HBox(8,
            UiHelper.teamBadge(tm, 22),
            new Label(tm != null ? tm.getName() : "Awaiting Winner") {{ setStyle("-fx-font-weight:700; -fx-font-size:12.5px;"); }},
            new Region(),
            new Label(scoreTxt) {{ setStyle("-fx-font-weight:800; -fx-text-fill:" + (winner ? p.accent() : p.textSecondary()) + ";"); }}
        );
        HBox.setHgrow(row.getChildren().get(2), Priority.ALWAYS);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(8, 10, 8, 10));
        if (winner) row.setStyle("-fx-background-color: " + p.accentSoft() + ";");
        return row;
    }

    private static void drawLines(Pane linesLayer, Pane rootPane, List<MatchFixture> qf, List<MatchFixture> sf, List<MatchFixture> fin, Map<String, VBox> nodeBoxes, ThemeManager.ThemePalette p) {
        linesLayer.getChildren().clear();
        for (MatchFixture q : qf) {
            int slot = (int) Math.ceil(Math.max(1, q.getSlot()) / 2.0);
            sf.stream().filter(s -> s.getSlot() == slot).findFirst().ifPresent(target ->
                connect(linesLayer, rootPane, nodeBoxes.get(q.getId()), nodeBoxes.get(target.getId()), "Completed".equals(q.getStatus()), p));
        }
        for (MatchFixture s : sf) {
            if (!fin.isEmpty()) connect(linesLayer, rootPane, nodeBoxes.get(s.getId()), nodeBoxes.get(fin.get(0).getId()), "Completed".equals(s.getStatus()), p);
        }
    }

    private static void connect(Pane layer, Pane root, VBox from, VBox to, boolean completed, ThemeManager.ThemePalette p) {
        if (from == null || to == null) return;
        var b1 = root.sceneToLocal(from.localToScene(from.getBoundsInLocal()));
        var b2 = root.sceneToLocal(to.localToScene(to.getBoundsInLocal()));
        double x1 = b1.getMaxX(), y1 = (b1.getMinY() + b1.getMaxY()) / 2.0;
        double x2 = b2.getMinX(), y2 = (b2.getMinY() + b2.getMaxY()) / 2.0;
        double midX = x1 + (x2 - x1) / 2.0;
        Polyline line = new Polyline(x1, y1, midX, y1, midX, y2, x2, y2);
        line.setStroke(Color.web(completed ? p.accent() : p.borderDefault()));
        line.setStrokeWidth(completed ? 2.2 : 1.5);
        layer.getChildren().add(line);
    }

    private static VBox simplePairBox(String top, String bot, ThemeManager.ThemePalette p) {
        VBox box = new VBox(6);
        box.setStyle("-fx-background-color:" + p.bgElevated() + "; -fx-border-color:" + p.borderDefault() + "; -fx-border-radius:10; -fx-background-radius:10; -fx-padding:10;");
        box.getChildren().addAll(new Label(top) {{ setStyle("-fx-font-weight:700;"); }}, new Separator(), new Label(bot) {{ setStyle("-fx-font-weight:700;"); }});
        return box;
    }

    private static void openBracketInspector(DesktopContext ctx, MatchFixture m) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        Team a = findTeam(ws, m.getTeamAId()), b = findTeam(ws, m.getTeamBId());
        ThemeManager.ThemePalette p = ctx.palette();
        Stage dlg = new Stage();
        dlg.initOwner(ctx.stage());
        dlg.initModality(Modality.WINDOW_MODAL);
        dlg.setTitle(m.getRound() + " — Match Inspector");

        VBox root = new VBox(14);
        root.setPadding(new Insets(20));
        root.setMinWidth(440);
        root.setStyle("-fx-background-color: " + p.bgSurface() + ";");

        HBox scoreCard = new HBox(12,
            new Label(a != null ? a.getName() : "Awaiting Winner") {{ setStyle("-fx-font-weight:800;"); }},
            new Region(),
            new Label("Scheduled".equals(m.getStatus()) ? "vs" : m.getScoreA() + " – " + m.getScoreB()) {{ setStyle("-fx-font-size:18px; -fx-font-weight:900; -fx-text-fill:" + p.accent() + ";"); }},
            new Region(),
            new Label(b != null ? b.getName() : "Awaiting Winner") {{ setStyle("-fx-font-weight:800;"); }}
        );
        HBox.setHgrow(scoreCard.getChildren().get(1), Priority.ALWAYS);
        HBox.setHgrow(scoreCard.getChildren().get(3), Priority.ALWAYS);
        scoreCard.getStyleClass().add("card-elevated");
        root.getChildren().add(scoreCard);

        if (a != null && b != null && !"Completed".equals(m.getStatus()) && ctx.service().canScore()) {
            Button advA = new Button("Advance " + a.getShortCode()); advA.getStyleClass().add("btn-secondary");
            advA.setOnAction(e -> { ctx.service().quickAdvanceBracketMatch(m.getId(), "A"); dlg.close(); ctx.refreshChrome(); ctx.refreshPage(); ctx.toast(a.getName() + " advanced!", "success", true); });
            Button advB = new Button("Advance " + b.getShortCode()); advB.getStyleClass().add("btn-secondary");
            advB.setOnAction(e -> { ctx.service().quickAdvanceBracketMatch(m.getId(), "B"); dlg.close(); ctx.refreshChrome(); ctx.refreshPage(); ctx.toast(b.getName() + " advanced!", "success", true); });
            root.getChildren().add(new HBox(10, advA, advB));
        }

        Button close = new Button("Close"); close.getStyleClass().add("btn-ghost"); close.setOnAction(e -> dlg.close());
        Button live = new Button("Open Control Room"); live.getStyleClass().add("btn-primary");
        live.setVisible(a != null && b != null);
        live.setOnAction(e -> { dlg.close(); ctx.setSelectedLiveMatchId(m.getId()); ctx.navigateTo("live"); });
        HBox ftr = new HBox(10, close, live); ftr.setAlignment(Pos.CENTER_RIGHT);
        root.getChildren().add(ftr);

        Scene sc = new Scene(root);
        ThemeManager.applyTheme(sc, ctx.service().getSettings().getTheme());
        dlg.setScene(sc);
        dlg.showAndWait();
    }

    private static Team findTeam(WorkspaceSnapshot ws, String id) {
        if (id == null) return null;
        return ws.getTeams().stream().filter(t -> t.getId().equals(id)).findFirst().orElse(null);
    }
}
