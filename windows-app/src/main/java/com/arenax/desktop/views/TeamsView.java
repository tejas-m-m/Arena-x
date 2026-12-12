package com.arenax.desktop.views;

import com.arenax.core.model.*;
import com.arenax.desktop.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;

/** Teams catalog view with club badges, W-L records, recent form pills, and Club Dossier drawer. */
public final class TeamsView {
    private static String sportFilter = "All";
    private static String tourneyFilter = "All";

    private TeamsView() {}

    public static Node build(DesktopContext ctx) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        ThemeManager.ThemePalette p = ctx.palette();
        VBox page = new VBox(16);

        Button addBtn = new Button("+ Register Team");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setDisable(!ctx.service().canEdit());
        addBtn.setOnAction(e -> ctx.openTeamModal(null));
        page.getChildren().add(UiHelper.pageHeader("Participants", "Teams", "Club rosters, captains, win-loss records, and recent match form.", p, addBtn));

        TextField search = new TextField(ctx.getTeamsQueryFilter());
        search.setPromptText("Search team or captain...");
        search.setMinWidth(220);

        ComboBox<String> sportBox = new ComboBox<>();
        sportBox.getItems().add("All");
        ws.getSports().forEach(s -> sportBox.getItems().add(s.getName()));
        sportBox.setValue(sportFilter);

        ComboBox<Tournament> tBox = new ComboBox<>();
        Tournament allT = new Tournament("All", "All Tournaments", "", "", "", "", "", "", 0, "", false, "");
        tBox.getItems().add(allT);
        tBox.getItems().addAll(ws.getTournaments());
        tBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Tournament t) { return t == null ? "All Tournaments" : t.getName(); }
            @Override public Tournament fromString(String s) { return null; }
        });
        tBox.setValue(ws.getTournaments().stream().filter(t -> t.getId().equals(tourneyFilter)).findFirst().orElse(allT));

        page.getChildren().add(new HBox(10, search, sportBox, tBox));

        List<StandingRow> allStandings = ctx.service().computeStandings("All", "points", "desc");
        FlowPane grid = new FlowPane(16, 16);

        Runnable renderCards = () -> {
            grid.getChildren().clear();
            String q = ctx.getTeamsQueryFilter().toLowerCase();
            List<Team> list = ws.getTeams().stream().filter(tm -> {
                boolean mq = q.isBlank() || tm.getName().toLowerCase().contains(q) || tm.getCaptain().toLowerCase().contains(q);
                boolean ms = "All".equals(sportFilter) || tm.getSport().equals(sportFilter);
                boolean mt = "All".equals(tourneyFilter) || tourneyFilter.equals(tm.getTournamentId());
                return mq && ms && mt;
            }).toList();

            for (Team tm : list) {
                long pCount = ws.getPlayers().stream().filter(pl -> tm.getId().equals(pl.getTeamId())).count();
                Tournament t = ws.getTournaments().stream().filter(x -> x.getId().equals(tm.getTournamentId())).findFirst().orElse(null);
                StandingRow st = allStandings.stream().filter(r -> r.getTeam().getId().equals(tm.getId())).findFirst().orElse(new StandingRow(tm));

                VBox card = UiHelper.card(p);
                card.setPrefWidth(340);

                HBox hdr = new HBox(12, UiHelper.teamBadge(tm, 48), new VBox(2,
                    new Label(tm.getName()) {{ setStyle("-fx-font-size: 16px; -fx-font-weight: 800;"); }},
                    new Label(tm.getSport() + " · Capt: " + tm.getCaptain()) {{ setStyle("-fx-font-size: 12px; -fx-text-fill: " + p.textSecondary() + ";"); }}
                ));
                hdr.setAlignment(Pos.CENTER_LEFT);

                HBox formBar = new HBox(8);
                formBar.setAlignment(Pos.CENTER_LEFT);
                formBar.setPadding(new Insets(9, 11, 9, 11));
                formBar.setStyle("-fx-background-color: " + p.bgElevated() + "; -fx-background-radius: 10;");
                Label rec = new Label(pCount + " players · " + st.getWon() + "W–" + st.getLost() + "L");
                rec.setStyle("-fx-font-weight: 700; -fx-font-size: 12px;");
                Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
                HBox pills = new HBox(4);
                if (st.getForm().isEmpty()) {
                    pills.getChildren().add(new Label("No form") {{ setStyle("-fx-font-size:11px; -fx-text-fill:" + p.textMuted() + ";"); }});
                } else {
                    for (String f : st.getForm()) {
                        Label pill = new Label(f);
                        String bg = "W".equals(f) ? p.successSoft() : "L".equals(f) ? p.dangerSoft() : p.bgHover();
                        String fg = "W".equals(f) ? p.success() : "L".equals(f) ? p.danger() : p.textSecondary();
                        pill.setStyle("-fx-background-color: " + bg + "; -fx-text-fill: " + fg + "; -fx-font-weight: 800; -fx-font-size: 11px; -fx-padding: 2 6; -fx-background-radius: 5;");
                        pills.getChildren().add(pill);
                    }
                }
                formBar.getChildren().addAll(rec, sp, pills);

                Label tourLbl = new Label("🏆 " + (t != null ? t.getName() : "Unassigned"));
                tourLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: " + p.textSecondary() + ";");

                Button dossierBtn = new Button("Club Dossier"); dossierBtn.getStyleClass().add("btn-secondary");
                dossierBtn.setOnAction(e -> ctx.openTeamDossier(tm.getId()));
                Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
                Button editBtn = new Button("Edit"); editBtn.getStyleClass().add("btn-ghost"); editBtn.setDisable(!ctx.service().canEdit());
                editBtn.setOnAction(e -> ctx.openTeamModal(tm.getId()));
                Button delBtn = new Button("Remove"); delBtn.getStyleClass().add("btn-danger"); delBtn.setDisable(!ctx.service().canEdit());
                delBtn.setOnAction(e -> {
                    if (UiHelper.confirm(ctx.stage(), "Remove Team?", "Remove \"" + tm.getName() + "\"? Players will become unassigned.")) {
                        try {
                            ctx.service().deleteTeam(tm.getId());
                            ctx.refreshChrome(); ctx.refreshPage();
                            ctx.toast("Removed \"" + tm.getName() + "\".", "info", true);
                        } catch (RuntimeException ex) { UiHelper.errorDialog(ctx.stage(), "Cannot Remove Team", ex.getMessage()); }
                    }
                });

                card.getChildren().addAll(hdr, formBar, tourLbl, new HBox(6, dossierBtn, sp2, editBtn, delBtn));
                grid.getChildren().add(card);
            }
        };
        renderCards.run();
        search.textProperty().addListener((o, ov, nv) -> { ctx.setTeamsQueryFilter(nv); renderCards.run(); });
        sportBox.setOnAction(e -> { sportFilter = sportBox.getValue(); renderCards.run(); });
        tBox.setOnAction(e -> { tourneyFilter = tBox.getValue() != null ? tBox.getValue().getId() : "All"; renderCards.run(); });

        page.getChildren().add(grid);
        return page;
    }
}
