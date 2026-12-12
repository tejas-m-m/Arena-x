package com.arenax.desktop.views;

import com.arenax.core.model.*;
import com.arenax.desktop.*;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.*;

/** Venues management view with schedule load bars, status cycling, and deletion guards. */
public final class VenuesView {
    private VenuesView() {}

    public static Node build(DesktopContext ctx) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        ThemeManager.ThemePalette p = ctx.palette();
        VBox page = new VBox(16);

        Button addBtn = new Button("+ Add Venue");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setDisable(!ctx.service().canEdit());
        addBtn.setOnAction(e -> ctx.openVenueModal());
        page.getChildren().add(UiHelper.pageHeader("Facilities", "Venues", "Stadiums, indoor courts, capacities, and operational utilization.", p, addBtn));

        long maxMatches = Math.max(1, ws.getVenues().stream()
            .mapToLong(v -> ws.getMatches().stream().filter(m -> v.getId().equals(m.getVenueId())).count())
            .max().orElse(1));

        FlowPane grid = new FlowPane(16, 16);
        for (Venue v : ws.getVenues()) {
            long cnt = ws.getMatches().stream().filter(m -> v.getId().equals(m.getVenueId())).count();
            double pct = cnt / (double) maxMatches;

            VBox card = UiHelper.card(p);
            card.setPrefWidth(340);
            HBox top = new HBox(10,
                new VBox(2, new Label(v.getName()) {{ setStyle("-fx-font-size:16px; -fx-font-weight:800;"); }}, new Label(v.getLocation()) {{ setStyle("-fx-font-size:12px; -fx-text-fill:" + p.textSecondary() + ";"); }}),
                new Region(),
                UiHelper.statusBadge(v.getStatus(), p)
            );
            HBox.setHgrow(top.getChildren().get(1), Priority.ALWAYS);

            VBox load = new VBox(5,
                new HBox(new Label("Schedule Load") {{ setStyle("-fx-font-size:12px; -fx-text-fill:" + p.textSecondary() + ";"); }}, new Region(), new Label(cnt + " fixtures · " + String.format("%,d seats", v.getCapacity())) {{ setStyle("-fx-font-weight:700; -fx-font-size:12px;"); }}) {{
                    HBox.setHgrow(getChildren().get(1), Priority.ALWAYS);
                }},
                UiHelper.progressBar(pct, p)
            );

            FlowPane tags = new FlowPane(6, 6);
            for (String sp : v.getSports()) {
                Label tag = new Label(sp);
                tag.setStyle("-fx-background-color:" + p.bgHover() + "; -fx-text-fill:" + p.textSecondary() + "; -fx-padding:3 8; -fx-background-radius:999; -fx-font-size:11px; -fx-font-weight:700;");
                tags.getChildren().add(tag);
            }

            Button cycleBtn = new Button("Cycle Status"); cycleBtn.getStyleClass().add("btn-secondary");
            cycleBtn.setDisable(!ctx.service().canEdit());
            cycleBtn.setOnAction(e -> {
                Venue updated = ctx.service().cycleVenueStatus(v.getId());
                ctx.refreshChrome(); ctx.refreshPage();
                ctx.toast(updated.getName() + ": " + updated.getStatus(), "success", false);
            });
            Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
            Button delBtn = new Button("Remove"); delBtn.getStyleClass().add("btn-danger");
            delBtn.setDisable(!ctx.service().canEdit());
            delBtn.setOnAction(e -> {
                if (UiHelper.confirm(ctx.stage(), "Remove Venue?", "Delete \"" + v.getName() + "\"?")) {
                    try {
                        ctx.service().deleteVenue(v.getId());
                        ctx.refreshChrome(); ctx.refreshPage();
                        ctx.toast("Removed \"" + v.getName() + "\".", "info", true);
                    } catch (RuntimeException ex) { UiHelper.errorDialog(ctx.stage(), "Cannot Remove Venue", ex.getMessage()); }
                }
            });

            card.getChildren().addAll(top, load, tags, new HBox(8, cycleBtn, sp, delBtn));
            grid.getChildren().add(card);
        }
        page.getChildren().add(grid);
        return page;
    }
}
