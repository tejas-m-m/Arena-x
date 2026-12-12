package com.arenax.desktop;

import com.arenax.core.model.Team;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;

/** Reusable ARENA X JavaFX UI factory helpers preserving the visual design language. */
public final class UiHelper {
    private UiHelper() {}

    public static VBox pageHeader(String kicker, String title, String subtitle, ThemeManager.ThemePalette p, Node... actions) {
        VBox left = new VBox(3);
        Label k = new Label(kicker.toUpperCase());
        k.setStyle("-fx-font-size: 11px; -fx-font-weight: 800; -fx-text-fill: " + p.accent() + ";");
        Label t = new Label(title);
        t.setStyle("-fx-font-size: 25px; -fx-font-weight: 800; -fx-text-fill: " + p.textPrimary() + ";");
        left.getChildren().addAll(k, t);
        if (subtitle != null && !subtitle.isBlank()) {
            Label sub = new Label(subtitle);
            sub.setStyle("-fx-font-size: 13px; -fx-text-fill: " + p.textSecondary() + ";");
            sub.setWrapText(true);
            left.getChildren().add(sub);
        }

        HBox row = new HBox(16);
        row.setAlignment(Pos.BOTTOM_LEFT);
        HBox.setHgrow(left, Priority.ALWAYS);
        HBox right = new HBox(9, actions);
        right.setAlignment(Pos.CENTER_RIGHT);
        row.getChildren().addAll(left, right);

        VBox wrap = new VBox(row);
        wrap.setPadding(new Insets(0, 0, 14, 0));
        return wrap;
    }

    public static Label statusBadge(String status, ThemeManager.ThemePalette p) {
        String s = status == null ? "Upcoming" : status;
        String bg = p.bgHover();
        String fg = p.textSecondary();
        String prefix = "";
        switch (s) {
            case "Live" -> { bg = p.dangerSoft(); fg = p.danger(); prefix = "● "; }
            case "Active", "Verified", "Available" -> { bg = p.successSoft(); fg = p.success(); prefix = "✓ "; }
            case "Registration Open", "In Use" -> { bg = p.accentSoft(); fg = p.accent(); prefix = "◷ "; }
            case "Pending", "Maintenance" -> { bg = p.warningSoft(); fg = p.warning(); prefix = "▲ "; }
            case "Scheduled", "Upcoming" -> { bg = p.infoSoft(); fg = p.info(); }
            default -> {}
        }
        Label lbl = new Label(prefix + s);
        lbl.setStyle("-fx-background-color: " + bg + "; -fx-text-fill: " + fg + "; -fx-font-size: 11px; -fx-font-weight: 700; -fx-padding: 3 9 3 9; -fx-background-radius: 999;");
        return lbl;
    }

    public static StackPane teamBadge(Team tm, int size) {
        String color = (tm != null && tm.getColor() != null) ? tm.getColor() : "#475569";
        String code = (tm != null && tm.getShortCode() != null) ? tm.getShortCode() : "TBD";
        StackPane box = new StackPane();
        box.setMinSize(size, size);
        box.setMaxSize(size, size);
        box.setStyle("-fx-background-color: " + color + "; -fx-background-radius: " + Math.max(6, size / 4) + ";");
        Label l = new Label(code);
        l.setStyle("-fx-text-fill: #FFFFFF; -fx-font-weight: 800; -fx-font-size: " + Math.max(9, size / 3) + "px;");
        box.getChildren().add(l);
        return box;
    }

    public static VBox card(ThemeManager.ThemePalette p) {
        VBox v = new VBox(12);
        v.getStyleClass().add("card");
        return v;
    }

    public static StackPane progressBar(double pct, ThemeManager.ThemePalette p) {
        double clamped = Math.max(0.0, Math.min(1.0, pct));
        StackPane track = new StackPane();
        track.setAlignment(Pos.CENTER_LEFT);
        track.setPrefHeight(6);
        track.setMaxHeight(6);
        track.setStyle("-fx-background-color: " + p.borderSubtle() + "; -fx-background-radius: 999;");
        Region fill = new Region();
        fill.setPrefHeight(6);
        fill.setMaxHeight(6);
        fill.maxWidthProperty().bind(track.widthProperty().multiply(clamped));
        fill.setStyle("-fx-background-color: " + p.accent() + "; -fx-background-radius: 999;");
        track.getChildren().add(fill);
        return track;
    }

    public static Circle dot(String hexColor, double radius) {
        return new Circle(radius, Color.web(hexColor));
    }

    public static boolean confirm(Stage owner, String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.CANCEL, ButtonType.OK);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(title);
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    public static void errorDialog(Stage owner, String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.showAndWait();
    }

    public static String formatDate(String iso) {
        if (iso == null || iso.isBlank()) return "TBD";
        return iso;
    }
}
