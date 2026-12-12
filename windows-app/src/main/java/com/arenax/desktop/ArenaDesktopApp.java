package com.arenax.desktop;

import com.arenax.core.api.ArenaHttpServer;
import com.arenax.core.model.*;
import com.arenax.core.service.ArenaService;
import com.arenax.desktop.views.*;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Main ARENA X JavaFX Windows Desktop Application integrating the SQLite-backed
 * ArenaService, embedded ArenaHttpServer, all 11 functional modules, and the 4 visual worlds.
 */
public class ArenaDesktopApp extends Application implements DesktopContext {

    private static final List<String[]> NAV_ITEMS = List.of(
        new String[]{"overview", "Overview"},
        new String[]{"tournaments", "Tournaments"},
        new String[]{"teams", "Teams"},
        new String[]{"players", "Players"},
        new String[]{"matches", "Fixtures"},
        new String[]{"live", "Live"},
        new String[]{"brackets", "Brackets"},
        new String[]{"leaderboards", "Leaderboards"},
        new String[]{"venues", "Venues"},
        new String[]{"reports", "Reports"},
        new String[]{"settings", "Settings"}
    );

    private ArenaService service;
    private ArenaHttpServer httpServer;
    private Stage primaryStage;
    private Scene mainScene;

    private VBox chromeHeader;
    private HBox masthead;
    private HBox railBar;
    private ScrollPane contentScroll;
    private StackPane rootOverlay;
    private VBox toastStack;

    private Button liveTickerBtn;
    private Label liveTickerLbl;
    private MenuButton createMenuBtn;
    private MenuButton notifMenuBtn;
    private MenuButton accountMenuBtn;
    private final Map<String, Button> worldButtons = new LinkedHashMap<>();

    private String currentPage = "overview";
    private String selectedLiveMatchId = null;
    private String selectedBracketTournamentId = "t1";
    private String playerStatusFilter = "All";
    private String teamsQueryFilter = "";
    private boolean courtsideFocus = false;

    @Override
    public void init() {
        this.service = new ArenaService();
        try {
            this.httpServer = new ArenaHttpServer(this.service, 8085);
            this.httpServer.start();
        } catch (Exception ignored) {}
    }

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        stage.setTitle("ARENA X — Sports Tournament Operating System");
        stage.setMinWidth(1040);
        stage.setMinHeight(700);
        loadWindowIcons(stage);

        BorderPane shell = new BorderPane();
        chromeHeader = buildChromeHeader();
        shell.setTop(chromeHeader);

        contentScroll = new ScrollPane();
        contentScroll.setFitToWidth(true);
        contentScroll.setStyle("-fx-background-color: transparent; -fx-padding: 20 28 36 28;");
        shell.setCenter(contentScroll);

        toastStack = new VBox(8);
        toastStack.setPickOnBounds(false);
        toastStack.setAlignment(Pos.BOTTOM_RIGHT);
        toastStack.setPadding(new Insets(0, 22, 22, 0));

        rootOverlay = new StackPane(shell, toastStack);
        mainScene = new Scene(rootOverlay, 1360, 840);
        registerShortcuts(mainScene);

        stage.setScene(mainScene);
        refreshChrome();
        refreshPage();
        stage.show();

