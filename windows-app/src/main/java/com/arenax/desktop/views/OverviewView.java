package com.arenax.desktop.views;

import com.arenax.core.model.*;
import com.arenax.desktop.*;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;

import java.io.InputStream;
import java.util.*;

/** Command Center (Overview) matching ARENA X's Widescreen Stage + Metric Ribbon + Analytics. */
public final class OverviewView {
    private OverviewView() {}

    public static Node build(DesktopContext ctx) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        ThemeManager.ThemePalette p = ctx.palette();
        VBox page = new VBox(18);

        long activeT = ws.getTournaments().stream().filter(t -> "Active".equals(t.getStatus())).count();
        long liveCount = ws.getMatches().stream().filter(m -> "Live".equals(m.getStatus())).count();
        long upcomingCount = ws.getMatches().stream().filter(m -> "Scheduled".equals(m.getStatus())).count();
        long pendingPlayers = ws.getPlayers().stream().filter(pl -> "Pending".equals(pl.getStatus())).count();
        long maintVenues = ws.getVenues().stream().filter(v -> "Maintenance".equals(v.getStatus())).count();
        long availVenues = ws.getVenues().stream().filter(v -> "Available".equals(v.getStatus())).count();

        String firstName = ws.getMeta().getUserName() == null ? "Organizer" : ws.getMeta().getUserName().split("\\s+")[0];
        Button liveBtn = new Button("● Control Room (" + liveCount + ")");
        liveBtn.getStyleClass().add("btn-secondary");
        liveBtn.setVisible(liveCount > 0);
        liveBtn.setManaged(liveCount > 0);
        liveBtn.setOnAction(e -> ctx.navigateTo("live"));

        Button newTBtn = new Button("+ Create Tournament");
        newTBtn.getStyleClass().add("btn-primary");
        newTBtn.setDisable(!ctx.service().canEdit());
        newTBtn.setOnAction(e -> ctx.openTournamentWizard(null));

        page.getChildren().add(UiHelper.pageHeader(ws.getMeta().getOrgName() + " · Command Center", "Good afternoon, " + firstName, null, p, liveBtn, newTBtn));

        // Quick Start bar
        if (!ws.getMeta().isHideQuickStart()) {
            HBox qs = new HBox(12);
            qs.setAlignment(Pos.CENTER_LEFT);
            qs.setPadding(new Insets(10, 14, 10, 14));
            qs.setStyle("-fx-background-color: " + p.accentSoft() + "; -fx-border-color: " + p.accent() + "; -fx-border-radius: 12; -fx-background-radius: 12;");
            Label qLbl = new Label("QUICK START");
            qLbl.setStyle("-fx-font-size: 11px; -fx-font-weight: 800; -fx-text-fill: " + p.accent() + ";");
            Button s1 = new Button("1. Create Tournament →"); s1.getStyleClass().add("btn-ghost"); s1.setOnAction(e -> ctx.openTournamentWizard(null));
            Button s2 = new Button("2. Register Teams →"); s2.getStyleClass().add("btn-ghost"); s2.setOnAction(e -> ctx.navigateTo("teams"));
            Button s3 = new Button("3. Score Live"); s3.getStyleClass().add("btn-ghost"); s3.setOnAction(e -> ctx.navigateTo("live"));
            Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
            Button dis = new Button("Dismiss"); dis.getStyleClass().add("btn-ghost");
            dis.setOnAction(e -> { ctx.service().setHideQuickStart(true); ctx.refreshPage(); });
            qs.getChildren().addAll(qLbl, s1, s2, s3, sp, dis);
            page.getChildren().add(qs);
        }

        // Smart Operational Next-Steps strip
        FlowPane opsStrip = new FlowPane(10, 8);
        if (liveCount > 0) opsStrip.getChildren().add(opsPill("● " + liveCount + " live match(es) in play", p.danger(), p, () -> ctx.navigateTo("live")));
        if (pendingPlayers > 0) opsStrip.getChildren().add(opsPill("▲ " + pendingPlayers + " player profile(s) pending review", p.warning(), p, () -> { ctx.setPlayerStatusFilter("Pending"); ctx.navigateTo("players"); }));
        if (maintVenues > 0) opsStrip.getChildren().add(opsPill("⚙ " + maintVenues + " venue under maintenance", p.info(), p, () -> ctx.navigateTo("venues")));
        opsStrip.getChildren().add(opsPill("✦ Smart Schedule Assistant", p.accent(), p, ctx::openSmartSchedulerModal));
        page.getChildren().add(opsStrip);

