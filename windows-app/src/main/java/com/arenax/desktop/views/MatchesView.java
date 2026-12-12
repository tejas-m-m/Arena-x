package com.arenax.desktop.views;

import com.arenax.core.model.*;
import com.arenax.desktop.*;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/** Fixtures & Matches view with List View, December 2026 Calendar Grid, and Smart Scheduler access. */
public final class MatchesView {
    private static String tourneyFilter = "All";
    private static String statusFilter = "All";
    private static String viewMode = "list";

    private MatchesView() {}

    public static Node build(DesktopContext ctx) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        ThemeManager.ThemePalette p = ctx.palette();
        VBox page = new VBox(16);

        Button smartBtn = new Button("✦ Smart Scheduler"); smartBtn.getStyleClass().add("btn-secondary");
        smartBtn.setDisable(!ctx.service().canEdit());
        smartBtn.setOnAction(e -> ctx.openSmartSchedulerModal());
        Button newBtn = new Button("+ Schedule Match"); newBtn.getStyleClass().add("btn-primary");
        newBtn.setDisable(!ctx.service().canEdit());
        newBtn.setOnAction(e -> ctx.openMatchModal());
        page.getChildren().add(UiHelper.pageHeader("Match Operations", "Fixtures & Matches", "Schedule fixtures with venue conflict checks or generate pairings automatically.", p, smartBtn, newBtn));

