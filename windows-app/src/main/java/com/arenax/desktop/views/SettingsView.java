package com.arenax.desktop.views;

import com.arenax.core.model.*;
import com.arenax.desktop.*;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/** Settings view for organization profile, RBAC role switching, custom sports, and SQLite data management. */
public final class SettingsView {
    private SettingsView() {}

    public static Node build(DesktopContext ctx) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        AppSettings meta = ws.getMeta();
        ThemeManager.ThemePalette p = ctx.palette();
        VBox page = new VBox(18);

        page.getChildren().add(UiHelper.pageHeader("Configuration", "Settings", "Account details, role-based access control, custom sports, and SQLite workspace data.", p));

        HBox row1 = new HBox(16);
        VBox orgCard = UiHelper.card(p); HBox.setHgrow(orgCard, Priority.ALWAYS); orgCard.setPrefWidth(420);
        orgCard.getChildren().add(new Label("Organization & Account") {{ setStyle("-fx-font-size:15px; -fx-font-weight:800;"); }});
        TextField orgIn = new TextField(meta.getOrgName());
        TextField nameIn = new TextField(meta.getUserName());
        TextField emailIn = new TextField(meta.getUserEmail());
        Button saveBtn = new Button("Save Changes"); saveBtn.getStyleClass().add("btn-primary");
        saveBtn.setOnAction(e -> {
            meta.setOrgName(orgIn.getText()); meta.setUserName(nameIn.getText()); meta.setUserEmail(emailIn.getText());
            ctx.service().updateSettings(meta);
            ctx.refreshChrome();
            ctx.toast("Settings saved to SQLite.", "success", false);
        });
        orgCard.getChildren().addAll(new Label("Organization Name"), orgIn, new Label("Organizer Name"), nameIn, new Label("Email"), emailIn, saveBtn);

        VBox roleCard = UiHelper.card(p); HBox.setHgrow(roleCard, Priority.ALWAYS); roleCard.setPrefWidth(420);
        roleCard.getChildren().add(new Label("Roles & Permissions") {{ setStyle("-fx-font-size:15px; -fx-font-weight:800;"); }});
        ComboBox<String> roleBox = new ComboBox<>();
        roleBox.getItems().addAll("Admin", "Tournament Manager", "Referee", "Viewer");
        roleBox.setValue(meta.getActiveRole());
        roleBox.setOnAction(e -> {
            ctx.service().setActiveRole(roleBox.getValue());
            ctx.refreshChrome(); ctx.refreshPage();
            ctx.toast("Active role: " + roleBox.getValue(), "info", false);
        });

        GridPane matrix = new GridPane();
        matrix.setHgap(18); matrix.setVgap(8); matrix.setPadding(new Insets(10));
        matrix.setStyle("-fx-background-color:" + p.bgElevated() + "; -fx-background-radius:10;");
        String[][] perms = {
            {"ROLE", "MANAGE", "LIVE SCORE", "VIEW"},
            {"Admin", "Yes", "Yes", "Yes"},
            {"Tournament Manager", "Yes", "Yes", "Yes"},
            {"Referee", "No", "Yes", "Yes"},
            {"Viewer", "No", "No", "Yes"}
        };
        for (int r = 0; r < perms.length; r++) {
            for (int c = 0; c < 4; c++) {
                Label l = new Label(perms[r][c]);
                l.setStyle(r == 0 ? "-fx-font-size:11px; -fx-font-weight:800; -fx-text-fill:" + p.textMuted() + ";" : (c == 0 ? "-fx-font-weight:700;" : ""));
                matrix.add(l, c, r);
            }
        }
        roleCard.getChildren().addAll(new Label("Active Session Role"), roleBox, matrix);
        row1.getChildren().addAll(orgCard, roleCard);
        page.getChildren().add(row1);

        HBox row2 = new HBox(16);
        VBox sportCard = UiHelper.card(p); HBox.setHgrow(sportCard, Priority.ALWAYS); sportCard.setPrefWidth(420);
        Button addSp = new Button("+ Add Sport"); addSp.getStyleClass().add("btn-secondary");
        addSp.setDisable(!ctx.service().canEdit());
        addSp.setOnAction(e -> ctx.openCustomSportModal(ctx::refreshPage));
        HBox spHdr = new HBox(new Label("Supported Sports") {{ setStyle("-fx-font-size:15px; -fx-font-weight:800;"); }}, new Region(), addSp);
        HBox.setHgrow(spHdr.getChildren().get(1), Priority.ALWAYS);
        sportCard.getChildren().add(spHdr);
        for (SportConfig sc : ws.getSports()) {
            HBox r = new HBox(new Label(sc.getName()) {{ setStyle("-fx-font-weight:700;"); }}, new Region(), new Label(sc.getScoreUnit() + " (+" + sc.getIncrements() + ")") {{ setStyle("-fx-text-fill:" + p.textMuted() + ";"); }});
            HBox.setHgrow(r.getChildren().get(1), Priority.ALWAYS);
            r.setPadding(new Insets(7, 10, 7, 10));
            r.setStyle("-fx-background-color:" + p.bgElevated() + "; -fx-background-radius:8;");
            sportCard.getChildren().add(r);
        }

        VBox dataCard = UiHelper.card(p); HBox.setHgrow(dataCard, Priority.ALWAYS); dataCard.setPrefWidth(420);
        dataCard.getChildren().add(new Label("SQLite Persistence & Embedded Java API") {{ setStyle("-fx-font-size:15px; -fx-font-weight:800;"); }});
        String dbLoc = ctx.service().getDatabaseManager().getDbPath() != null ? ctx.service().getDatabaseManager().getDbPath().toAbsolutePath().toString() : "in-memory";
        Label info = new Label("All data is persisted locally in SQLite (schema v" + ctx.service().getDatabaseManager().getSchemaVersion() + ") at:\n" + dbLoc + "\n\nThe embedded Java REST API server also serves /api/v1/* endpoints for external integrations.");
        info.setWrapText(true);
        info.setStyle("-fx-text-fill:" + p.textSecondary() + "; -fx-line-spacing: 3;");
        Button expBtn = new Button("↓ Export JSON"); expBtn.getStyleClass().add("btn-secondary"); expBtn.setOnAction(e -> ctx.exportWorkspaceJson());
        Button impBtn = new Button("↑ Import JSON"); impBtn.getStyleClass().add("btn-secondary"); impBtn.setOnAction(e -> ctx.importWorkspaceJson());
        Button rstBtn = new Button("↺ Reset Demo"); rstBtn.getStyleClass().add("btn-danger"); rstBtn.setOnAction(e -> ctx.confirmResetDemo());
        dataCard.getChildren().addAll(info, new HBox(9, expBtn, impBtn, rstBtn));

        row2.getChildren().addAll(sportCard, dataCard);
        page.getChildren().add(row2);
        return page;
    }
}
