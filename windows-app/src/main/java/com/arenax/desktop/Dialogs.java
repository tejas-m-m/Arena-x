package com.arenax.desktop;

import com.arenax.core.model.*;
import com.arenax.core.service.ArenaService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.util.*;

/** Interactive dialogs, wizards, dossiers, and Ctrl+K Command Palette for ARENA X Desktop. */
public final class Dialogs {
    private static final String[] TEAM_COLORS = {
        "#EA4C10", "#0284C7", "#16A34A", "#9333EA", "#DC2626",
        "#CA8A04", "#0D9488", "#4F46E5", "#DB2777", "#475569"
    };

    private static final Map<String, String> FORMAT_INFO = new LinkedHashMap<>() {{
        put("Single Elimination", "One loss eliminates a team. Fast knockout bracket.");
        put("Double Elimination", "Teams drop to a Lower Bracket after first loss.");
        put("Round Robin", "Every team faces every other team once.");
        put("League", "Season fixtures with automated standings & diff.");
    }};

    private Dialogs() {}

    private static Stage createDialogStage(DesktopContext ctx, String title, double width, double height) {
        Stage dlg = new Stage();
        dlg.initOwner(ctx.stage());
        dlg.initModality(Modality.WINDOW_MODAL);
        dlg.setTitle(title);
        dlg.setMinWidth(width);
        dlg.setMinHeight(height);
        return dlg;
    }

    private static void showStyledDialog(DesktopContext ctx, Stage dlg, Region root) {
        Scene sc = new Scene(root);
        ThemeManager.applyTheme(sc, ctx.service().getSettings().getTheme());
        dlg.setScene(sc);
        dlg.showAndWait();
    }