        ComboBox<Tournament> tBox = new ComboBox<>();
        Tournament allT = new Tournament("All", "All Tournaments", "", "", "", "", "", "", 0, "", false, "");
        tBox.getItems().add(allT);
        tBox.getItems().addAll(ws.getTournaments());
        tBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Tournament t) { return t == null ? "All Tournaments" : t.getName(); }
            @Override public Tournament fromString(String s) { return null; }
        });
        tBox.setValue(ws.getTournaments().stream().filter(t -> t.getId().equals(tourneyFilter)).findFirst().orElse(allT));

        ComboBox<String> stBox = new ComboBox<>();
        stBox.getItems().addAll("All", "Live", "Scheduled", "Completed");
        stBox.setValue(statusFilter);

        Button listBtn = new Button("List View"); listBtn.getStyleClass().add("list".equals(viewMode) ? "btn-primary" : "btn-secondary");
        Button calBtn = new Button("Calendar View"); calBtn.getStyleClass().add("calendar".equals(viewMode) ? "btn-primary" : "btn-secondary");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        page.getChildren().add(new HBox(10, tBox, stBox, sp, listBtn, calBtn));

        VBox host = new VBox();
        Runnable renderBody = () -> {
            host.getChildren().clear();
            List<MatchFixture> list = ws.getMatches().stream()
                .filter(m -> ("All".equals(tourneyFilter) || tourneyFilter.equals(m.getTournamentId())) && ("All".equals(statusFilter) || statusFilter.equals(m.getStatus())))
                .sorted(Comparator.comparing(m -> m.getDate() == null ? "" : m.getDate()))
                .toList();

            if ("list".equals(viewMode)) {
                TableView<MatchFixture> tv = new TableView<>(FXCollections.observableArrayList(list));
                tv.setPrefHeight(500);
                tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

                TableColumn<MatchFixture, String> cDate = new TableColumn<>("DATE & TIME");
                cDate.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDate() + " · " + d.getValue().getTime()));

                TableColumn<MatchFixture, String> cMatch = new TableColumn<>("MATCHUP");
                cMatch.setCellValueFactory(d -> {
                    MatchFixture m = d.getValue();
                    Team a = findTeam(ws, m.getTeamAId()), b = findTeam(ws, m.getTeamBId());
                    String mid = "Scheduled".equals(m.getStatus()) ? " vs " : (" " + m.getScoreA() + " – " + m.getScoreB() + " ");
                    return new SimpleStringProperty((a != null ? a.getName() : "TBD") + mid + (b != null ? b.getName() : "TBD"));
                });

                TableColumn<MatchFixture, String> cComp = new TableColumn<>("COMPETITION");
                cComp.setCellValueFactory(d -> {
                    Tournament t = ws.getTournaments().stream().filter(x -> x.getId().equals(d.getValue().getTournamentId())).findFirst().orElse(null);
                    return new SimpleStringProperty((t != null ? t.getName() : "—") + " · " + d.getValue().getRound());
                });

                TableColumn<MatchFixture, String> cVenue = new TableColumn<>("VENUE");
                cVenue.setCellValueFactory(d -> {
                    Venue v = ws.getVenues().stream().filter(x -> x.getId().equals(d.getValue().getVenueId())).findFirst().orElse(null);
                    return new SimpleStringProperty(v != null ? v.getName() : "TBD");
                });

                TableColumn<MatchFixture, String> cStat = new TableColumn<>("STATUS");
                cStat.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus()));
                cStat.setCellFactory(col -> new TableCell<>() {
                    @Override protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        setGraphic(empty || item == null ? null : UiHelper.statusBadge(item, p));
                    }
                });

                TableColumn<MatchFixture, Void> cCtrl = new TableColumn<>("CONTROL");
                cCtrl.setCellFactory(col -> new TableCell<>() {
                    @Override protected void updateItem(Void item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty) { setGraphic(null); return; }
                        MatchFixture m = getTableView().getItems().get(getIndex());
                        String txt = "Live".equals(m.getStatus()) ? "Control Room" : "Scheduled".equals(m.getStatus()) ? "Start / Score" : "Summary";
                        Button b = new Button(txt); b.getStyleClass().add("btn-secondary");
                        b.setOnAction(e -> { ctx.setSelectedLiveMatchId(m.getId()); ctx.navigateTo("live"); });
                        setGraphic(b);
                    }
                });
                tv.getColumns().addAll(cDate, cMatch, cComp, cVenue, cStat, cCtrl);
                host.getChildren().add(tv);
            } else {
                VBox calCard = UiHelper.card(p);
                calCard.getChildren().add(new Label("December 2026 Match Calendar  (Click any match chip to open Control Room)") {{ setStyle("-fx-font-size:15px; -fx-font-weight:800;"); }});
                GridPane cal = new GridPane();
                cal.setHgap(6); cal.setVgap(6);
                for (int i = 0; i < 7; i++) {
                    ColumnConstraints cc = new ColumnConstraints(); cc.setPercentWidth(100.0 / 7.0); cal.getColumnConstraints().add(cc);
                }
                String[] days = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
                for (int i = 0; i < 7; i++) {
                    Label dh = new Label(days[i]); dh.setStyle("-fx-font-size:11px; -fx-font-weight:700; -fx-text-fill:" + p.textMuted() + ";");
                    cal.add(dh, i, 0);
                }
                int firstDay = LocalDate.of(2026, 12, 1).getDayOfWeek().getValue() % 7;
                int cellIdx = firstDay;
                for (int d = 1; d <= 31; d++) {
                    String iso = String.format("2026-12-%02d", d);
                    VBox cell = new VBox(4);
                    cell.setMinHeight(86);
                    cell.setPadding(new Insets(6));
                    boolean today = d == 9;
                    cell.setStyle("-fx-background-color: " + (today ? p.accentSoft() : p.bgElevated()) + "; -fx-border-color: " + (today ? p.accent() : p.borderSubtle()) + "; -fx-border-radius: 8; -fx-background-radius: 8;");
                    Label dl = new Label(d + (today ? " · Today" : ""));
                    dl.setStyle("-fx-font-size: 11px; -fx-font-weight: 800; -fx-text-fill: " + (today ? p.accent() : p.textSecondary()) + ";");
                    cell.getChildren().add(dl);
                    for (MatchFixture m : list) {
                        if (iso.equals(m.getDate())) {
                            Team a = findTeam(ws, m.getTeamAId()), b = findTeam(ws, m.getTeamBId());
                            Button chip = new Button(("Live".equals(m.getStatus()) ? "● " : "") + (a != null ? a.getShortCode() : "TBD") + " v " + (b != null ? b.getShortCode() : "TBD"));
                            chip.setMaxWidth(Double.MAX_VALUE);
                            chip.setStyle("-fx-background-color: " + p.bgSurface() + "; -fx-border-color: " + p.borderSubtle() + "; -fx-font-size: 10.5px; -fx-padding: 3 6; -fx-cursor: hand;");
                            chip.setOnAction(e -> { ctx.setSelectedLiveMatchId(m.getId()); ctx.navigateTo("live"); });
                            cell.getChildren().add(chip);
                        }
                    }
                    cal.add(cell, cellIdx % 7, (cellIdx / 7) + 1);
                    cellIdx++;
                }
                calCard.getChildren().add(cal);
                host.getChildren().add(calCard);
            }
        };
        renderBody.run();
        tBox.setOnAction(e -> { tourneyFilter = tBox.getValue() != null ? tBox.getValue().getId() : "All"; renderBody.run(); });
        stBox.setOnAction(e -> { statusFilter = stBox.getValue(); renderBody.run(); });
        listBtn.setOnAction(e -> { viewMode = "list"; ctx.refreshPage(); });
        calBtn.setOnAction(e -> { viewMode = "calendar"; ctx.refreshPage(); });

        page.getChildren().add(host);
        return page;
    }

    private static Team findTeam(WorkspaceSnapshot ws, String id) {
        if (id == null) return null;
        return ws.getTeams().stream().filter(t -> t.getId().equals(id)).findFirst().orElse(null);
    }
}
