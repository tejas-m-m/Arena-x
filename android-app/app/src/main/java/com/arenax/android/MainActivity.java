package com.arenax.android;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.arenax.android.data.ArenaRepository;
import com.arenax.android.model.ArenaModels.*;
import com.arenax.android.ui.*;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;

import java.util.List;

/**
 * Main native Android Activity hosting ARENA X's SQLite-backed repository,
 * top masthead with live ticker & quick-create, and mobile bottom navigation dock.
 */
public class MainActivity extends AppCompatActivity {
    private ArenaRepository repository;
    public String selectedLiveMatchId = null;
    public String selectedBracketTournamentId = "t1";
    private String currentTab = "overview";
    private String currentOperation = "teams";

    private View rootLayout;
    private View topBar;
    private View topDivider;
    private TextView topBrandTitle;
    private TextView topSubtitle;
    private TextView liveTickerPill;
    private MaterialButton btnQuickCreate;
    private BottomNavigationView bottomNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        repository = new ArenaRepository(this);

        rootLayout = findViewById(R.id.root_layout);
        topBar = findViewById(R.id.top_bar);
        topDivider = findViewById(R.id.top_divider);
        topBrandTitle = findViewById(R.id.top_brand_title);
        topSubtitle = findViewById(R.id.top_subtitle);
        liveTickerPill = findViewById(R.id.live_ticker_pill);
        btnQuickCreate = findViewById(R.id.btn_quick_create);
        bottomNav = findViewById(R.id.bottom_nav);

        liveTickerPill.setOnClickListener(v -> openTab("live"));
        btnQuickCreate.setOnClickListener(v -> showQuickCreateMenu());

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_overview) { openTab("overview"); return true; }
            if (id == R.id.nav_tournaments) { openTab("tournaments"); return true; }
            if (id == R.id.nav_live) { openTab("live"); return true; }
            if (id == R.id.nav_brackets) { openTab("brackets"); return true; }
            if (id == R.id.nav_more) { showMoreMenu(); return true; }
            return false;
        });

        applyThemeAndRefresh();
    }

    public ArenaRepository repo() {
        return repository;
    }

    public ArenaUi.Palette palette() {
        return ArenaUi.palette(repository.getSettings().theme);
    }

    public void applyThemeAndRefresh() {
        ArenaUi.Palette p = palette();
        rootLayout.setBackgroundColor(p.canvas);
        topBar.setBackgroundColor(p.surface);
        topDivider.setBackgroundColor(p.border);
        topBrandTitle.setTextColor(p.textPrimary);
        topSubtitle.setTextColor(p.textMuted);
        topSubtitle.setText("SQLite · " + repository.getSettings().activeRole);
        btnQuickCreate.setBackgroundTintList(android.content.res.ColorStateList.valueOf(p.accent));
        btnQuickCreate.setTextColor(p.accentText);
        bottomNav.setBackgroundColor(p.surface);
        getWindow().setStatusBarColor(p.surface);
        getWindow().setNavigationBarColor(p.surface);

        updateLiveTicker();
        reloadCurrent();
    }

    public void updateLiveTicker() {
        List<MatchFixture> matches = repository.listMatches();
        MatchFixture live = matches.stream().filter(m -> "Live".equals(m.status)).findFirst().orElse(null);
        if (live != null) {
            Team a = repository.findTeam(live.teamAId), b = repository.findTeam(live.teamBId);
            liveTickerPill.setVisibility(View.VISIBLE);
            liveTickerPill.setText("● LIVE · " + (a != null ? a.shortCode : "TBD") + " " + live.scoreA + "–" + live.scoreB + " " + (b != null ? b.shortCode : "TBD"));
        } else {
            liveTickerPill.setVisibility(View.GONE);
        }
    }

    public void openTab(String tab) {
        currentTab = tab;
        Fragment f = switch (tab) {
            case "tournaments" -> new TournamentsFragment();
            case "live" -> new LiveFragment();
            case "brackets" -> new BracketsFragment();
            case "ops" -> OperationsFragment.newInstance(currentOperation);
            default -> new OverviewFragment();
        };
        getSupportFragmentManager().beginTransaction().replace(R.id.fragment_container, f).commit();
        updateLiveTicker();
    }

    public void openOperation(String opMode) {
        currentOperation = opMode;
        openTab("ops");
    }

    public void reloadCurrent() {
        openTab(currentTab);
    }

    private void showQuickCreateMenu() {
        String[] options = {"New Tournament", "Register Team", "Add Player", "Schedule Match", "Add Venue"};
        new AlertDialog.Builder(this)
            .setTitle("Quick Create")
            .setItems(options, (d, which) -> {
                switch (which) {
                    case 0 -> ArenaDialogs.openTournamentDialog(this, repository, null, this::reloadCurrent);
                    case 1 -> ArenaDialogs.openTeamDialog(this, repository, null, this::reloadCurrent);
                    case 2 -> ArenaDialogs.openPlayerDialog(this, repository, null, this::reloadCurrent);
                    case 3 -> ArenaDialogs.openScheduleMatchDialog(this, repository, this::reloadCurrent);
                    case 4 -> ArenaDialogs.openVenueDialog(this, repository, this::reloadCurrent);
                }
            }).show();
    }

    private void showMoreMenu() {
        String[] items = {"Teams & Clubs", "Players & Verification", "Fixtures & Smart Scheduler", "Leaderboards & Standings", "Venues & Facilities", "Settings, Themes & Roles"};
        String[] modes = {"teams", "players", "fixtures", "leaderboards", "venues", "settings"};
        new AlertDialog.Builder(this)
            .setTitle("ARENA X Modules")
            .setItems(items, (d, which) -> openOperation(modes[which]))
            .show();
    }
}
