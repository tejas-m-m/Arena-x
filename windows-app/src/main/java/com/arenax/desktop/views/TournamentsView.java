package com.arenax.desktop.views;

import com.arenax.core.model.*;
import com.arenax.desktop.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;

/** Tournaments catalog view with search/sport/status filters, cards, workspace, wizard, and delete. */
public final class TournamentsView {
    private static String query = "";
    private static String sportFilter = "All";
    private static String statusFilter = "All";

    private TournamentsView() {}

    public static Node build(DesktopContext ctx) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        ThemeManager.ThemePalette p = ctx.palette();
        VBox page = new VBox(16);

        Button newBtn = new Button("+ New Tournament");
        newBtn.getStyleClass().add("btn-primary");
        newBtn.setDisable(!ctx.service().canEdit());
        newBtn.setOnAction(e -> ctx.openTournamentWizard(null));
        page.getChildren().add(UiHelper.pageHeader("Competitions", "Tournaments", "Open any tournament workspace to inspect readiness, teams, fixtures, and standings.", p, newBtn));

        TextField search = new TextField(query);
        search.setPromptText("Filter by name or sport...");
        search.setMinWidth(220);
        ComboBox<String> sportBox = new ComboBox<>();
        sportBox.getItems().add("All");
        ws.getSports().forEach(s -> sportBox.getItems().add(s.getName()));
        sportBox.setValue(sportFilter);
        ComboBox<String> statusBox = new ComboBox<>();
        statusBox.getItems().addAll("All", "Active", "Registration Open", "Upcoming", "Completed");
        statusBox.setValue(statusFilter);

        HBox filterBar = new HBox(10, search, sportBox, statusBox);
        page.getChildren().add(filterBar);

        FlowPane grid = new FlowPane(16, 16);
        Runnable renderCards = () -> {
            grid.getChildren().clear();
            List<Tournament> list = ws.getTournaments().stream().filter(t -> {
                boolean q = query.isBlank() || t.getName().toLowerCase().contains(query.toLowerCase()) || t.getSport().toLowerCase().contains(query.toLowerCase());
                boolean s = "All".equals(sportFilter) || t.getSport().equals(sportFilter);
                boolean st = "All".equals(statusFilter) || t.getStatus().equals(statusFilter);
                return q && s && st;
            }).toList();

            if (list.isEmpty()) {
                VBox empty = UiHelper.card(p);
                empty.setAlignment(Pos.CENTER);
                empty.setPrefWidth(680);
                empty.getChildren().addAll(new Label("No tournaments match your filter.") {{ setStyle("-fx-font-weight:700;"); }});
                grid.getChildren().add(empty);
                return;
            }

            for (Tournament t : list) {
                long tTeams = ws.getTeams().stream().filter(tm -> t.getId().equals(tm.getTournamentId())).count();
                int pct = (int) Math.min(100, Math.round((tTeams * 100.0) / Math.max(1, t.getMaxTeams())));
                Venue venue = ws.getVenues().stream().filter(v -> v.getId().equals(t.getVenueId())).findFirst().orElse(null);

                VBox card = UiHelper.card(p);
                card.setPrefWidth(360);
                HBox top = new HBox(10);
                VBox tInfo = new VBox(2,
                    new Label(t.getSport().toUpperCase() + " · " + t.getFormat()) {{ setStyle("-fx-font-size: 11px; -fx-font-weight: 800; -fx-text-fill: " + p.accent() + ";"); }},
                    new Label(t.getName()) {{ setStyle("-fx-font-size: 16.5px; -fx-font-weight: 800;"); setWrapText(true); }}
                );
                HBox.setHgrow(tInfo, Priority.ALWAYS);
                top.getChildren().addAll(tInfo, UiHelper.statusBadge(t.getStatus(), p));

                Label desc = new Label(t.getDescription() == null || t.getDescription().isBlank() ? "End-to-end tournament managed on Arena X." : t.getDescription());
                desc.setWrapText(true);
                desc.setStyle("-fx-font-size: 12.5px; -fx-text-fill: " + p.textSecondary() + ";");

                VBox capBox = new VBox(5,
                    new HBox(new Label("Team Capacity") {{ setStyle("-fx-font-size:12px; -fx-text-fill:" + p.textSecondary() + ";"); }}, new Region(), new Label(tTeams + " / " + t.getMaxTeams() + " (" + pct + "%)") {{ setStyle("-fx-font-size:12px; -fx-font-weight:700;"); }}) {{
                        HBox.setHgrow(getChildren().get(1), Priority.ALWAYS);
                    }},
                    UiHelper.progressBar(pct / 100.0, p)
                );

                HBox meta = new HBox(12,
                    new VBox(2, new Label("Schedule") {{ setStyle("-fx-font-size:11px; -fx-font-weight:700;"); }}, new Label(t.getStartDate() + " – " + t.getEndDate()) {{ setStyle("-fx-font-size:11.5px; -fx-text-fill:" + p.textSecondary() + ";"); }}),
                    new VBox(2, new Label("Venue") {{ setStyle("-fx-font-size:11px; -fx-font-weight:700;"); }}, new Label(venue != null ? venue.getName() : "TBD") {{ setStyle("-fx-font-size:11.5px; -fx-text-fill:" + p.textSecondary() + ";"); }})
                );
                meta.setPadding(new Insets(10));
                meta.setStyle("-fx-background-color: " + p.bgElevated() + "; -fx-background-radius: 10;");

                Button wsBtn = new Button("Workspace"); wsBtn.getStyleClass().add("btn-primary");
                wsBtn.setOnAction(e -> ctx.openTournamentWorkspace(t.getId()));
                Button brBtn = new Button("Bracket"); brBtn.getStyleClass().add("btn-secondary");
                brBtn.setOnAction(e -> { ctx.setSelectedBracketTournamentId(t.getId()); ctx.navigateTo("brackets"); });
                Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
                Button editBtn = new Button("Edit"); editBtn.getStyleClass().add("btn-ghost"); editBtn.setDisable(!ctx.service().canEdit());
                editBtn.setOnAction(e -> ctx.openTournamentWizard(t.getId()));
                Button delBtn = new Button("Delete"); delBtn.getStyleClass().add("btn-danger"); delBtn.setDisable(!ctx.service().canEdit());
                delBtn.setOnAction(e -> {
                    if (UiHelper.confirm(ctx.stage(), "Delete Tournament?", "Delete \"" + t.getName() + "\" and its scheduled fixtures?")) {
                        ctx.service().deleteTournament(t.getId());
                        ctx.refreshChrome(); ctx.refreshPage();
                        ctx.toast("Deleted \"" + t.getName() + "\".", "info", true);
                    }
                });
                HBox actions = new HBox(6, wsBtn, brBtn, sp, editBtn, delBtn);
                actions.setAlignment(Pos.CENTER_LEFT);

                card.getChildren().addAll(top, desc, capBox, meta, actions);
                grid.getChildren().add(card);
            }
        };
        renderCards.run();
        search.textProperty().addListener((o, ov, nv) -> { query = nv; renderCards.run(); });
        sportBox.setOnAction(e -> { sportFilter = sportBox.getValue(); renderCards.run(); });
        statusBox.setOnAction(e -> { statusFilter = statusBox.getValue(); renderCards.run(); });

        page.getChildren().add(grid);
        return page;
    }
}