    // ---------- 1. 3-Step Tournament Creation / Edit Wizard ----------
    public static void openTournamentWizard(DesktopContext ctx, String editId) {
        ArenaService svc = ctx.service();
        if (!svc.canEdit()) {
            ctx.toast("Switch to Admin or Manager role in Settings to edit.", "info", false);
            return;
        }
        WorkspaceSnapshot ws = svc.getWorkspace();
        Tournament existing = editId == null ? null : ws.getTournaments().stream().filter(t -> t.getId().equals(editId)).findFirst().orElse(null);
        Tournament draft = existing != null
            ? new Tournament(existing.getId(), existing.getName(), existing.getSport(), existing.getFormat(), existing.getStatus(), existing.getStartDate(), existing.getEndDate(), existing.getRegDeadline(), existing.getMaxTeams(), existing.getVenueId(), existing.isFeatured(), existing.getDescription())
            : new Tournament(null, "", ws.getSports().isEmpty() ? "Football" : ws.getSports().get(0).getName(), "Single Elimination", "Registration Open", "2026-12-20", "2026-12-28", "2026-12-18", 8, ws.getVenues().isEmpty() ? "" : ws.getVenues().get(0).getId(), false, "");

        Stage dlg = createDialogStage(ctx, existing != null ? "Edit Tournament" : "Create Tournament", 620, 520);
        ThemeManager.ThemePalette p = ctx.palette();
        VBox root = new VBox(16);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: " + p.bgSurface() + ";");

        final int[] step = {1};
        Runnable[] render = new Runnable[1];
        render[0] = () -> {
            root.getChildren().clear();
            Label title = new Label((existing != null ? "Edit Tournament" : "Create Tournament") + "  ·  Step " + step[0] + " of 3");
            title.setStyle("-fx-font-size: 17px; -fx-font-weight: 800;");

            HBox stepsBar = new HBox(8);
            String[] labels = {"1. Sport & Format", "2. Dates & Venue", "3. Review"};
            for (int i = 0; i < 3; i++) {
                Label sl = new Label(labels[i]);
                sl.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(sl, Priority.ALWAYS);
                boolean active = (i + 1) == step[0];
                boolean done = (i + 1) < step[0];
                String bg = active ? p.accentSoft() : done ? p.successSoft() : p.bgElevated();
                String fg = active ? p.accent() : done ? p.success() : p.textMuted();
                sl.setStyle("-fx-background-color: " + bg + "; -fx-text-fill: " + fg + "; -fx-padding: 7 10; -fx-background-radius: 8; -fx-font-weight: 700; -fx-font-size: 12px;");
                stepsBar.getChildren().add(sl);
            }

            VBox body = new VBox(12);
            Label err = new Label();
            err.setStyle("-fx-text-fill: " + p.danger() + "; -fx-font-weight: 600;");

            if (step[0] == 1) {
                TextField nameIn = new TextField(draft.getName());
                nameIn.setPromptText("e.g. City Spring Cup 2027");

                ComboBox<String> sportBox = new ComboBox<>();
                svc.listSports().forEach(s -> sportBox.getItems().add(s.getName()));
                sportBox.setValue(draft.getSport());
                sportBox.setMaxWidth(Double.MAX_VALUE);
                Button addSpBtn = new Button("+ Custom");
                addSpBtn.getStyleClass().add("btn-secondary");
                addSpBtn.setOnAction(e -> {
                    draft.setName(nameIn.getText());
                    openCustomSportModal(ctx, () -> {
                        List<SportConfig> sp = svc.listSports();
                        draft.setSport(sp.get(sp.size() - 1).getName());
                        render[0].run();
                    });
                });
                HBox sportRow = new HBox(8, sportBox, addSpBtn);
                HBox.setHgrow(sportBox, Priority.ALWAYS);

                GridPane fmtGrid = new GridPane();
                fmtGrid.setHgap(8); fmtGrid.setVgap(8);
                int idx = 0;
                for (var entry : FORMAT_INFO.entrySet()) {
                    VBox opt = new VBox(3);
                    boolean sel = entry.getKey().equals(draft.getFormat());
                    opt.setStyle("-fx-background-color: " + (sel ? p.accentSoft() : p.bgElevated()) + "; -fx-border-color: " + (sel ? p.accent() : p.borderDefault()) + "; -fx-border-radius: 10; -fx-background-radius: 10; -fx-padding: 10; -fx-cursor: hand;");
                    Label ft = new Label(entry.getKey());
                    ft.setStyle("-fx-font-weight: 700; -fx-font-size: 12.5px;");
                    Label fd = new Label(entry.getValue());
                    fd.setWrapText(true);
                    fd.setStyle("-fx-font-size: 11px; -fx-text-fill: " + p.textSecondary() + ";");
                    opt.getChildren().addAll(ft, fd);
                    opt.setOnMouseClicked(ev -> {
                        draft.setName(nameIn.getText());
                        draft.setSport(sportBox.getValue());
                        draft.setFormat(entry.getKey());
                        render[0].run();
                    });
                    fmtGrid.add(opt, idx % 2, idx / 2);
                    idx++;
                }

                TextArea descIn = new TextArea(draft.getDescription());
                descIn.setPrefRowCount(2);

                body.getChildren().addAll(
                    new Label("Tournament Name *"), nameIn,
                    new Label("Sport *"), sportRow,
                    new Label("Competition Format"), fmtGrid,
                    new Label("Description"), descIn,
                    err
                );

                HBox footer = new HBox(10);
                footer.setAlignment(Pos.CENTER_RIGHT);
                Button cancel = new Button("Cancel"); cancel.getStyleClass().add("btn-ghost");
                cancel.setOnAction(e -> dlg.close());
                Button next = new Button("Continue"); next.getStyleClass().add("btn-primary");
                next.setOnAction(e -> {
                    String n = nameIn.getText().trim();
                    if (n.isEmpty()) { err.setText("Tournament name is required."); return; }
                    draft.setName(n);
                    draft.setSport(sportBox.getValue());
                    draft.setDescription(descIn.getText().trim());
                    step[0] = 2;
                    render[0].run();
                });
                footer.getChildren().addAll(cancel, next);
                root.getChildren().addAll(title, stepsBar, body, footer);
            } else if (step[0] == 2) {
                DatePicker startIn = new DatePicker(parseDate(draft.getStartDate(), LocalDate.of(2026, 12, 20)));
                DatePicker endIn = new DatePicker(parseDate(draft.getEndDate(), LocalDate.of(2026, 12, 28)));
                DatePicker regIn = new DatePicker(parseDate(draft.getRegDeadline(), LocalDate.of(2026, 12, 18)));
                ComboBox<Integer> maxBox = new ComboBox<>();
                maxBox.getItems().addAll(4, 6, 8, 12, 16, 32);
                maxBox.setValue(draft.getMaxTeams());

                ComboBox<Venue> venueBox = new ComboBox<>();
                venueBox.getItems().addAll(ws.getVenues());
                venueBox.setConverter(new javafx.util.StringConverter<>() {
                    @Override public String toString(Venue v) { return v == null ? "" : v.getName(); }
                    @Override public Venue fromString(String s) { return null; }
                });
                ws.getVenues().stream().filter(v -> v.getId().equals(draft.getVenueId())).findFirst().ifPresent(venueBox::setValue);
                if (venueBox.getValue() == null && !ws.getVenues().isEmpty()) venueBox.getSelectionModel().selectFirst();

                ComboBox<String> statusBox = new ComboBox<>();
                statusBox.getItems().addAll("Registration Open", "Active", "Upcoming", "Completed");
                statusBox.setValue(draft.getStatus());

                GridPane g = new GridPane();
                g.setHgap(12); g.setVgap(10);
                g.add(new Label("Start Date"), 0, 0); g.add(startIn, 0, 1);
                g.add(new Label("End Date"), 1, 0); g.add(endIn, 1, 1);
                g.add(new Label("Reg. Deadline"), 0, 2); g.add(regIn, 0, 3);
                g.add(new Label("Team Limit"), 1, 2); g.add(maxBox, 1, 3);
                g.add(new Label("Primary Venue"), 0, 4); g.add(venueBox, 0, 5);
                g.add(new Label("Status"), 1, 4); g.add(statusBox, 1, 5);

                body.getChildren().addAll(g, err);
                HBox footer = new HBox(10);
                footer.setAlignment(Pos.CENTER_RIGHT);
                Button back = new Button("Back"); back.getStyleClass().add("btn-secondary");
                back.setOnAction(e -> { step[0] = 1; render[0].run(); });
                Button next = new Button("Continue"); next.getStyleClass().add("btn-primary");
                next.setOnAction(e -> {
                    String sd = startIn.getValue() != null ? startIn.getValue().toString() : "";
                    String ed = endIn.getValue() != null ? endIn.getValue().toString() : "";
                    if (!sd.isEmpty() && !ed.isEmpty() && ed.compareTo(sd) < 0) {
                        err.setText("End date must be on or after start date.");
                        return;
                    }
                    draft.setStartDate(sd);
                    draft.setEndDate(ed);
                    draft.setRegDeadline(regIn.getValue() != null ? regIn.getValue().toString() : "");
                    draft.setMaxTeams(maxBox.getValue());
                    draft.setVenueId(venueBox.getValue() != null ? venueBox.getValue().getId() : "");
                    draft.setStatus(statusBox.getValue());
                    step[0] = 3;
                    render[0].run();
                });
                footer.getChildren().addAll(back, next);
                root.getChildren().addAll(title, stepsBar, body, footer);
            } else {
                VBox reviewCard = new VBox(8);
                reviewCard.getStyleClass().add("card-elevated");
                Label spf = new Label(draft.getSport().toUpperCase() + " · " + draft.getFormat());
                spf.setStyle("-fx-text-fill: " + p.accent() + "; -fx-font-weight: 800; -fx-font-size: 11px;");
                Label nm = new Label(draft.getName());
                nm.setStyle("-fx-font-size: 18px; -fx-font-weight: 800;");
                Label det = new Label("Dates: " + draft.getStartDate() + " to " + draft.getEndDate()
                    + "\nLimit: " + draft.getMaxTeams() + " teams  ·  Status: " + draft.getStatus());
                det.setStyle("-fx-text-fill: " + p.textSecondary() + ";");
                reviewCard.getChildren().addAll(spf, nm, det);

                CheckBox featCheck = new CheckBox("Feature on Command Center Hero Stage");
                featCheck.setSelected(draft.isFeatured());

                body.getChildren().addAll(reviewCard, featCheck, err);
                HBox footer = new HBox(10);
                footer.setAlignment(Pos.CENTER_RIGHT);
                Button back = new Button("Back"); back.getStyleClass().add("btn-secondary");
                back.setOnAction(e -> { step[0] = 2; render[0].run(); });
                Button save = new Button(existing != null ? "Save Changes" : "Launch Tournament");
                save.getStyleClass().add("btn-primary");
                save.setOnAction(e -> {
                    try {
                        draft.setFeatured(featCheck.isSelected());
                        svc.saveTournament(draft);
                        dlg.close();
                        ctx.refreshChrome();
                        ctx.refreshPage();
                        ctx.toast((existing != null ? "Updated " : "Launched ") + "\"" + draft.getName() + "\"!", "success", false);
                    } catch (RuntimeException ex) {
                        err.setText(ex.getMessage());
                    }
                });
                footer.getChildren().addAll(back, save);
                root.getChildren().addAll(title, stepsBar, body, footer);
            }
        };
        render[0].run();
        showStyledDialog(ctx, dlg, root);
    }