        // Featured Championship Widescreen Stage + Match-Day Slab
        Tournament featured = ws.getTournaments().stream().filter(Tournament::isFeatured).findFirst()
            .orElse(ws.getTournaments().isEmpty() ? null : ws.getTournaments().get(0));
        if (featured != null) {
            StackPane stage = new StackPane();
            stage.setMinHeight(270);
            stage.setStyle("-fx-background-color: #07090D; -fx-background-radius: 18; -fx-border-radius: 18; -fx-border-color: " + p.borderDefault() + ";");

            try (InputStream imgIn = OverviewView.class.getResourceAsStream("/assets/stadium_hero.jpg")) {
                if (imgIn != null) {
                    ImageView bgImg = new ImageView(new Image(imgIn));
                    bgImg.setManaged(false);
                    bgImg.setPreserveRatio(false);
                    bgImg.fitWidthProperty().bind(stage.widthProperty());
                    bgImg.fitHeightProperty().bind(stage.heightProperty());
                    bgImg.setOpacity(0.45);
                    javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle();
                    clip.widthProperty().bind(stage.widthProperty());
                    clip.heightProperty().bind(stage.heightProperty());
                    clip.setArcWidth(36); clip.setArcHeight(36);
                    bgImg.setClip(clip);
                    stage.getChildren().add(bgImg);
                }
            } catch (Exception ignored) {}

            Region scrim = new Region();
            scrim.setStyle("-fx-background-color: linear-gradient(to right, rgba(7,8,10,0.88), rgba(7,8,10,0.52)); -fx-background-radius: 18;");
            stage.getChildren().add(scrim);

            HBox content = new HBox(24);
            content.setPadding(new Insets(26));
            content.setAlignment(Pos.BOTTOM_LEFT);

            long featTeams = ws.getTeams().stream().filter(tm -> featured.getId().equals(tm.getTournamentId())).count();
            double featPct = Math.min(1.0, featTeams / (double) Math.max(1, featured.getMaxTeams()));

            VBox leftHero = new VBox(12);
            leftHero.setMinWidth(0);
            HBox.setHgrow(leftHero, Priority.ALWAYS);
            HBox badges = new HBox(8,
                new Label("✦ FEATURED · " + featured.getSport().toUpperCase()) {{
                    setStyle("-fx-background-color: rgba(255,255,255,0.14); -fx-text-fill: #FFF; -fx-padding: 4 10; -fx-background-radius: 999; -fx-font-size: 11px; -fx-font-weight: 700;");
                }},
                UiHelper.statusBadge(featured.getStatus(), p),
                new Label(featured.getStartDate() + " – " + featured.getEndDate()) {{ setStyle("-fx-text-fill: rgba(255,255,255,0.75); -fx-font-size: 12px;"); }}
            );
            badges.setAlignment(Pos.CENTER_LEFT);
            Label hTitle = new Label(featured.getName());
            hTitle.setStyle("-fx-font-size: 30px; -fx-font-weight: 900; -fx-text-fill: #FFFFFF;");
            Label hDesc = new Label(featured.getDescription());
            hDesc.setWrapText(true);
            hDesc.setStyle("-fx-text-fill: rgba(245,246,248,0.82); -fx-font-size: 13px;");
            Button brBtn = new Button("Explore Knockout Tree"); brBtn.getStyleClass().add("btn-primary");
            brBtn.setOnAction(e -> { ctx.setSelectedBracketTournamentId(featured.getId()); ctx.navigateTo("brackets"); });
            Button wsBtn = new Button("Open Workspace"); wsBtn.getStyleClass().add("btn-secondary");
            wsBtn.setOnAction(e -> ctx.openTournamentWorkspace(featured.getId()));
            VBox capBox = new VBox(4,
                new Label("Roster Capacity: " + featTeams + "/" + featured.getMaxTeams()) {{ setStyle("-fx-text-fill: rgba(255,255,255,0.85); -fx-font-size: 11.5px; -fx-font-weight: 700;"); }},
                UiHelper.progressBar(featPct, p)
            );
            capBox.setMinWidth(150);
            HBox heroBtns = new HBox(10, brBtn, wsBtn, capBox);
            heroBtns.setAlignment(Pos.CENTER_LEFT);
            leftHero.getChildren().addAll(badges, hTitle, hDesc, heroBtns);

            // Floating Live / Match-Day Slab
            VBox slab = new VBox(8);
            slab.setMinWidth(285);
            slab.setMaxWidth(310);
            slab.setPadding(new Insets(14));
            slab.setStyle("-fx-background-color: rgba(10,12,17,0.84); -fx-border-color: rgba(255,255,255,0.16); -fx-border-radius: 14; -fx-background-radius: 14;");
            HBox slabHdr = new HBox(new Label("ON-AIR · MATCH-DAY FEED") {{ setStyle("-fx-font-size: 10.5px; -fx-font-weight: 800; -fx-text-fill: rgba(255,255,255,0.72);"); }}, new Region());
            HBox.setHgrow(slabHdr.getChildren().get(1), Priority.ALWAYS);
            Button allM = new Button("All →"); allM.getStyleClass().add("btn-ghost");
            allM.setStyle("-fx-text-fill: rgba(255,255,255,0.85); -fx-padding: 2 6;");
            allM.setOnAction(e -> ctx.navigateTo("matches"));
            slabHdr.getChildren().add(allM);
            slab.getChildren().add(slabHdr);

            List<MatchFixture> feed = ws.getMatches().stream()
                .filter(m -> "Live".equals(m.getStatus()) || "Scheduled".equals(m.getStatus()))
                .sorted(Comparator.comparing((MatchFixture m) -> "Live".equals(m.getStatus()) ? 0 : 1).thenComparing(m -> m.getDate() == null ? "" : m.getDate()))
                .limit(3).toList();
            for (MatchFixture m : feed) {
                Team a = findTeam(ws, m.getTeamAId()), b = findTeam(ws, m.getTeamBId());
                HBox mRow = new HBox(8);
                mRow.setAlignment(Pos.CENTER_LEFT);
                mRow.setPadding(new Insets(8, 10, 8, 10));
                mRow.setStyle("-fx-background-color: rgba(255,255,255,0.06); -fx-background-radius: 10; -fx-cursor: hand;");
                Label vs = new Label((a != null ? a.getShortCode() : "TBD") + " vs " + (b != null ? b.getShortCode() : "TBD"));
                vs.setStyle("-fx-text-fill: #FFFFFF; -fx-font-weight: 700; -fx-font-size: 12.5px;");
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                String scoreTxt = "Scheduled".equals(m.getStatus()) ? m.getTime() : (m.getScoreA() + "–" + m.getScoreB());
                Label sc = new Label(scoreTxt);
                sc.setStyle("-fx-font-weight: 800; -fx-text-fill: " + ("Live".equals(m.getStatus()) ? p.accent() : "#CBD5E1") + ";");
                mRow.getChildren().addAll(UiHelper.teamBadge(a, 24), vs, sp2, sc, UiHelper.statusBadge(m.getStatus(), p));
                mRow.setOnMouseClicked(e -> { ctx.setSelectedLiveMatchId(m.getId()); ctx.navigateTo("live"); });
                slab.getChildren().add(mRow);
            }

            content.getChildren().addAll(leftHero, slab);
            stage.getChildren().add(content);
            page.getChildren().add(stage);
        }