        // Optional automated screenshot verification mode (--capture-screenshots=<dir>)
        String capDir = getParameters().getNamed().get("capture-screenshots");
        if (capDir != null && !capDir.isBlank()) {
            runAutomatedScreenshotCapture(Path.of(capDir));
        }
    }

    @Override
    public void stop() {
        LiveControlView.stopTimer();
        if (httpServer != null) {
            httpServer.stop();
        }
    }

    private void loadWindowIcons(Stage stage) {
        for (String res : List.of("/assets/arenax_512.png", "/assets/arenax_256.png", "/assets/arenax_128.png", "/assets/arenax_64.png", "/assets/arenax_32.png")) {
            try (InputStream in = ArenaDesktopApp.class.getResourceAsStream(res)) {
                if (in != null) stage.getIcons().add(new Image(in));
            } catch (Exception ignored) {}
        }
    }

    private VBox buildChromeHeader() {
        masthead = new HBox(12);
        masthead.getStyleClass().add("masthead");
        masthead.setAlignment(Pos.CENTER_LEFT);
        masthead.setPadding(new Insets(10, 24, 10, 24));

        // Brand mark using actual ARENA X icon
        HBox brand = new HBox(10);
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setStyle("-fx-cursor: hand;");
        brand.setOnMouseClicked(e -> navigateTo("overview"));
        try (InputStream in = ArenaDesktopApp.class.getResourceAsStream("/assets/arenax_64.png")) {
            if (in != null) {
                ImageView iv = new ImageView(new Image(in));
                iv.setFitWidth(34); iv.setFitHeight(34);
                brand.getChildren().add(iv);
            }
        } catch (Exception ignored) {}
        VBox brandTxt = new VBox(0,
            new Label("ARENA X") {{ setStyle("-fx-font-size: 14.5px; -fx-font-weight: 900;"); }},
            new Label("Tournament OS · Java + SQLite") {{ setStyle("-fx-font-size: 10.5px;"); }}
        );
        brand.getChildren().add(brandTxt);

        liveTickerLbl = new Label("LIVE");
        liveTickerBtn = new Button();
        liveTickerBtn.setGraphic(liveTickerLbl);
        liveTickerBtn.getStyleClass().add("btn-secondary");
        liveTickerBtn.setOnAction(e -> navigateTo("live"));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button cmdBtn = new Button("🔍 Command...   Ctrl+K");
        cmdBtn.getStyleClass().add("btn-secondary");
        cmdBtn.setOnAction(e -> Dialogs.openCommandPalette(this));

        HBox worldSwitcher = new HBox(3);
        worldSwitcher.setPadding(new Insets(3));
        worldSwitcher.setStyle("-fx-background-radius: 999; -fx-border-radius: 999;");
        for (String[] w : List.of(new String[]{"obsidian", "Obsidian"}, new String[]{"marble", "Alabaster"}, new String[]{"carbon", "Telemetry"}, new String[]{"championship", "Gala"})) {
            Button wb = new Button(w[1]);
            wb.getStyleClass().add("rail-pill");
            wb.setOnAction(e -> {
                service.setTheme(w[0]);
                refreshChrome();
                refreshPage();
                toast("Switched to " + w[1] + " visual world.", "info", false);
            });
            worldButtons.put(w[0], wb);
            worldSwitcher.getChildren().add(wb);
        }

        createMenuBtn = new MenuButton("+ Create");
        createMenuBtn.getStyleClass().add("btn-primary");
        MenuItem miT = new MenuItem("New Tournament"); miT.setOnAction(e -> openTournamentWizard(null));
        MenuItem miTm = new MenuItem("Register Team"); miTm.setOnAction(e -> openTeamModal(null));
        MenuItem miP = new MenuItem("Add Player"); miP.setOnAction(e -> openPlayerModal(null));
        MenuItem miM = new MenuItem("Schedule Match"); miM.setOnAction(e -> openMatchModal());
        MenuItem miV = new MenuItem("Add Venue"); miV.setOnAction(e -> openVenueModal());
        createMenuBtn.getItems().addAll(miT, miTm, miP, miM, miV);

        notifMenuBtn = new MenuButton("🔔");
        notifMenuBtn.getStyleClass().add("btn-secondary");

        accountMenuBtn = new MenuButton("AR · Alex Rivera");
        accountMenuBtn.getStyleClass().add("btn-secondary");

        masthead.getChildren().addAll(brand, liveTickerBtn, spacer, cmdBtn, worldSwitcher, createMenuBtn, notifMenuBtn, accountMenuBtn);

        railBar = new HBox(6);
        railBar.getStyleClass().add("rail-bar");
        railBar.setPadding(new Insets(7, 24, 7, 24));
        railBar.setAlignment(Pos.CENTER_LEFT);

        return new VBox(masthead, railBar);
    }

    private void registerShortcuts(Scene sc) {
        sc.getAccelerators().put(KeyCombination.keyCombination("Ctrl+K"), () -> Dialogs.openCommandPalette(this));
        sc.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE && courtsideFocus) {
                courtsideFocus = false;
                refreshChrome();
                refreshPage();
            } else if ("live".equals(currentPage) && !(sc.getFocusOwner() instanceof TextInputControl)) {
                if (e.getCode() == KeyCode.L) {
                    LiveControlView.toggleLock();
                    refreshPage();
                } else if (e.getCode() == KeyCode.Z && service.canUndo()) {
                    service.undoLastAction();
                    refreshChrome();
                    refreshPage();
                    toast("Previous score restored.", "info", false);
                }
            }
        });
    }

    @Override public ArenaService service() { return service; }
    @Override public Stage stage() { return primaryStage; }
    @Override public ThemeManager.ThemePalette palette() { return ThemeManager.getPalette(service.getSettings().getTheme()); }

    @Override
    public void navigateTo(String page) {
        if (!"live".equals(page) && "live".equals(currentPage)) {
            LiveControlView.stopTimer();
        }
        currentPage = page;
        refreshChrome();
        refreshPage();
        contentScroll.setVvalue(0);
    }

    @Override
    public void refreshChrome() {
        WorkspaceSnapshot ws = service.getWorkspace();
        AppSettings meta = ws.getMeta();
        ThemeManager.applyTheme(mainScene, meta.getTheme());
        ThemeManager.ThemePalette p = palette();

        chromeHeader.setVisible(!courtsideFocus);
        chromeHeader.setManaged(!courtsideFocus);

        for (var entry : worldButtons.entrySet()) {
            entry.getValue().getStyleClass().removeAll("rail-pill-active");
            if (entry.getKey().equals(meta.getTheme())) {
                entry.getValue().getStyleClass().add("rail-pill-active");
            }
        }

        MatchFixture liveM = ws.getMatches().stream().filter(m -> "Live".equals(m.getStatus())).findFirst().orElse(null);
        if (liveM != null) {
            Team a = ws.getTeams().stream().filter(t -> t.getId().equals(liveM.getTeamAId())).findFirst().orElse(null);
            Team b = ws.getTeams().stream().filter(t -> t.getId().equals(liveM.getTeamBId())).findFirst().orElse(null);
            liveTickerLbl.setText("● LIVE · " + (a != null ? a.getShortCode() : "TBD") + " " + liveM.getScoreA() + "–" + liveM.getScoreB() + " " + (b != null ? b.getShortCode() : "TBD"));
            liveTickerLbl.setStyle("-fx-text-fill: " + p.danger() + "; -fx-font-weight: 800; -fx-font-size: 12px;");
            liveTickerBtn.setVisible(true);
            liveTickerBtn.setManaged(true);
        } else {
            liveTickerBtn.setVisible(false);
            liveTickerBtn.setManaged(false);
        }

        long unread = ws.getNotifications().stream().filter(n -> !n.isRead()).count();
        notifMenuBtn.setText(unread > 0 ? "🔔 " + unread : "🔔");
        notifMenuBtn.getItems().clear();
        for (NotificationItem n : ws.getNotifications()) {
            MenuItem mi = new MenuItem((n.isRead() ? "" : "● ") + n.getTitle() + " — " + n.getDesc());
            mi.setOnAction(e -> { service.markNotificationRead(n.getId()); navigateTo(n.getPage()); });
            notifMenuBtn.getItems().add(mi);
        }
        MenuItem markAll = new MenuItem("Mark all notifications read");
        markAll.setOnAction(e -> { service.markAllNotificationsRead(); refreshChrome(); });
        notifMenuBtn.getItems().addAll(new SeparatorMenuItem(), markAll);

        String initials = meta.getUserName().isBlank() ? "AX" : Arrays.stream(meta.getUserName().trim().split("\\s+")).limit(2).map(s -> s.substring(0, 1).toUpperCase()).reduce("", String::concat);
        accountMenuBtn.setText(initials + " · " + meta.getUserName() + " (" + meta.getActiveRole() + ")");
        accountMenuBtn.getItems().clear();
        MenuItem miSet = new MenuItem("Settings & Permissions"); miSet.setOnAction(e -> navigateTo("settings"));
        MenuItem miExp = new MenuItem("Export Workspace JSON"); miExp.setOnAction(e -> exportWorkspaceJson());
        MenuItem miRst = new MenuItem("Reset Demo Data"); miRst.setOnAction(e -> confirmResetDemo());
        accountMenuBtn.getItems().addAll(miSet, miExp, new SeparatorMenuItem(), miRst);

        long liveCnt = ws.getMatches().stream().filter(m -> "Live".equals(m.getStatus())).count();
        railBar.getChildren().clear();
        for (String[] nav : NAV_ITEMS) {
            String label = nav[1] + ("live".equals(nav[0]) && liveCnt > 0 ? " (" + liveCnt + ")" : "");
            Button b = new Button(label);
            b.getStyleClass().add("rail-pill");
            if (nav[0].equals(currentPage)) b.getStyleClass().add("rail-pill-active");
            b.setOnAction(e -> navigateTo(nav[0]));
            railBar.getChildren().add(b);
        }
    }

    @Override
    public void refreshPage() {
        Node view = switch (currentPage) {
            case "tournaments" -> TournamentsView.build(this);
            case "teams" -> TeamsView.build(this);
            case "players" -> PlayersView.build(this);
            case "matches" -> MatchesView.build(this);
            case "live" -> LiveControlView.build(this);
            case "brackets" -> BracketsView.build(this);
            case "leaderboards" -> LeaderboardsView.build(this);
            case "venues" -> VenuesView.build(this);
            case "reports" -> ReportsView.build(this);
            case "settings" -> SettingsView.build(this);
            default -> OverviewView.build(this);
        };
        VBox wrapper = new VBox(view);
        wrapper.setMaxWidth(1440);
        contentScroll.setContent(wrapper);
    }

    @Override
    public void toast(String message, String type, boolean withUndo) {
        ThemeManager.ThemePalette p = palette();
        String accent = "error".equals(type) ? p.danger() : "info".equals(type) ? p.accent() : p.success();
        HBox box = new HBox(10);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMaxWidth(380);
        box.setPadding(new Insets(10, 14, 10, 14));
        box.setStyle("-fx-background-color:" + p.bgElevated() + "; -fx-border-color:" + p.borderDefault() + " " + p.borderDefault() + " " + p.borderDefault() + " " + accent + "; -fx-border-width: 1 1 1 4; -fx-border-radius:10; -fx-background-radius:10;");
        Label lbl = new Label(message); lbl.setWrapText(true);
        box.getChildren().add(lbl);
        if (withUndo && service.canUndo()) {
            Button ub = new Button("Undo"); ub.getStyleClass().add("btn-secondary");
            ub.setOnAction(e -> { service.undoLastAction(); toastStack.getChildren().remove(box); refreshChrome(); refreshPage(); toast("Previous change restored.", "info", false); });
            box.getChildren().add(ub);
        }
        toastStack.getChildren().add(box);
        PauseTransition pt = new PauseTransition(Duration.seconds(withUndo ? 5 : 3.2));
        pt.setOnFinished(e -> toastStack.getChildren().remove(box));
        pt.play();
    }

    @Override public void setSelectedLiveMatchId(String matchId) { this.selectedLiveMatchId = matchId; }
    @Override public String getSelectedLiveMatchId() { return selectedLiveMatchId; }
    @Override public void setSelectedBracketTournamentId(String tid) { this.selectedBracketTournamentId = tid; }
    @Override public String getSelectedBracketTournamentId() { return selectedBracketTournamentId; }
    @Override public void setPlayerStatusFilter(String status) { this.playerStatusFilter = status; }
    @Override public String getPlayerStatusFilter() { return playerStatusFilter; }
    @Override public void setTeamsQueryFilter(String query) { this.teamsQueryFilter = query == null ? "" : query; }
    @Override public String getTeamsQueryFilter() { return teamsQueryFilter; }
    @Override public void setCourtsideFocus(boolean focus) { this.courtsideFocus = focus; }
    @Override public boolean isCourtsideFocus() { return courtsideFocus; }

    @Override public void openTournamentWizard(String editId) { Dialogs.openTournamentWizard(this, editId); }
    @Override public void openTournamentWorkspace(String tid) { Dialogs.openTournamentWorkspace(this, tid); }
    @Override public void openTeamModal(String editId) { Dialogs.openTeamModal(this, editId); }
    @Override public void openTeamDossier(String teamId) { Dialogs.openTeamDossier(this, teamId); }
    @Override public void openPlayerModal(String editId) { Dialogs.openPlayerModal(this, editId); }
    @Override public void openAthleteDrawer(String playerId) { Dialogs.openAthleteDrawer(this, playerId); }
    @Override public void openMatchModal() { Dialogs.openMatchModal(this); }
    @Override public void openSmartSchedulerModal() { Dialogs.openSmartSchedulerModal(this); }
    @Override public void openVenueModal() { Dialogs.openVenueModal(this); }
    @Override public void openCustomSportModal(Runnable onAdded) { Dialogs.openCustomSportModal(this, onAdded); }

    @Override
    public void exportStandingsCsv(String tournamentId) {
        FileChooser fc = new FileChooser();
        fc.setInitialFileName("arena-x-standings.csv");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File f = fc.showSaveDialog(primaryStage);
        if (f != null) {
            try {
                Files.writeString(f.toPath(), service.exportStandingsCsv(tournamentId), StandardCharsets.UTF_8);
                toast("Standings CSV exported.", "success", false);
            } catch (Exception e) { UiHelper.errorDialog(primaryStage, "Export Error", e.getMessage()); }
        }
    }

    @Override
    public void exportWorkspaceJson() {
        FileChooser fc = new FileChooser();
        fc.setInitialFileName("arena-x-workspace.json");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON Files", "*.json"));
        File f = fc.showSaveDialog(primaryStage);
        if (f != null) {
            try {
                Files.writeString(f.toPath(), service.exportWorkspaceJson(), StandardCharsets.UTF_8);
                toast("Workspace JSON exported.", "success", false);
            } catch (Exception e) { UiHelper.errorDialog(primaryStage, "Export Error", e.getMessage()); }
        }
    }

    @Override
    public void importWorkspaceJson() {
        FileChooser fc = new FileChooser();
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON Files", "*.json"));
        File f = fc.showOpenDialog(primaryStage);
        if (f != null) {
            try {
                String json = Files.readString(f.toPath(), StandardCharsets.UTF_8);
                service.importWorkspaceJson(json);
                refreshChrome(); refreshPage();
                toast("Workspace imported into SQLite!", "success", false);
            } catch (Exception e) { UiHelper.errorDialog(primaryStage, "Import Error", e.getMessage()); }
        }
    }

    @Override
    public void confirmResetDemo() {
        if (UiHelper.confirm(primaryStage, "Reset Demo Workspace?", "Restore all tournaments, teams, players, matches, and venues to default SQLite seed data?")) {
            LiveControlView.stopTimer();
            service.resetDemo();
            refreshChrome(); refreshPage();
            toast("Workspace reset to default demo data.", "info", false);
        }
    }

    private void runAutomatedScreenshotCapture(Path outDir) {
        try {
            Files.createDirectories(outDir);
        } catch (Exception ignored) {}
        String[] pages = {"overview", "tournaments", "live", "brackets", "leaderboards", "reports"};
        final int[] idx = {0};
        PauseTransition step = new PauseTransition(Duration.millis(650));
        step.setOnFinished(e -> {
            if (idx[0] > 0) {
                String prev = pages[idx[0] - 1];
                WritableImage snap = mainScene.snapshot(null);
                try {
                    int w = (int) snap.getWidth(), h = (int) snap.getHeight();
                    java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    PixelReader pr = snap.getPixelReader();
                    for (int y = 0; y < h; y++) {
                        for (int x = 0; x < w; x++) {
                            bi.setRGB(x, y, pr.getArgb(x, y));
                        }
                    }
                    ImageIO.write(bi, "png", outDir.resolve("win_" + prev + ".png").toFile());
                } catch (Exception ignored) {}
            }
            if (idx[0] < pages.length) {
                navigateTo(pages[idx[0]++]);
                step.playFromStart();
            } else {
                Platform.exit();
            }
        });
        step.play();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
