package com.arenax.desktop.views;

import com.arenax.core.model.*;
import com.arenax.desktop.*;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;

/** Players roster view supporting Table / Profile Cards toggle and 1-click verification. */
public final class PlayersView {
    private static String query = "";
    private static String teamFilter = "All";
    private static String viewMode = "table";

    private PlayersView() {}

    public static Node build(DesktopContext ctx) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        ThemeManager.ThemePalette p = ctx.palette();
        VBox page = new VBox(16);

        Button addBtn = new Button("+ Add Player");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setDisable(!ctx.service().canEdit());
        addBtn.setOnAction(e -> ctx.openPlayerModal(null));
        page.getChildren().add(UiHelper.pageHeader("Athletes", "Players", "Athlete profiles, jersey assignments, and 1-click verification.", p, addBtn));

        TextField search = new TextField(query);
        search.setPromptText("Search player or role...");
        search.setMinWidth(210);

        ComboBox<Team> teamBox = new ComboBox<>();
        Team allTm = new Team("All", "All Teams", "", "#475569", "", "", "");
        teamBox.getItems().add(allTm);
        teamBox.getItems().addAll(ws.getTeams());
        teamBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Team t) { return t == null ? "All Teams" : t.getName(); }
            @Override public Team fromString(String s) { return null; }
        });
        teamBox.setValue(ws.getTeams().stream().filter(t -> t.getId().equals(teamFilter)).findFirst().orElse(allTm));

        ComboBox<String> stBox = new ComboBox<>();
        stBox.getItems().addAll("All", "Verified", "Pending");
        stBox.setValue(ctx.getPlayerStatusFilter());

        Button tblBtn = new Button("Table"); tblBtn.getStyleClass().add("table".equals(viewMode) ? "btn-primary" : "btn-secondary");
        Button cardBtn = new Button("Profile Cards"); cardBtn.getStyleClass().add("cards".equals(viewMode) ? "btn-primary" : "btn-secondary");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        page.getChildren().add(new HBox(10, search, teamBox, stBox, sp, tblBtn, cardBtn));

        VBox host = new VBox();
        Runnable renderBody = () -> {
            host.getChildren().clear();
            String statusFilter = ctx.getPlayerStatusFilter();
            List<Player> list = ws.getPlayers().stream().filter(pl -> {
                boolean q = query.isBlank() || pl.getName().toLowerCase().contains(query.toLowerCase()) || pl.getPosition().toLowerCase().contains(query.toLowerCase());
                boolean t = "All".equals(teamFilter) || teamFilter.equals(pl.getTeamId());
                boolean s = "All".equals(statusFilter) || statusFilter.equals(pl.getStatus());
                return q && t && s;
            }).toList();

            if ("table".equals(viewMode)) {
                TableView<Player> tv = new TableView<>(FXCollections.observableArrayList(list));
                tv.setPrefHeight(480);
                tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

                TableColumn<Player, String> cName = new TableColumn<>("ATHLETE");
                cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getName()));
                cName.setCellFactory(col -> new TableCell<>() {
                    @Override protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty || item == null) { setGraphic(null); }
                        else {
                            Player pl = getTableView().getItems().get(getIndex());
                            Hyperlink link = new Hyperlink(item);
                            link.setStyle("-fx-font-weight: 700; -fx-text-fill: " + p.textPrimary() + ";");
                            link.setOnAction(e -> ctx.openAthleteDrawer(pl.getId()));
                            setGraphic(link);
                        }
                    }
                });

                TableColumn<Player, String> cTeam = new TableColumn<>("TEAM");
                cTeam.setCellValueFactory(d -> {
                    Team tm = ws.getTeams().stream().filter(x -> x.getId().equals(d.getValue().getTeamId())).findFirst().orElse(null);
                    return new SimpleStringProperty(tm != null ? tm.getName() : "Unassigned");
                });

                TableColumn<Player, String> cPos = new TableColumn<>("SPORT & POSITION");
                cPos.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getSport() + " · " + d.getValue().getPosition()));

                TableColumn<Player, String> cJer = new TableColumn<>("JERSEY");
                cJer.setCellValueFactory(d -> new SimpleStringProperty("#" + (d.getValue().getJersey().isEmpty() ? "—" : d.getValue().getJersey())));

                TableColumn<Player, String> cStat = new TableColumn<>("STATUS");
                cStat.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus()));
                cStat.setCellFactory(col -> new TableCell<>() {
                    @Override protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        setGraphic(empty || item == null ? null : UiHelper.statusBadge(item, p));
                    }
                });

                TableColumn<Player, Void> cAct = new TableColumn<>("ACTIONS");
                cAct.setCellFactory(col -> new TableCell<>() {
                    @Override protected void updateItem(Void item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty) { setGraphic(null); return; }
                        Player pl = getTableView().getItems().get(getIndex());
                        HBox box = new HBox(6); box.setAlignment(Pos.CENTER_RIGHT);
                        if ("Pending".equals(pl.getStatus())) {
                            Button vb = new Button("Verify"); vb.getStyleClass().add("btn-secondary"); vb.setDisable(!ctx.service().canEdit());
                            vb.setOnAction(e -> { ctx.service().verifyPlayer(pl.getId()); ctx.refreshChrome(); ctx.refreshPage(); ctx.toast(pl.getName() + " verified!", "success", false); });
                            box.getChildren().add(vb);
                        }
                        Button eb = new Button("Edit"); eb.getStyleClass().add("btn-ghost"); eb.setDisable(!ctx.service().canEdit());
                        eb.setOnAction(e -> ctx.openPlayerModal(pl.getId()));
                        Button db = new Button("Del"); db.getStyleClass().add("btn-danger"); db.setDisable(!ctx.service().canEdit());
                        db.setOnAction(e -> {
                            if (UiHelper.confirm(ctx.stage(), "Remove Player?", "Remove \"" + pl.getName() + "\"?")) {
                                ctx.service().deletePlayer(pl.getId()); ctx.refreshChrome(); ctx.refreshPage();
                                ctx.toast("Removed \"" + pl.getName() + "\".", "info", true);
                            }
                        });
                        box.getChildren().addAll(eb, db);
                        setGraphic(box);
                    }
                });

                tv.getColumns().addAll(cName, cTeam, cPos, cJer, cStat, cAct);
                host.getChildren().add(tv);
            } else {
                FlowPane cards = new FlowPane(16, 16);
                for (Player pl : list) {
                    Team tm = ws.getTeams().stream().filter(x -> x.getId().equals(pl.getTeamId())).findFirst().orElse(null);
                    VBox c = UiHelper.card(p); c.setPrefWidth(320);
                    HBox top = new HBox(10,
                        new VBox(2, new Label(pl.getName()) {{ setStyle("-fx-font-size:15px; -fx-font-weight:800;"); }}, new Label(pl.getSport() + " · " + pl.getPosition()) {{ setStyle("-fx-font-size:12px; -fx-text-fill:" + p.textSecondary() + ";"); }}),
                        new Region(),
                        new Label("#" + (pl.getJersey().isEmpty() ? "—" : pl.getJersey())) {{ setStyle("-fx-font-size:18px; -fx-font-weight:900; -fx-text-fill:" + p.textMuted() + ";"); }}
                    );
                    HBox.setHgrow(top.getChildren().get(1), Priority.ALWAYS);
                    HBox mid = new HBox(new Label(tm != null ? tm.getName() : "Unassigned"), new Region(), UiHelper.statusBadge(pl.getStatus(), p));
                    HBox.setHgrow(mid.getChildren().get(1), Priority.ALWAYS);

                    HBox ftr = new HBox(6);
                    if ("Pending".equals(pl.getStatus())) {
                        Button vb = new Button("Approve Profile"); vb.getStyleClass().add("btn-primary"); vb.setDisable(!ctx.service().canEdit());
                        vb.setOnAction(e -> { ctx.service().verifyPlayer(pl.getId()); ctx.refreshChrome(); ctx.refreshPage(); ctx.toast(pl.getName() + " verified!", "success", false); });
                        ftr.getChildren().add(vb);
                    }
                    Region r = new Region(); HBox.setHgrow(r, Priority.ALWAYS);
                    Button eb = new Button("Edit"); eb.getStyleClass().add("btn-ghost"); eb.setDisable(!ctx.service().canEdit());
                    eb.setOnAction(e -> ctx.openPlayerModal(pl.getId()));
                    ftr.getChildren().addAll(r, eb);
                    c.getChildren().addAll(top, mid, ftr);
                    cards.getChildren().add(c);
                }
                host.getChildren().add(cards);
            }
        };
        renderBody.run();
        search.textProperty().addListener((o, ov, nv) -> { query = nv; renderBody.run(); });
        teamBox.setOnAction(e -> { teamFilter = teamBox.getValue() != null ? teamBox.getValue().getId() : "All"; renderBody.run(); });
        stBox.setOnAction(e -> { ctx.setPlayerStatusFilter(stBox.getValue()); renderBody.run(); });
        tblBtn.setOnAction(e -> { viewMode = "table"; ctx.refreshPage(); });
        cardBtn.setOnAction(e -> { viewMode = "cards"; ctx.refreshPage(); });

        page.getChildren().add(host);
        return page;
    }
}