    // ---------- 2. Tournament Workspace Modal (4 Tabs) ----------
    public static void openTournamentWorkspace(DesktopContext ctx, String tournamentId) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        Tournament t = ws.getTournaments().stream().filter(x -> x.getId().equals(tournamentId)).findFirst().orElse(null);
        if (t == null) return;

        Stage dlg = createDialogStage(ctx, t.getName() + " — Workspace", 760, 540);
        ThemeManager.ThemePalette p = ctx.palette();
        VBox root = new VBox(14);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: " + p.bgSurface() + ";");

        HBox hdr = new HBox(12);
        hdr.setAlignment(Pos.CENTER_LEFT);
        VBox hLeft = new VBox(2);
        Label k = new Label(t.getSport().toUpperCase() + " · " + t.getFormat());
        k.setStyle("-fx-font-size: 11px; -fx-font-weight: 800; -fx-text-fill: " + p.accent() + ";");
        Label hTitle = new Label(t.getName());
        hTitle.setStyle("-fx-font-size: 19px; -fx-font-weight: 800;");
        hLeft.getChildren().addAll(k, hTitle);
        HBox.setHgrow(hLeft, Priority.ALWAYS);
        hdr.getChildren().addAll(hLeft, UiHelper.statusBadge(t.getStatus(), p));

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);

        List<Team> tTeams = ws.getTeams().stream().filter(tm -> t.getId().equals(tm.getTournamentId())).toList();
        List<MatchFixture> tMatches = ws.getMatches().stream().filter(m -> t.getId().equals(m.getTournamentId())).toList();
        Venue venue = ws.getVenues().stream().filter(v -> v.getId().equals(t.getVenueId())).findFirst().orElse(null);
        long done = tMatches.stream().filter(m -> "Completed".equals(m.getStatus())).count();

        VBox ovTab = new VBox(14);
        ovTab.setPadding(new Insets(14, 4, 4, 4));
        Label desc = new Label(t.getDescription() == null || t.getDescription().isBlank() ? "Tournament workspace." : t.getDescription());
        desc.setWrapText(true);
        desc.setStyle("-fx-text-fill: " + p.textSecondary() + ";");
        VBox checklist = new VBox(7);
        checklist.getStyleClass().add("card-elevated");
        checklist.getChildren().addAll(
            new Label((venue != null ? "✅ " : "⚠ ") + "Primary Venue: " + (venue != null ? venue.getName() : "Unassigned")),
            new Label((tTeams.size() >= 2 ? "✅ " : "⚠ ") + "Teams Registered: " + tTeams.size() + " of " + t.getMaxTeams()),
            new Label((!tMatches.isEmpty() ? "✅ " : "⚠ ") + "Fixtures Scheduled: " + tMatches.size() + " (" + done + " completed)"),
            new Label("📅 Window: " + t.getStartDate() + " – " + t.getEndDate())
        );
        HBox quickBtns = new HBox(10);
        Button openBr = new Button("Open Interactive Bracket"); openBr.getStyleClass().add("btn-primary");
        openBr.setOnAction(e -> { dlg.close(); ctx.setSelectedBracketTournamentId(t.getId()); ctx.navigateTo("brackets"); });
        Button editBtn = new Button("Edit Settings"); editBtn.getStyleClass().add("btn-secondary");
        editBtn.setDisable(!ctx.service().canEdit());
        editBtn.setOnAction(e -> { dlg.close(); openTournamentWizard(ctx, t.getId()); });
        quickBtns.getChildren().addAll(openBr, editBtn);
        ovTab.getChildren().addAll(desc, checklist, quickBtns);

        VBox tmTab = new VBox(8);
        tmTab.setPadding(new Insets(12, 4, 4, 4));
        for (Team tm : tTeams) {
            HBox row = new HBox(10, UiHelper.teamBadge(tm, 28), new Label(tm.getName() + "  ·  Capt: " + tm.getCaptain()));
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("card-elevated");
            tmTab.getChildren().add(row);
        }
        if (tTeams.isEmpty()) tmTab.getChildren().add(new Label("No teams assigned yet."));

        VBox fxTab = new VBox(8);
        fxTab.setPadding(new Insets(12, 4, 4, 4));
        for (MatchFixture m : tMatches) {
            Team a = ws.getTeams().stream().filter(x -> x.getId().equals(m.getTeamAId())).findFirst().orElse(null);
            Team b = ws.getTeams().stream().filter(x -> x.getId().equals(m.getTeamBId())).findFirst().orElse(null);
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("card-elevated");
            String mid = "Scheduled".equals(m.getStatus()) ? " vs " : " " + m.getScoreA() + "–" + m.getScoreB() + " ";
            Label lbl = new Label((a != null ? a.getName() : "TBD") + mid + (b != null ? b.getName() : "TBD"));
            HBox.setHgrow(lbl, Priority.ALWAYS);
            Button scBtn = new Button("Score"); scBtn.getStyleClass().add("btn-secondary");
            scBtn.setOnAction(e -> { dlg.close(); ctx.setSelectedLiveMatchId(m.getId()); ctx.navigateTo("live"); });
            row.getChildren().addAll(lbl, UiHelper.statusBadge(m.getStatus(), p), scBtn);
            fxTab.getChildren().add(row);
        }
        if (tMatches.isEmpty()) fxTab.getChildren().add(new Label("No fixtures scheduled yet."));

        VBox stTab = new VBox(8);
        stTab.setPadding(new Insets(12, 4, 4, 4));
        List<StandingRow> rows = ctx.service().computeStandings(t.getId(), "points", "desc");
        for (int i = 0; i < rows.size(); i++) {
            StandingRow r = rows.get(i);
            HBox row = new HBox(12, new Label("#" + (i + 1)), UiHelper.teamBadge(r.getTeam(), 24), new Label(r.getTeam().getName()));
            Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
            Label pts = new Label(r.getWon() + "W " + r.getDrawn() + "D " + r.getLost() + "L  ·  " + r.getPoints() + " PTS");
            pts.setStyle("-fx-font-weight: 800; -fx-text-fill: " + p.accent() + ";");
            row.getChildren().addAll(sp, pts);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("card-elevated");
            stTab.getChildren().add(row);
        }

        tabs.getTabs().addAll(
            new Tab("Readiness & Overview", new ScrollPane(ovTab) {{ setFitToWidth(true); }}),
            new Tab("Teams (" + tTeams.size() + ")", new ScrollPane(tmTab) {{ setFitToWidth(true); }}),
            new Tab("Fixtures (" + tMatches.size() + ")", new ScrollPane(fxTab) {{ setFitToWidth(true); }}),
            new Tab("Standings", new ScrollPane(stTab) {{ setFitToWidth(true); }})
        );

        Button close = new Button("Close"); close.getStyleClass().add("btn-secondary");
        close.setOnAction(e -> dlg.close());
        HBox ftr = new HBox(close); ftr.setAlignment(Pos.CENTER_RIGHT);

        root.getChildren().addAll(hdr, tabs, ftr);
        showStyledDialog(ctx, dlg, root);
    }

    // ---------- 3. Team Modal & Club Dossier ----------
    public static void openTeamModal(DesktopContext ctx, String editId) {
        ArenaService svc = ctx.service();
        if (!svc.canEdit()) { ctx.toast("Admin or Manager role required.", "info", false); return; }
        WorkspaceSnapshot ws = svc.getWorkspace();
        Team existing = editId == null ? null : ws.getTeams().stream().filter(t -> t.getId().equals(editId)).findFirst().orElse(null);

        Stage dlg = createDialogStage(ctx, existing != null ? "Edit Team" : "Register Team", 500, 420);
        ThemeManager.ThemePalette p = ctx.palette();
        VBox root = new VBox(12);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: " + p.bgSurface() + ";");

        Label hdr = new Label(existing != null ? "Edit Team" : "Register Team");
        hdr.setStyle("-fx-font-size: 17px; -fx-font-weight: 800;");

        TextField nameIn = new TextField(existing != null ? existing.getName() : "");
        TextField shortIn = new TextField(existing != null ? existing.getShortCode() : "");
        TextField capIn = new TextField(existing != null ? existing.getCaptain() : "");
        ComboBox<String> sportBox = new ComboBox<>();
        ws.getSports().forEach(s -> sportBox.getItems().add(s.getName()));
        sportBox.setValue(existing != null ? existing.getSport() : ws.getSports().get(0).getName());

        ComboBox<Tournament> tourneyBox = new ComboBox<>();
        Tournament none = new Tournament("", "Unassigned", "", "", "", "", "", "", 0, "", false, "");
        tourneyBox.getItems().add(none);
        tourneyBox.getItems().addAll(ws.getTournaments());
        tourneyBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Tournament t) { return t == null ? "Unassigned" : t.getName(); }
            @Override public Tournament fromString(String s) { return null; }
        });
        tourneyBox.setValue(none);
        if (existing != null && existing.getTournamentId() != null) {
            ws.getTournaments().stream().filter(t -> t.getId().equals(existing.getTournamentId())).findFirst().ifPresent(tourneyBox::setValue);
        }

        final String[] selectedColor = { existing != null ? existing.getColor() : TEAM_COLORS[0] };
        HBox colorRow = new HBox(8);
        Runnable[] paintSwatches = new Runnable[1];
        paintSwatches[0] = () -> {
            colorRow.getChildren().clear();
            for (String c : TEAM_COLORS) {
                Region sw = new Region();
                sw.setMinSize(26, 26); sw.setMaxSize(26, 26);
                boolean act = c.equalsIgnoreCase(selectedColor[0]);
                sw.setStyle("-fx-background-color: " + c + "; -fx-background-radius: 7; -fx-border-radius: 7; -fx-border-width: 2; -fx-border-color: " + (act ? p.textPrimary() : "transparent") + "; -fx-cursor: hand;");
                sw.setOnMouseClicked(e -> { selectedColor[0] = c; paintSwatches[0].run(); });
                colorRow.getChildren().add(sw);
            }
        };
        paintSwatches[0].run();

        Label err = new Label(); err.setStyle("-fx-text-fill: " + p.danger() + ";");
        Button cancel = new Button("Cancel"); cancel.getStyleClass().add("btn-ghost"); cancel.setOnAction(e -> dlg.close());
        Button save = new Button(existing != null ? "Save Changes" : "Register Team"); save.getStyleClass().add("btn-primary");
        save.setOnAction(e -> {
            try {
                Team input = new Team(
                    existing != null ? existing.getId() : null,
                    nameIn.getText(), shortIn.getText(), selectedColor[0],
                    sportBox.getValue(), capIn.getText(),
                    tourneyBox.getValue() != null ? tourneyBox.getValue().getId() : ""
                );
                svc.saveTeam(input);
                dlg.close(); ctx.refreshChrome(); ctx.refreshPage();
                ctx.toast((existing != null ? "Updated " : "Registered ") + input.getName(), "success", false);
            } catch (RuntimeException ex) { err.setText(ex.getMessage()); }
        });

        HBox ftr = new HBox(10, cancel, save); ftr.setAlignment(Pos.CENTER_RIGHT);
        root.getChildren().addAll(hdr, new Label("Team Name *"), nameIn, new Label("Short Code (max 4) *"), shortIn,
            new Label("Captain *"), capIn, new Label("Sport"), sportBox, new Label("Tournament"), tourneyBox,
            new Label("Club Color"), colorRow, err, ftr);
        showStyledDialog(ctx, dlg, root);
    }

    public static void openTeamDossier(DesktopContext ctx, String teamId) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        Team tm = ws.getTeams().stream().filter(t -> t.getId().equals(teamId)).findFirst().orElse(null);
        if (tm == null) return;
        Stage dlg = createDialogStage(ctx, tm.getName() + " — Club Dossier", 520, 480);
        ThemeManager.ThemePalette p = ctx.palette();
        VBox root = new VBox(14);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: " + p.bgSurface() + ";");

        HBox hdr = new HBox(12, UiHelper.teamBadge(tm, 42), new VBox(2,
            new Label(tm.getName()) {{ setStyle("-fx-font-size: 18px; -fx-font-weight: 800;"); }},
            new Label(tm.getSport() + " · Captain: " + tm.getCaptain()) {{ setStyle("-fx-text-fill: " + p.textSecondary() + ";"); }}
        ));
        hdr.setAlignment(Pos.CENTER_LEFT);

        List<Player> roster = ws.getPlayers().stream().filter(pl -> tm.getId().equals(pl.getTeamId())).toList();
        List<MatchFixture> matches = ws.getMatches().stream().filter(m -> tm.getId().equals(m.getTeamAId()) || tm.getId().equals(m.getTeamBId())).toList();

        VBox list = new VBox(8);
        list.getChildren().add(new Label("Registered Roster (" + roster.size() + ")") {{ setStyle("-fx-font-weight: 800;"); }});
        for (Player pl : roster) {
            HBox r = new HBox(10, new Label(pl.getName() + " · " + pl.getPosition()), new Region(), new Label("#" + (pl.getJersey().isEmpty() ? "—" : pl.getJersey())));
            HBox.setHgrow(r.getChildren().get(1), Priority.ALWAYS);
            r.getStyleClass().add("card-elevated");
            list.getChildren().add(r);
        }
        if (roster.isEmpty()) list.getChildren().add(new Label("No players on this roster yet."));

        list.getChildren().add(new Label("Fixtures (" + matches.size() + ")") {{ setStyle("-fx-font-weight: 800; -fx-padding: 8 0 0 0;"); }});
        for (MatchFixture m : matches) {
            String oppId = tm.getId().equals(m.getTeamAId()) ? m.getTeamBId() : m.getTeamAId();
            Team opp = ws.getTeams().stream().filter(x -> x.getId().equals(oppId)).findFirst().orElse(null);
            HBox r = new HBox(10, new Label("vs " + (opp != null ? opp.getName() : "TBD") + " (" + m.getDate() + ")"), new Region(), UiHelper.statusBadge(m.getStatus(), p));
            HBox.setHgrow(r.getChildren().get(1), Priority.ALWAYS);
            r.setAlignment(Pos.CENTER_LEFT);
            r.getStyleClass().add("card-elevated");
            list.getChildren().add(r);
        }

        ScrollPane sp = new ScrollPane(list); sp.setFitToWidth(true); VBox.setVgrow(sp, Priority.ALWAYS);
        Button close = new Button("Close"); close.getStyleClass().add("btn-secondary"); close.setOnAction(e -> dlg.close());
        Button edit = new Button("Edit Club"); edit.getStyleClass().add("btn-primary"); edit.setDisable(!ctx.service().canEdit());
        edit.setOnAction(e -> { dlg.close(); openTeamModal(ctx, tm.getId()); });
        HBox ftr = new HBox(10, close, edit); ftr.setAlignment(Pos.CENTER_RIGHT);

        root.getChildren().addAll(hdr, sp, ftr);
        showStyledDialog(ctx, dlg, root);
    }

    // ---------- 4. Player Modal & Athlete Drawer ----------
    public static void openPlayerModal(DesktopContext ctx, String editId) {
        ArenaService svc = ctx.service();
        if (!svc.canEdit()) { ctx.toast("Admin or Manager role required.", "info", false); return; }
        WorkspaceSnapshot ws = svc.getWorkspace();
        Player existing = editId == null ? null : ws.getPlayers().stream().filter(pl -> pl.getId().equals(editId)).findFirst().orElse(null);

        Stage dlg = createDialogStage(ctx, existing != null ? "Edit Player" : "Add Player", 480, 410);
        ThemeManager.ThemePalette p = ctx.palette();
        VBox root = new VBox(11);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: " + p.bgSurface() + ";");

        TextField nameIn = new TextField(existing != null ? existing.getName() : "");
        ComboBox<Team> teamBox = new ComboBox<>();
        Team none = new Team("", "Unassigned", "", "#475569", "", "", "");
        teamBox.getItems().add(none);
        teamBox.getItems().addAll(ws.getTeams());
        teamBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Team t) { return t == null ? "Unassigned" : t.getName(); }
            @Override public Team fromString(String s) { return null; }
        });
        teamBox.setValue(none);
        if (existing != null) ws.getTeams().stream().filter(t -> t.getId().equals(existing.getTeamId())).findFirst().ifPresent(teamBox::setValue);

        ComboBox<String> sportBox = new ComboBox<>();
        ws.getSports().forEach(s -> sportBox.getItems().add(s.getName()));
        sportBox.setValue(existing != null ? existing.getSport() : ws.getSports().get(0).getName());
        teamBox.setOnAction(e -> {
            if (teamBox.getValue() != null && !teamBox.getValue().getSport().isBlank()) {
                sportBox.setValue(teamBox.getValue().getSport());
            }
        });

        TextField posIn = new TextField(existing != null ? existing.getPosition() : "Forward");
        TextField jerseyIn = new TextField(existing != null ? existing.getJersey() : "");
        ComboBox<String> statusBox = new ComboBox<>();
        statusBox.getItems().addAll("Verified", "Pending");
        statusBox.setValue(existing != null ? existing.getStatus() : "Verified");

        Label err = new Label(); err.setStyle("-fx-text-fill: " + p.danger() + ";");
        Button cancel = new Button("Cancel"); cancel.getStyleClass().add("btn-ghost"); cancel.setOnAction(e -> dlg.close());
        Button save = new Button(existing != null ? "Save Changes" : "Add Player"); save.getStyleClass().add("btn-primary");
        save.setOnAction(e -> {
            try {
                Player input = new Player(
                    existing != null ? existing.getId() : null,
                    nameIn.getText(),
                    teamBox.getValue() != null ? teamBox.getValue().getId() : "",
                    sportBox.getValue(),
                    jerseyIn.getText(),
                    posIn.getText(),
                    statusBox.getValue()
                );
                svc.savePlayer(input);
                dlg.close(); ctx.refreshChrome(); ctx.refreshPage();
                ctx.toast((existing != null ? "Updated " : "Added ") + input.getName(), "success", false);
            } catch (RuntimeException ex) { err.setText(ex.getMessage()); }
        });

        HBox ftr = new HBox(10, cancel, save); ftr.setAlignment(Pos.CENTER_RIGHT);
        root.getChildren().addAll(
            new Label(existing != null ? "Edit Player" : "Add Player") {{ setStyle("-fx-font-size:17px; -fx-font-weight:800;"); }},
            new Label("Full Name *"), nameIn,
            new Label("Team"), teamBox,
            new Label("Sport"), sportBox,
            new Label("Position / Role"), posIn,
            new Label("Jersey #"), jerseyIn,
            new Label("Status"), statusBox,
            err, ftr
        );
        showStyledDialog(ctx, dlg, root);
    }

    public static void openAthleteDrawer(DesktopContext ctx, String playerId) {
        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        Player pl = ws.getPlayers().stream().filter(x -> x.getId().equals(playerId)).findFirst().orElse(null);
        if (pl == null) return;
        Team tm = ws.getTeams().stream().filter(t -> t.getId().equals(pl.getTeamId())).findFirst().orElse(null);

        Stage dlg = createDialogStage(ctx, pl.getName() + " — Athlete Profile", 420, 320);
        ThemeManager.ThemePalette p = ctx.palette();
        VBox root = new VBox(14);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: " + p.bgSurface() + ";");

        HBox card = new HBox(12);
        card.getStyleClass().add("card-elevated");
        card.setAlignment(Pos.CENTER_LEFT);
        Label num = new Label("#" + (pl.getJersey().isEmpty() ? "—" : pl.getJersey()));
        num.setStyle("-fx-font-size: 22px; -fx-font-weight: 900; -fx-text-fill: " + p.accent() + ";");
        VBox info = new VBox(2,
            new Label(pl.getName()) {{ setStyle("-fx-font-size: 17px; -fx-font-weight: 800;"); }},
            new Label(pl.getSport() + " · " + pl.getPosition()) {{ setStyle("-fx-text-fill: " + p.textSecondary() + ";"); }}
        );
        HBox.setHgrow(info, Priority.ALWAYS);
        card.getChildren().addAll(info, num);

        HBox clubRow = new HBox(new Label("Club"), new Region(), new Label(tm != null ? tm.getName() : "Unassigned"));
        HBox.setHgrow(clubRow.getChildren().get(1), Priority.ALWAYS);
        HBox stRow = new HBox(new Label("Verification"), new Region(), UiHelper.statusBadge(pl.getStatus(), p));
        HBox.setHgrow(stRow.getChildren().get(1), Priority.ALWAYS);

        Button verifyBtn = new Button("Approve & Verify Athlete");
        verifyBtn.getStyleClass().add("btn-primary");
        verifyBtn.setVisible("Pending".equals(pl.getStatus()) && ctx.service().canEdit());
        verifyBtn.setOnAction(e -> {
            ctx.service().verifyPlayer(pl.getId());
            dlg.close(); ctx.refreshChrome(); ctx.refreshPage();
            ctx.toast(pl.getName() + " verified!", "success", false);
        });

        Button close = new Button("Close"); close.getStyleClass().add("btn-secondary"); close.setOnAction(e -> dlg.close());
        Button edit = new Button("Edit"); edit.getStyleClass().add("btn-primary"); edit.setDisable(!ctx.service().canEdit());
        edit.setOnAction(e -> { dlg.close(); openPlayerModal(ctx, pl.getId()); });
        HBox ftr = new HBox(10, close, edit); ftr.setAlignment(Pos.CENTER_RIGHT);

        root.getChildren().addAll(card, clubRow, stRow, verifyBtn, ftr);
        showStyledDialog(ctx, dlg, root);
    }

    // ---------- 5. Match Scheduling & Smart Scheduler ----------
    public static void openMatchModal(DesktopContext ctx) {
        ArenaService svc = ctx.service();
        if (!svc.canEdit()) { ctx.toast("Admin or Manager role required.", "info", false); return; }
        WorkspaceSnapshot ws = svc.getWorkspace();

        Stage dlg = createDialogStage(ctx, "Schedule Match", 520, 440);
        ThemeManager.ThemePalette p = ctx.palette();
        VBox root = new VBox(12);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: " + p.bgSurface() + ";");

        ComboBox<Tournament> tBox = new ComboBox<>();
        tBox.getItems().addAll(ws.getTournaments());
        tBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Tournament t) { return t == null ? "" : t.getName() + " (" + t.getSport() + ")"; }
            @Override public Tournament fromString(String s) { return null; }
        });
        if (!ws.getTournaments().isEmpty()) tBox.getSelectionModel().selectFirst();

        ComboBox<Team> aBox = new ComboBox<>(), bBox = new ComboBox<>();
        javafx.util.StringConverter<Team> tmConv = new javafx.util.StringConverter<>() {
            @Override public String toString(Team t) { return t == null ? "" : t.getName(); }
            @Override public Team fromString(String s) { return null; }
        };
        aBox.setConverter(tmConv); bBox.setConverter(tmConv);
        Runnable fillTeams = () -> {
            Tournament sel = tBox.getValue();
            List<Team> pool = sel == null ? ws.getTeams() : ws.getTeams().stream().filter(tm -> sel.getId().equals(tm.getTournamentId())).toList();
            if (pool.size() < 2) pool = ws.getTeams();
            aBox.getItems().setAll(pool);
            bBox.getItems().setAll(pool);
            if (!pool.isEmpty()) aBox.getSelectionModel().select(0);
            if (pool.size() > 1) bBox.getSelectionModel().select(1);
        };
        fillTeams.run();
        tBox.setOnAction(e -> fillTeams.run());

        DatePicker dateIn = new DatePicker(LocalDate.of(2026, 12, 15));
        TextField timeIn = new TextField("18:30");
        TextField roundIn = new TextField("Group Stage");
        ComboBox<Venue> vBox = new ComboBox<>();
        vBox.getItems().addAll(ws.getVenues());
        vBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Venue v) { return v == null ? "" : v.getName() + " (" + v.getStatus() + ")"; }
            @Override public Venue fromString(String s) { return null; }
        });
        if (!ws.getVenues().isEmpty()) vBox.getSelectionModel().selectFirst();

        Label warn = new Label(); warn.setStyle("-fx-text-fill: " + p.warning() + ";"); warn.setWrapText(true);
        Runnable checkWarn = () -> {
            String vid = vBox.getValue() != null ? vBox.getValue().getId() : "";
            String d = dateIn.getValue() != null ? dateIn.getValue().toString() : "";
            warn.setText(svc.checkVenueConflict(vid, d, timeIn.getText().trim()));
        };
        checkWarn.run();
        vBox.setOnAction(e -> checkWarn.run());
        dateIn.setOnAction(e -> checkWarn.run());
        timeIn.textProperty().addListener((o, ov, nv) -> checkWarn.run());

        Label err = new Label(); err.setStyle("-fx-text-fill: " + p.danger() + ";");
        Button cancel = new Button("Cancel"); cancel.getStyleClass().add("btn-ghost"); cancel.setOnAction(e -> dlg.close());
        Button save = new Button("Schedule Match"); save.getStyleClass().add("btn-primary");
        save.setOnAction(e -> {
            try {
                MatchFixture m = new MatchFixture();
                m.setTournamentId(tBox.getValue() != null ? tBox.getValue().getId() : "");
                m.setTeamAId(aBox.getValue() != null ? aBox.getValue().getId() : "");
                m.setTeamBId(bBox.getValue() != null ? bBox.getValue().getId() : "");
                m.setDate(dateIn.getValue() != null ? dateIn.getValue().toString() : "2026-12-15");
                m.setTime(timeIn.getText().trim());
                m.setVenueId(vBox.getValue() != null ? vBox.getValue().getId() : "");
                m.setRound(roundIn.getText());
                svc.scheduleMatch(m);
                dlg.close(); ctx.refreshChrome(); ctx.refreshPage();
                ctx.toast("Match scheduled!", "success", false);
            } catch (RuntimeException ex) { err.setText(ex.getMessage()); }
        });

        HBox ftr = new HBox(10, cancel, save); ftr.setAlignment(Pos.CENTER_RIGHT);
        root.getChildren().addAll(
            new Label("Schedule Match") {{ setStyle("-fx-font-size:17px; -fx-font-weight:800;"); }},
            new Label("Tournament"), tBox,
            new HBox(10, new VBox(4, new Label("Team A"), aBox), new VBox(4, new Label("Team B"), bBox)),
            new HBox(10, new VBox(4, new Label("Date"), dateIn), new VBox(4, new Label("Time"), timeIn)),
            new HBox(10, new VBox(4, new Label("Venue"), vBox), new VBox(4, new Label("Round"), roundIn)),
            warn, err, ftr
        );
        showStyledDialog(ctx, dlg, root);
    }

    public static void openSmartSchedulerModal(DesktopContext ctx) {
        ArenaService svc = ctx.service();
        if (!svc.canEdit()) { ctx.toast("Admin or Manager role required.", "info", false); return; }
        WorkspaceSnapshot ws = svc.getWorkspace();

        Stage dlg = createDialogStage(ctx, "Smart Scheduling Assistant", 520, 400);
        ThemeManager.ThemePalette p = ctx.palette();
        VBox root = new VBox(12);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: " + p.bgSurface() + ";");

        ComboBox<Tournament> tBox = new ComboBox<>();
        tBox.getItems().addAll(ws.getTournaments());
        tBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Tournament t) { return t == null ? "" : t.getName(); }
            @Override public Tournament fromString(String s) { return null; }
        });
        if (!ws.getTournaments().isEmpty()) tBox.getSelectionModel().selectFirst();

        DatePicker startIn = new DatePicker(LocalDate.of(2026, 12, 16));
        ComboBox<Venue> vBox = new ComboBox<>();
        ws.getVenues().stream().filter(v -> !"Maintenance".equals(v.getStatus())).forEach(vBox.getItems()::add);
        vBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Venue v) { return v == null ? "" : v.getName(); }
            @Override public Venue fromString(String s) { return null; }
        });
        if (!vBox.getItems().isEmpty()) vBox.getSelectionModel().selectFirst();

        VBox previewBox = new VBox(4);
        previewBox.getStyleClass().add("card-elevated");
        Runnable updatePreview = () -> {
            previewBox.getChildren().clear();
            if (tBox.getValue() == null) return;
            List<List<Team>> pairs = svc.previewSmartPairings(tBox.getValue().getId());
            if (pairs.isEmpty()) {
                previewBox.getChildren().add(new Label("All registered teams are already paired (or fewer than 2 teams assigned)."));
            } else {
                previewBox.getChildren().add(new Label("Ready to schedule " + pairs.size() + " conflict-free fixture(s):") {{ setStyle("-fx-font-weight:700;"); }});
                for (int i = 0; i < pairs.size(); i++) {
                    previewBox.getChildren().add(new Label("• " + pairs.get(i).get(0).getName() + " vs " + pairs.get(i).get(1).getName()));
                }
            }
        };
        updatePreview.run();
        tBox.setOnAction(e -> updatePreview.run());

        Label err = new Label(); err.setStyle("-fx-text-fill: " + p.danger() + ";");
        Button cancel = new Button("Cancel"); cancel.getStyleClass().add("btn-ghost"); cancel.setOnAction(e -> dlg.close());
        Button run = new Button("Create Pairings"); run.getStyleClass().add("btn-primary");
        run.setOnAction(e -> {
            try {
                List<MatchFixture> created = svc.generateSmartFixtures(
                    tBox.getValue().getId(),
                    startIn.getValue() != null ? startIn.getValue().toString() : "2026-12-16",
                    vBox.getValue() != null ? vBox.getValue().getId() : ""
                );
                dlg.close(); ctx.refreshChrome(); ctx.refreshPage();
                ctx.toast("Created " + created.size() + " new fixture(s)!", "success", false);
            } catch (RuntimeException ex) { err.setText(ex.getMessage()); }
        });

        HBox ftr = new HBox(10, cancel, run); ftr.setAlignment(Pos.CENTER_RIGHT);
        root.getChildren().addAll(
            new Label("Smart Scheduling Assistant") {{ setStyle("-fx-font-size:17px; -fx-font-weight:800;"); }},
            new Label("Automatically detects unplayed matchups and avoids venue clashes.") {{ setStyle("-fx-text-fill:" + p.textSecondary() + ";"); setWrapText(true); }},
            new Label("Tournament"), tBox,
            new HBox(10, new VBox(4, new Label("First Match Date"), startIn), new VBox(4, new Label("Preferred Venue"), vBox)),
            previewBox, err, ftr
        );
        showStyledDialog(ctx, dlg, root);
    }

    // ---------- 6. Venue & Custom Sport Modals ----------
    public static void openVenueModal(DesktopContext ctx) {
        ArenaService svc = ctx.service();
        if (!svc.canEdit()) { ctx.toast("Admin or Manager role required.", "info", false); return; }
        Stage dlg = createDialogStage(ctx, "Add Venue", 440, 340);
        ThemeManager.ThemePalette p = ctx.palette();
        VBox root = new VBox(11);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: " + p.bgSurface() + ";");

        TextField nameIn = new TextField(); nameIn.setPromptText("e.g. Riverside Sports Park");
        TextField locIn = new TextField(); locIn.setPromptText("e.g. North Sector");
        TextField capIn = new TextField("2500");
        ComboBox<String> stBox = new ComboBox<>();
        stBox.getItems().addAll("Available", "In Use", "Maintenance");
        stBox.setValue("Available");
        Label err = new Label(); err.setStyle("-fx-text-fill: " + p.danger() + ";");

        Button cancel = new Button("Cancel"); cancel.getStyleClass().add("btn-ghost"); cancel.setOnAction(e -> dlg.close());
        Button save = new Button("Add Venue"); save.getStyleClass().add("btn-primary");
        save.setOnAction(e -> {
            try {
                int cap = Integer.parseInt(capIn.getText().trim());
                svc.addVenue(new Venue(null, nameIn.getText(), locIn.getText(), cap, List.of("Football", "Basketball"), stBox.getValue()));
                dlg.close(); ctx.refreshChrome(); ctx.refreshPage();
                ctx.toast("Added venue \"" + nameIn.getText().trim() + "\"!", "success", false);
            } catch (NumberFormatException nfe) {
                err.setText("Capacity must be a valid number.");
            } catch (RuntimeException ex) { err.setText(ex.getMessage()); }
        });

        HBox ftr = new HBox(10, cancel, save); ftr.setAlignment(Pos.CENTER_RIGHT);
        root.getChildren().addAll(
            new Label("Add Venue") {{ setStyle("-fx-font-size:17px; -fx-font-weight:800;"); }},
            new Label("Venue Name *"), nameIn, new Label("Location *"), locIn,
            new Label("Capacity"), capIn, new Label("Status"), stBox, err, ftr
        );
        showStyledDialog(ctx, dlg, root);
    }

    public static void openCustomSportModal(DesktopContext ctx, Runnable onAdded) {
        ArenaService svc = ctx.service();
        Stage dlg = createDialogStage(ctx, "Add Custom Sport", 420, 300);
        ThemeManager.ThemePalette p = ctx.palette();
        VBox root = new VBox(11);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: " + p.bgSurface() + ";");

        TextField nameIn = new TextField(); nameIn.setPromptText("e.g. Kabaddi, Table Tennis, Hockey");
        TextField unitIn = new TextField("Points");
        TextField incIn = new TextField("1, 2");
        Label err = new Label(); err.setStyle("-fx-text-fill: " + p.danger() + ";");

        Button cancel = new Button("Cancel"); cancel.getStyleClass().add("btn-ghost"); cancel.setOnAction(e -> dlg.close());
        Button save = new Button("Add Sport"); save.getStyleClass().add("btn-primary");
        save.setOnAction(e -> {
            try {
                List<Integer> incs = new ArrayList<>();
                for (String s : incIn.getText().split(",")) {
                    try { int v = Integer.parseInt(s.trim()); if (v > 0) incs.add(v); } catch (NumberFormatException ignored) {}
                }
                svc.addCustomSport(nameIn.getText(), unitIn.getText(), incs);
                dlg.close(); ctx.refreshChrome();
                ctx.toast("Added sport \"" + nameIn.getText().trim() + "\"!", "success", false);
                if (onAdded != null) onAdded.run();
            } catch (RuntimeException ex) { err.setText(ex.getMessage()); }
        });

        HBox ftr = new HBox(10, cancel, save); ftr.setAlignment(Pos.CENTER_RIGHT);
        root.getChildren().addAll(
            new Label("Add Custom Sport") {{ setStyle("-fx-font-size:17px; -fx-font-weight:800;"); }},
            new Label("Sport Name *"), nameIn, new Label("Score Unit"), unitIn, new Label("Increments (comma-separated)"), incIn, err, ftr
        );
        showStyledDialog(ctx, dlg, root);
    }

    // ---------- 7. Command Palette (Ctrl+K) ----------
    public static void openCommandPalette(DesktopContext ctx) {
        Stage dlg = createDialogStage(ctx, "Command Search (Ctrl+K)", 560, 400);
        ThemeManager.ThemePalette p = ctx.palette();
        VBox root = new VBox(10);
        root.setPadding(new Insets(16));
        root.setStyle("-fx-background-color: " + p.bgSurface() + ";");

        TextField search = new TextField();
        search.setPromptText("Search tournaments, teams, players, venues, or commands...");
        ListView<CommandEntry> listView = new ListView<>();
        listView.setStyle("-fx-background-color: " + p.bgElevated() + ";");
        VBox.setVgrow(listView, Priority.ALWAYS);

        WorkspaceSnapshot ws = ctx.service().getWorkspace();
        Runnable refreshHits = () -> {
            String term = search.getText().trim().toLowerCase();
            List<CommandEntry> hits = new ArrayList<>();
            List<CommandEntry> actions = List.of(
                new CommandEntry("Create New Tournament", "Action", () -> { dlg.close(); ctx.openTournamentWizard(null); }),
                new CommandEntry("Open Live Match Control Room", "Action", () -> { dlg.close(); ctx.navigateTo("live"); }),
                new CommandEntry("Launch Smart Scheduling Assistant", "Action", () -> { dlg.close(); ctx.openSmartSchedulerModal(); }),
                new CommandEntry("Export Standings CSV", "Action", () -> { dlg.close(); ctx.exportStandingsCsv("All"); })
            );
            for (CommandEntry a : actions) if (term.isEmpty() || a.label.toLowerCase().contains(term)) hits.add(a);
            if (!term.isEmpty()) {
                for (Tournament t : ws.getTournaments()) if (t.getName().toLowerCase().contains(term)) hits.add(new CommandEntry(t.getName(), "Tournament", () -> { dlg.close(); ctx.openTournamentWorkspace(t.getId()); }));
                for (Team tm : ws.getTeams()) if (tm.getName().toLowerCase().contains(term)) hits.add(new CommandEntry(tm.getName(), "Team", () -> { dlg.close(); ctx.setTeamsQueryFilter(tm.getName()); ctx.navigateTo("teams"); }));
                for (Player pl : ws.getPlayers()) if (pl.getName().toLowerCase().contains(term)) hits.add(new CommandEntry(pl.getName(), "Player", () -> { dlg.close(); ctx.openAthleteDrawer(pl.getId()); }));
                for (Venue v : ws.getVenues()) if (v.getName().toLowerCase().contains(term)) hits.add(new CommandEntry(v.getName(), "Venue", () -> { dlg.close(); ctx.navigateTo("venues"); }));
            }
            listView.getItems().setAll(hits);
            if (!hits.isEmpty()) listView.getSelectionModel().selectFirst();
        };
        refreshHits.run();
        search.textProperty().addListener((o, ov, nv) -> refreshHits.run());
        listView.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(CommandEntry item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setGraphic(null); }
                else {
                    HBox row = new HBox(new Label(item.label), new Region(), new Label("[" + item.type + "]") {{ setStyle("-fx-text-fill:" + p.accent() + "; -fx-font-weight:700;"); }});
                    HBox.setHgrow(row.getChildren().get(1), Priority.ALWAYS);
                    setGraphic(row);
                }
            }
        });
        listView.setOnMouseClicked(e -> {
            if (e.getClickCount() >= 1 && listView.getSelectionModel().getSelectedItem() != null) {
                listView.getSelectionModel().getSelectedItem().action.run();
            }
        });
        search.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER && listView.getSelectionModel().getSelectedItem() != null) {
                listView.getSelectionModel().getSelectedItem().action.run();
            } else if (e.getCode() == KeyCode.ESCAPE) {
                dlg.close();
            }
        });

        root.getChildren().addAll(search, listView);
        showStyledDialog(ctx, dlg, root);
    }

    private record CommandEntry(String label, String type, Runnable action) {}

    private static LocalDate parseDate(String iso, LocalDate fallback) {
        try { return (iso == null || iso.isBlank()) ? fallback : LocalDate.parse(iso); }
        catch (Exception e) { return fallback; }
    }
}
