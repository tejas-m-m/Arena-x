package com.arenax.desktop;

import javafx.scene.Scene;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

/**
 * Manages ARENA X's four Visual Worlds (Obsidian, Alabaster, Telemetry, Gala)
 * with cohesive JavaFX CSS stylesheets.
 */
public class ThemeManager {

    public record ThemePalette(
        String id,
        String displayName,
        String bgCanvas,
        String bgSurface,
        String bgElevated,
        String bgHover,
        String borderSubtle,
        String borderDefault,
        String textPrimary,
        String textSecondary,
        String textMuted,
        String accent,
        String accentHover,
        String accentSoft,
        String accentText,
        String success,
        String successSoft,
        String warning,
        String warningSoft,
        String danger,
        String dangerSoft,
        String info,
        String infoSoft
    ) {}

    public static final Map<String, ThemePalette> PALETTES = Map.of(
        "obsidian", new ThemePalette(
            "obsidian", "Obsidian",
            "#040507", "#0D0F14", "#151921", "#1F2530",
            "#1E222B", "#2C323F",
            "#F7F8FA", "#9EA7B8", "#677082",
            "#FF5514", "#FF7138", "rgba(255,85,20,0.16)", "#FFFFFF",
            "#22C55E", "rgba(34,197,94,0.14)",
            "#F59E0B", "rgba(245,158,11,0.15)",
            "#F43F5E", "rgba(244,63,94,0.16)",
            "#38BDF8", "rgba(56,189,248,0.14)"
        ),
        "marble", new ThemePalette(
            "marble", "Alabaster",
            "#F2EFE8", "#FFFEFA", "#F6F2EA", "#EBE5DA",
            "#E0DAD0", "#C8C1B4",
            "#141618", "#484C52", "#70747C",
            "#0E6B47", "#0A5437", "rgba(14,107,71,0.12)", "#FFFFFF",
            "#0E6B47", "rgba(14,107,71,0.12)",
            "#B45309", "rgba(180,83,9,0.12)",
            "#C83E2B", "rgba(200,62,43,0.12)",
            "#1D4ED8", "rgba(29,78,216,0.11)"
        ),
        "carbon", new ThemePalette(
            "carbon", "Telemetry",
            "#06090D", "#0B1017", "#111822", "#192331",
            "#1B2635", "#2B3C4E",
            "#EFF5F8", "#8FA3B5", "#586B7D",
            "#D4FF00", "#E2FF4D", "rgba(212,255,0,0.13)", "#06090D",
            "#00E599", "rgba(0,229,153,0.14)",
            "#FFB020", "rgba(255,176,32,0.14)",
            "#FF3B5C", "rgba(255,59,92,0.15)",
            "#00D2FF", "rgba(0,210,255,0.14)"
        ),
        "championship", new ThemePalette(
            "championship", "Gala",
            "#050711", "#0B0F1D", "#12182D", "#1B2340",
            "#222B4A", "#38436A",
            "#FAF7F0", "#B4B8C8", "#707790",
            "#E5B84B", "#F3CB68", "rgba(229,184,75,0.15)", "#050711",
            "#34D399", "rgba(52,211,153,0.14)",
            "#FBBF24", "rgba(251,191,36,0.15)",
            "#FB7185", "rgba(251,113,133,0.15)",
            "#60A5FA", "rgba(96,165,250,0.14)"
        )
    );

    public static ThemePalette getPalette(String themeId) {
        if ("dark".equals(themeId)) themeId = "obsidian";
        if ("light".equals(themeId)) themeId = "marble";
        return PALETTES.getOrDefault(themeId, PALETTES.get("obsidian"));
    }