        // 6-Cell Editorial Metric Ribbon
        GridPane ribbon = new GridPane();
        ribbon.setStyle("-fx-background-color: " + p.bgSurface() + "; -fx-border-color: " + p.borderDefault() + "; -fx-border-radius: 14; -fx-background-radius: 14;");
        String[][] metrics = {
            {"01 · TOURNAMENTS", String.valueOf(ws.getTournaments().size()), activeT + " currently active", "tournaments"},
            {"02 · CLUBS", String.valueOf(ws.getTeams().size()), "Across " + ws.getSports().size() + " sports", "teams"},
            {"03 · ATHLETES", String.valueOf(ws.getPlayers().size()), (ws.getPlayers().size() - pendingPlayers) + " verified", "players"},
            {"04 · FIXTURES", String.valueOf(upcomingCount), "Scheduled ahead", "matches"},
            {"05 · LIVE FEED", String.valueOf(liveCount), "Active scoreboards", "live"},
            {"06 · VENUES", String.valueOf(ws.getVenues().size()), availVenues + " available", "venues"}
        };
        for (int i = 0; i < metrics.length; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / 6.0);
            ribbon.getColumnConstraints().add(cc);
            String target = metrics[i][3];
            VBox cell = new VBox(4);
            cell.setPadding(new Insets(14, 16, 14, 16));
            cell.setStyle("-fx-cursor: hand;" + (i < 5 ? "-fx-border-color: transparent " + p.borderSubtle() + " transparent transparent;" : ""));
            Label l1 = new Label(metrics[i][0]); l1.setStyle("-fx-font-size: 10.5px; -fx-font-weight: 700; -fx-text-fill: " + p.textMuted() + ";");
            Label l2 = new Label(metrics[i][1]); l2.setStyle("-fx-font-size: 28px; -fx-font-weight: 900; -fx-text-fill: " + ("live".equals(target) && liveCount > 0 ? p.danger() : p.textPrimary()) + ";");
            Label l3 = new Label(metrics[i][2]); l3.setStyle("-fx-font-size: 11.5px; -fx-text-fill: " + p.textSecondary() + ";");
            cell.getChildren().addAll(l1, l2, l3);
            cell.setOnMouseClicked(e -> ctx.navigateTo(target));
            ribbon.add(cell, i, 0);
        }
        page.getChildren().add(ribbon);

        // Analytics Row: PieChart + BarChart + Activity Timeline
        HBox bottom = new HBox(16);
        VBox c1 = UiHelper.card(p); HBox.setHgrow(c1, Priority.ALWAYS); c1.setPrefWidth(320);
        c1.getChildren().add(new Label("Teams by Sport") {{ setStyle("-fx-font-size: 15px; -fx-font-weight: 800;"); }});
        Map<String, Integer> sportCounts = new LinkedHashMap<>();
        for (Team tm : ws.getTeams()) sportCounts.merge(tm.getSport(), 1, Integer::sum);
        PieChart pie = new PieChart(FXCollections.observableArrayList(
            sportCounts.entrySet().stream().map(e -> new PieChart.Data(e.getKey() + " (" + e.getValue() + ")", e.getValue())).toList()
        ));
        pie.setLabelsVisible(false);
        pie.setPrefHeight(220);
        c1.getChildren().add(pie);

        VBox c2 = UiHelper.card(p); HBox.setHgrow(c2, Priority.ALWAYS); c2.setPrefWidth(340);
        c2.getChildren().add(new Label("Tournament Completion") {{ setStyle("-fx-font-size: 15px; -fx-font-weight: 800;"); }});
        CategoryAxis xAxis = new CategoryAxis(); NumberAxis yAxis = new NumberAxis();
        BarChart<String, Number> bar = new BarChart<>(xAxis, yAxis);
        bar.setPrefHeight(220);
        XYChart.Series<String, Number> sDone = new XYChart.Series<>(); sDone.setName("Done");
        XYChart.Series<String, Number> sOpen = new XYChart.Series<>(); sOpen.setName("Open");
        for (Tournament t : ws.getTournaments()) {
            String shortName = t.getName().length() > 13 ? t.getName().substring(0, 13) + "…" : t.getName();
            long d = ws.getMatches().stream().filter(m -> t.getId().equals(m.getTournamentId()) && "Completed".equals(m.getStatus())).count();
            long o = ws.getMatches().stream().filter(m -> t.getId().equals(m.getTournamentId()) && !"Completed".equals(m.getStatus())).count();
            sDone.getData().add(new XYChart.Data<>(shortName, d));
            sOpen.getData().add(new XYChart.Data<>(shortName, o));
        }
        bar.getData().addAll(sDone, sOpen);
        c2.getChildren().add(bar);

        VBox c3 = UiHelper.card(p); HBox.setHgrow(c3, Priority.ALWAYS); c3.setPrefWidth(320);
        c3.getChildren().add(new Label("Activity Timeline") {{ setStyle("-fx-font-size: 15px; -fx-font-weight: 800;"); }});
        VBox actList = new VBox(10);
        for (ActivityLog a : ws.getActivity().stream().limit(5).toList()) {
            String dotCol = "live".equals(a.getType()) ? p.danger() : "result".equals(a.getType()) ? p.success() : p.accent();
            HBox row = new HBox(10, UiHelper.dot(dotCol, 3.5), new VBox(2,
                new Label(a.getText()) {{ setWrapText(true); setStyle("-fx-font-size: 12.5px;"); }},
                new Label(a.getTime()) {{ setStyle("-fx-font-size: 11px; -fx-text-fill: " + p.textMuted() + ";"); }}
            ));
            row.setAlignment(Pos.TOP_LEFT);
            actList.getChildren().add(row);
        }
        c3.getChildren().add(actList);

        bottom.getChildren().addAll(c1, c2, c3);
        page.getChildren().add(bottom);
        return page;
    }

    private static Button opsPill(String text, String accentCol, ThemeManager.ThemePalette p, Runnable action) {
        Button b = new Button(text + "  →");
        b.setStyle("-fx-background-color: " + p.bgSurface() + "; -fx-border-color: " + p.borderSubtle() + "; -fx-text-fill: " + accentCol + "; -fx-font-weight: 700; -fx-font-size: 12px; -fx-padding: 7 13; -fx-background-radius: 999; -fx-border-radius: 999; -fx-cursor: hand;");
        b.setOnAction(e -> action.run());
        return b;
    }

    private static Team findTeam(WorkspaceSnapshot ws, String id) {
        if (id == null) return null;
        return ws.getTeams().stream().filter(t -> t.getId().equals(id)).findFirst().orElse(null);
    }
}
