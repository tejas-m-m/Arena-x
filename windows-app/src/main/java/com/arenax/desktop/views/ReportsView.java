package com.arenax.desktop.views;

import com.arenax.core.model.*;
import com.arenax.desktop.*;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.*;

/** Reports & Analytics view with telemetry bar, utilization charts, and CSV/JSON exports. */
public final class ReportsView {
    private ReportsView() {}

    public static Node build(DesktopContext ctx) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        ThemeManager.ThemePalette p = ctx.palette();
        VBox page = new VBox(18);

        Button csvBtn = new Button("↓ Standings CSV"); csvBtn.getStyleClass().add("btn-secondary");
        csvBtn.setOnAction(e -> ctx.exportStandingsCsv("All"));
        Button jsonBtn = new Button("↓ Full JSON"); jsonBtn.getStyleClass().add("btn-primary");
        jsonBtn.setOnAction(e -> ctx.exportWorkspaceJson());
        page.getChildren().add(UiHelper.pageHeader("Intelligence", "Reports & Analytics", "Exportable tournament telemetry and venue workload reports.", p, csvBtn, jsonBtn));

        long totalM = ws.getMatches().size();
        long done = ws.getMatches().stream().filter(m -> "Completed".equals(m.getStatus())).count();
        long live = ws.getMatches().stream().filter(m -> "Live".equals(m.getStatus())).count();
        long sched = ws.getMatches().stream().filter(m -> "Scheduled".equals(m.getStatus())).count();
        int compRate = totalM == 0 ? 0 : (int) Math.round((done * 100.0) / totalM);
        long verified = ws.getPlayers().stream().filter(pl -> "Verified".equals(pl.getStatus())).count();
        int verPct = ws.getPlayers().isEmpty() ? 0 : (int) Math.round((verified * 100.0) / ws.getPlayers().size());
        long opVenues = ws.getVenues().stream().filter(v -> !"Maintenance".equals(v.getStatus())).count();
        String avgTeams = ws.getTournaments().isEmpty() ? "0" : String.format("%.1f", ws.getTeams().size() / (double) ws.getTournaments().size());

        GridPane bar = new GridPane();
        bar.setStyle("-fx-background-color:" + p.bgSurface() + "; -fx-border-color:" + p.borderDefault() + "; -fx-border-radius:14; -fx-background-radius:14;");
        String[][] kpis = {
            {"MATCH COMPLETION", compRate + "%", done + " of " + totalM + " played"},
            {"PLAYER VERIFICATION", verPct + "%", verified + " verified"},
            {"OPERATIONAL VENUES", opVenues + "/" + ws.getVenues().size(), "Active facilities"},
            {"AVG TEAMS / EVENT", avgTeams, "Across " + ws.getTournaments().size() + " events"}
        };
        for (int i = 0; i < 4; i++) {
            ColumnConstraints cc = new ColumnConstraints(); cc.setPercentWidth(25); bar.getColumnConstraints().add(cc);
            VBox cell = new VBox(4);
            cell.setPadding(new Insets(16));
            if (i < 3) cell.setStyle("-fx-border-color: transparent " + p.borderSubtle() + " transparent transparent;");
            cell.getChildren().addAll(
                new Label(kpis[i][0]) {{ setStyle("-fx-font-size:11px; -fx-font-weight:700; -fx-text-fill:" + p.textMuted() + ";"); }},
                new Label(kpis[i][1]) {{ setStyle("-fx-font-size:28px; -fx-font-weight:900;"); }},
                new Label(kpis[i][2]) {{ setStyle("-fx-font-size:12px; -fx-text-fill:" + p.textSecondary() + ";"); }}
            );
            bar.add(cell, i, 0);
        }
        page.getChildren().add(bar);

        HBox charts = new HBox(16);
        VBox c1 = UiHelper.card(p); HBox.setHgrow(c1, Priority.ALWAYS); c1.setPrefWidth(400);
        c1.getChildren().add(new Label("Venue Utilization") {{ setStyle("-fx-font-size:15px; -fx-font-weight:800;"); }});
        BarChart<String, Number> vChart = new BarChart<>(new CategoryAxis(), new NumberAxis());
        XYChart.Series<String, Number> ser = new XYChart.Series<>();
        ser.setName("Fixtures");
        for (Venue v : ws.getVenues()) {
            long cnt = ws.getMatches().stream().filter(m -> v.getId().equals(m.getVenueId())).count();
            ser.getData().add(new XYChart.Data<>(v.getName().length() > 16 ? v.getName().substring(0, 16) : v.getName(), cnt));
        }
        vChart.getData().add(ser);
        vChart.setLegendVisible(false);
        vChart.setPrefHeight(260);
        c1.getChildren().add(vChart);

        VBox c2 = UiHelper.card(p); HBox.setHgrow(c2, Priority.ALWAYS); c2.setPrefWidth(400);
        c2.getChildren().add(new Label("Match Status Distribution") {{ setStyle("-fx-font-size:15px; -fx-font-weight:800;"); }});
        PieChart sChart = new PieChart(FXCollections.observableArrayList(
            new PieChart.Data("Completed (" + done + ")", done),
            new PieChart.Data("Live (" + live + ")", live),
            new PieChart.Data("Scheduled (" + sched + ")", sched)
        ));
        sChart.setPrefHeight(260);
        c2.getChildren().add(sChart);

        charts.getChildren().addAll(c1, c2);
        page.getChildren().add(charts);
        return page;
    }
}
