package com.arenax.desktop;

import com.arenax.core.service.ArenaService;
import javafx.stage.Stage;

/** Shared navigation, refresh, and dialog context for all desktop views. */
public interface DesktopContext {
    ArenaService service();
    Stage stage();
    ThemeManager.ThemePalette palette();

    void navigateTo(String page);
    void refreshChrome();
    void refreshPage();
    void toast(String message, String type, boolean withUndo);

    void setSelectedLiveMatchId(String matchId);
    String getSelectedLiveMatchId();

    void setSelectedBracketTournamentId(String tournamentId);
    String getSelectedBracketTournamentId();

    void setPlayerStatusFilter(String status);
    String getPlayerStatusFilter();

    void setTeamsQueryFilter(String query);
    String getTeamsQueryFilter();

    void setCourtsideFocus(boolean focus);
    boolean isCourtsideFocus();

    void openTournamentWizard(String editId);
    void openTournamentWorkspace(String tournamentId);
    void openTeamModal(String editId);
    void openTeamDossier(String teamId);
    void openPlayerModal(String editId);
    void openAthleteDrawer(String playerId);
    void openMatchModal();
    void openSmartSchedulerModal();
    void openVenueModal();
    void openCustomSportModal(Runnable onAdded);
    void exportStandingsCsv(String tournamentId);
    void exportWorkspaceJson();
    void importWorkspaceJson();
    void confirmResetDemo();
}
