package com.arenax.desktop.views;

import com.arenax.core.model.*;
import com.arenax.desktop.*;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;

/** Leaderboards view with Top 3 Podium cards, sortable standings table, form pills, and CSV export. */
public final class LeaderboardsView {
    private static String selectedTournamentId = "t2";

    private LeaderboardsView() {}

    public static Node build(DesktopContext ctx) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        ThemeManager.ThemePalette p = ctx.palette();
        VBox page = new VBox(16);

        ComboBox<Tournament> tBox = new ComboBox<>();
        Tournament allT = new Tournament("All", "All Tournaments", "", "", "", "", "", "", 0, "", false, "");
        tBox.getItems().add(allT);
        tBox.getItems().addAll(ws.getTournaments());
        tBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Tournament t) { return t == null ? "All Tournaments" : t.getName(); }
            @Override public Tournament fromString(String s) { return null; }
        });
        tBox.setValue(ws.getTournaments().stream().filter(t -> t.getId().equals(selectedTournamentId)).findFirst().orElse(allT));
        tBox.setOnAction(e -> { selectedTournamentId = tBox.getValue() != null ? tBox.getValue().getId() : "All"; ctx.refreshPage(); });

        Button csvBtn = new Button("↓ Export CSV"); csvBtn.getStyleClass().add("btn-secondary");
        csvBtn.setOnAction(e -> ctx.exportStandingsCsv(selectedTournamentId));

        page.getChildren().add(UiHelper.pageHeader("Standings", "Leaderboards", "Live rankings derived from completed match results (Win = 3 pts, Draw = 1 pt).", p, tBox, csvBtn));

        List<StandingRow> rows = ctx.service().computeStandings(selectedTournamentId, "points", "desc");
        List<StandingRow> top3 = rows.stream().limit(3).toList();

        if (!top3.isEmpty()) {
            HBox podium = new HBox(14);
            for (int i = 0; i < top3.size(); i++) {
                StandingRow r = top3.get(i);
                HBox card = new HBox(12);
                card.getStyleClass().add("card");
                HBox.setHgrow(card, Priority.ALWAYS);
                card.setAlignment(Pos.CENTER_LEFT);
                if (i == 0) card.setStyle("-fx-background-color:" + p.accentSoft() + "; -fx-border-color:" + p.accent() + "; -fx-border-radius:14; -fx-background-radius:14; -fx-padding:16;");
                Label rk = new Label("#" + (i + 1));
                rk.setStyle("-fx-font-size:20px; -fx-font-weight:900; -fx-text-fill:" + (i == 0 ? p.accent() : p.textMuted()) + ";");
                VBox info = new VBox(2,
                    new Label(r.getTeam().getName()) {{ setStyle("-fx-font-size:14.5px; -fx-font-weight:800;"); }},
                    new Label(r.getWon() + "W · " + r.getDrawn() + "D · " + r.getLost() + "L") {{ setStyle("-fx-font-size:12px; -fx-text-fill:" + p.textSecondary() + ";"); }}
                );
                Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
                VBox pts = new VBox(0,
                    new Label(String.valueOf(r.getPoints())) {{ setStyle("-fx-font-size:22px; -fx-font-weight:900; -fx-text-fill:" + p.accent() + ";"); }},
                    new Label("PTS") {{ setStyle("-fx-font-size:10.5px; -fx-text-fill:" + p.textMuted() + ";"); }}
                );
                pts.setAlignment(Pos.CENTER_RIGHT);
                card.getChildren().addAll(rk, UiHelper.teamBadge(r.getTeam(), 36), info, sp, pts);
                podium.getChildren().add(card);
            }
            page.getChildren().add(podium);
        }

        page.getChildren().add(buildStandingsTable(ctx, selectedTournamentId));
        return page;
    }

    public static TableView<StandingRow> buildStandingsTable(DesktopContext ctx, String tournamentId) {
        ThemeManager.ThemePalette p = ctx.palette();
        List<StandingRow> rows = ctx.service().computeStandings(tournamentId, "points", "desc");
        TableView<StandingRow> tv = new TableView<>(FXCollections.observableArrayList(rows));
        tv.setPrefHeight(420);
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<StandingRow, String> cRank = new TableColumn<>("RANK");
        cRank.setCellValueFactory(d -> new SimpleStringProperty("#" + (tv.getItems().indexOf(d.getValue()) + 1)));

        TableColumn<StandingRow, String> cTeam = new TableColumn<>("TEAM");
        cTeam.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTeam().getName()));

        TableColumn<StandingRow, Number> cP = new TableColumn<>("P"); cP.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getPlayed()));
        TableColumn<StandingRow, Number> cW = new TableColumn<>("W"); cW.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getWon()));
        TableColumn<StandingRow, Number> cD = new TableColumn<>("D"); cD.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getDrawn()));
        TableColumn<StandingRow, Number> cL = new TableColumn<>("L"); cL.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getLost()));
        TableColumn<StandingRow, Number> cDiff = new TableColumn<>("DIFF"); cDiff.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getDiff()));
        TableColumn<StandingRow, Number> cPts = new TableColumn<>("PTS"); cPts.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getPoints()));
        cPts.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Number item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) setGraphic(null);
                else {
                    Label l = new Label(String.valueOf(item));
                    l.setStyle("-fx-font-weight:900; -fx-font-size:14px; -fx-text-fill:" + p.accent() + ";");
                    setGraphic(l);
                }
            }
        });

        TableColumn<StandingRow, String> cForm = new TableColumn<>("FORM");
        cForm.setCellValueFactory(d -> new SimpleStringProperty(String.join(" ", d.getValue().getForm())));

        tv.getColumns().addAll(cRank, cTeam, cP, cW, cD, cL, cDiff, cPts, cForm);
        return tv;
    }
}