    public static void applyTheme(Scene scene, String themeId) {
        ThemePalette p = getPalette(themeId);
        String css = buildCss(p);
        String dataUri = "data:text/css;base64," + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8));
        scene.getStylesheets().setAll(dataUri);
    }

    private static String buildCss(ThemePalette p) {
        return """
            .root {
                -fx-font-family: "Segoe UI", "Inter", sans-serif;
                -fx-font-size: 13px;
                -fx-background-color: %s;
                -fx-text-fill: %s;
            }
            .label { -fx-text-fill: %s; }
            .scroll-pane, .scroll-pane > .viewport {
                -fx-background-color: transparent;
            }
            .scroll-bar:vertical, .scroll-bar:horizontal {
                -fx-background-color: transparent;
            }
            .scroll-bar .thumb {
                -fx-background-color: %s;
                -fx-background-radius: 6;
            }
            .masthead {
                -fx-background-color: %s;
                -fx-border-color: transparent transparent %s transparent;
                -fx-border-width: 1;
            }
            .rail-bar {
                -fx-background-color: %s;
                -fx-border-color: transparent transparent %s transparent;
                -fx-border-width: 1;
            }
            .rail-pill {
                -fx-background-color: transparent;
                -fx-text-fill: %s;
                -fx-font-weight: 600;
                -fx-font-size: 12px;
                -fx-padding: 6 12 6 12;
                -fx-background-radius: 999;
                -fx-cursor: hand;
            }
            .rail-pill:hover {
                -fx-background-color: %s;
                -fx-text-fill: %s;
            }
            .rail-pill-active {
                -fx-background-color: %s;
                -fx-text-fill: %s;
                -fx-font-weight: 700;
            }
            .rail-pill-active:hover {
                -fx-background-color: %s;
                -fx-text-fill: %s;
            }
            .card {
                -fx-background-color: %s;
                -fx-border-color: %s;
                -fx-border-width: 1;
                -fx-background-radius: 14;
                -fx-border-radius: 14;
                -fx-padding: 18;
            }
            .card-elevated {
                -fx-background-color: %s;
                -fx-border-color: %s;
                -fx-border-width: 1;
                -fx-background-radius: 12;
                -fx-border-radius: 12;
                -fx-padding: 14;
            }
            .btn-primary {
                -fx-background-color: %s;
                -fx-text-fill: %s;
                -fx-font-weight: 700;
                -fx-background-radius: 8;
                -fx-padding: 7 14 7 14;
                -fx-cursor: hand;
            }
            .btn-primary:hover { -fx-background-color: %s; }
            .btn-secondary {
                -fx-background-color: %s;
                -fx-text-fill: %s;
                -fx-border-color: %s;
                -fx-border-width: 1;
                -fx-font-weight: 600;
                -fx-background-radius: 8;
                -fx-border-radius: 8;
                -fx-padding: 7 13 7 13;
                -fx-cursor: hand;
            }
            .btn-secondary:hover { -fx-background-color: %s; }
            .btn-ghost {
                -fx-background-color: transparent;
                -fx-text-fill: %s;
                -fx-font-weight: 600;
                -fx-background-radius: 8;
                -fx-padding: 6 10 6 10;
                -fx-cursor: hand;
            }
            .btn-ghost:hover { -fx-background-color: %s; -fx-text-fill: %s; }
            .btn-danger {
                -fx-background-color: %s;
                -fx-text-fill: %s;
                -fx-border-color: %s;
                -fx-border-width: 1;
                -fx-font-weight: 700;
                -fx-background-radius: 8;
                -fx-border-radius: 8;
                -fx-padding: 6 12 6 12;
                -fx-cursor: hand;
            }
            .text-field, .text-area, .combo-box, .date-picker > .text-field {
                -fx-background-color: %s;
                -fx-text-fill: %s;
                -fx-prompt-text-fill: %s;
                -fx-border-color: %s;
                -fx-border-width: 1;
                -fx-background-radius: 8;
                -fx-border-radius: 8;
            }
            .combo-box-base {
                -fx-background-color: %s;
                -fx-border-color: %s;
                -fx-background-radius: 8;
                -fx-border-radius: 8;
            }
            .combo-box .list-cell {
                -fx-background-color: %s;
                -fx-text-fill: %s;
            }
            .combo-box-popup .list-view {
                -fx-background-color: %s;
                -fx-border-color: %s;
            }
            .combo-box-popup .list-cell:hover {
                -fx-background-color: %s;
            }
            .table-view {
                -fx-background-color: %s;
                -fx-border-color: %s;
                -fx-border-radius: 12;
                -fx-background-radius: 12;
                -fx-table-cell-border-color: %s;
            }
            .table-view .column-header-background {
                -fx-background-color: %s;
            }
            .table-view .column-header, .table-view .filler {
                -fx-background-color: %s;
                -fx-border-color: transparent transparent %s transparent;
            }
            .table-view .column-header .label {
                -fx-text-fill: %s;
                -fx-font-size: 11px;
                -fx-font-weight: 700;
            }
            .table-row-cell {
                -fx-background-color: %s;
                -fx-text-fill: %s;
            }
            .table-row-cell:odd {
                -fx-background-color: %s;
            }
            .table-row-cell:selected {
                -fx-background-color: %s;
            }
            .table-cell {
                -fx-text-fill: %s;
                -fx-alignment: CENTER_LEFT;
            }
            .chart-plot-background {
                -fx-background-color: transparent;
            }
            .chart-vertical-grid-lines, .chart-horizontal-grid-lines {
                -fx-stroke: %s;
            }
            .chart-pie-label {
                -fx-fill: %s;
                -fx-font-size: 11px;
                -fx-font-weight: 700;
            }
            .chart-legend {
                -fx-background-color: transparent;
            }
            .chart-legend-item {
                -fx-text-fill: %s;
            }
            .axis {
                -fx-tick-label-fill: %s;
            }
            .dialog-pane {
                -fx-background-color: %s;
            }
            .dialog-pane .header-panel {
                -fx-background-color: %s;
            }
            """.formatted(
                p.bgCanvas(), p.textPrimary(),
                p.textPrimary(),
                p.borderDefault(),
                p.bgSurface(), p.borderSubtle(),
                p.bgElevated(), p.borderSubtle(),
                p.textSecondary(),
                p.bgHover(), p.textPrimary(),
                p.accent(), p.accentText(),
                p.accentHover(), p.accentText(),
                p.bgSurface(), p.borderSubtle(),
                p.bgElevated(), p.borderSubtle(),
                p.accent(), p.accentText(), p.accentHover(),
                p.bgElevated(), p.textPrimary(), p.borderDefault(), p.bgHover(),
                p.textSecondary(), p.bgHover(), p.textPrimary(),
                p.dangerSoft(), p.danger(), p.danger(),
                p.bgSurface(), p.textPrimary(), p.textMuted(), p.borderDefault(),
                p.bgSurface(), p.borderDefault(),
                p.bgSurface(), p.textPrimary(),
                p.bgSurface(), p.borderDefault(), p.bgHover(),
                p.bgSurface(), p.borderSubtle(), p.borderSubtle(),
                p.bgElevated(), p.bgElevated(), p.borderSubtle(), p.textMuted(),
                p.bgSurface(), p.textPrimary(), p.bgSurface(), p.accentSoft(),
                p.textPrimary(), p.borderSubtle(), p.textSecondary(),
                p.textSecondary(), p.textSecondary(),
                p.bgSurface(), p.bgElevated()
            );
    }
}
