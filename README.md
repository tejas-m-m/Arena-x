# ARENA X — Sports Tournament Operating System

**ARENA X** is a multi-platform sports tournament management application engineered with a Java + SQLite core backend, a native JavaFX 21 Windows desktop client, an embedded HTTP + web interface integration layer, and a native Android Java SDK application.

---

## Project Architecture

```text
ArenaX/
├── RUN.bat                         # One-click Windows desktop launcher
├── README.md                       # Project documentation and verification summary
├── assets/                         # Official icon1.svg, raster PNGs, ICO, stadium banner, original HTML
├── backend-core/                   # Java 17 core engine, DAOs, SQLite JDBC, REST HttpServer, JUnit 5 tests
├── windows-app/                    # Native JavaFX 21 desktop application (11 modules + 4 themes)
├── android-app/                    # Native Android Java SDK app (minSdk 24, targetSdk 34, SQLiteOpenHelper)
├── dist/
│   ├── ArenaX/ArenaX.exe           # Standalone jpackage Windows app image with bundled JRE
│   ├── ArenaX-release.apk          # Signed v2 release APK (com.arenax.android)
│   └── ArenaX-debug.apk            # Debug APK for development testing
└── docs/
    ├── diagrams/                   # Architecture, ER schema, workflow, and navigation diagrams
    ├── screenshots/                # Genuine Windows desktop UI captures
    ├── ArenaX_Project_Report.docx  # 25-30 page academic project report (editable DOCX)
    └── ArenaX_Project_Report.pdf   # Final rendered PDF report
```

---

## Quick Start

### Windows Desktop Application
1. Double-click `RUN.bat` in `C:\Users\Tejas\Desktop\ArenaX\`.
   - `RUN.bat` automatically detects Java / `dist\ArenaX\ArenaX.exe`, falls back cleanly to JAR launch if needed, and displays actionable error messages if runtime assets are missing.
2. SQLite data persists locally at `%USERPROFILE%\.arenax\arenax.db`.
3. While running, the embedded `ArenaHttpServer` also exposes the backend-wired web interface and `/api/v1/*` JSON endpoints on `http://localhost:8085/`.

### Native Android Application
1. Copy `dist\ArenaX-release.apk` (or `dist\ArenaX-debug.apk`) to any Android 7.0+ (`minSdk 24`) device.
2. Install directly; no IDE, Windows host, internet connection, or external server is required.
3. On-device SQLite data persists inside `arenax_mobile.db` via `ArenaDatabaseHelper`.

---

## Key Capabilities
- **Relational SQLite Persistence**: Foreign-key enforced schema (`sports`, `venues`, `tournaments`, `teams`, `players`, `matches`, `match_events`, `activity_logs`, `notifications`, `app_meta`) with schema versioning (`PRAGMA user_version`) and atomic transactions.
- **Role-Based Access Control (RBAC)**: `Admin`, `Tournament Manager`, `Referee`, and `Viewer` permissions enforced inside `ArenaService` and `ArenaRepository`.
- **Tournament & Fixture Automation**: 3-step tournament creation wizard, Single/Double Elimination, Round Robin, League standings calculation, venue/time conflict detection, and Smart Fixture Scheduling.
- **Live Match Console**: Sport-specific score increments (`+1`, `+2`, `+3`, `+4`, `+6`), match timeline clock, undo stack (15 workspace snapshots on desktop), commentary event feed, and automatic `Quarterfinal -> Semifinal -> Final` bracket advancement.
- **4 Visual Worlds**: `Obsidian` (Dark), `Alabaster` (Light), `Telemetry` (Carbon), and `Gala` (Championship).

---

## Build & Verification Commands

### Core Java Backend (`backend-core`)
```powershell
cd C:\Users\Tejas\Desktop\ArenaX\backend-core
mvn test
```

### Windows Desktop App (`windows-app`)
```powershell
cd C:\Users\Tejas\Desktop\ArenaX\windows-app
mvn package
```

### Native Android APK (`android-app`)
```powershell
cd C:\Users\Tejas\Desktop\ArenaX\android-app
$env:JAVA_HOME="C:\Users\Tejas\toolchain\jdk-17"
$env:ANDROID_HOME="C:\Users\Tejas\toolchain\android-sdk"
C:\Users\Tejas\toolchain\gradle-8.5\bin\gradle.bat testDebugUnitTest assembleDebug assembleRelease --no-daemon
```
