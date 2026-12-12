@echo off
setlocal enabledelayedexpansion
title ARENA X - Sports Tournament Operating System

set "ROOT_DIR=%~dp0"
if "%ROOT_DIR:~-1%"=="\" set "ROOT_DIR=%ROOT_DIR:~0,-1%"

REM 1. Prefer self-contained jpackage Windows executable (bundled Java runtime)
set "BUNDLED_EXE=%ROOT_DIR%\dist\ArenaX\ArenaX.exe"
if exist "%BUNDLED_EXE%" (
    echo [ARENA X] Launching standalone Windows application...
    start "" "%BUNDLED_EXE%"
    exit /b 0
)

REM 2. Fallback: locate Java 17+ runtime
set "JAVA_CMD="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" (
    set "JAVA_CMD=%JAVA_HOME%\bin\java.exe"
)
if not defined JAVA_CMD if exist "C:\Users\Tejas\toolchain\jdk-17\bin\java.exe" (
    set "JAVA_CMD=C:\Users\Tejas\toolchain\jdk-17\bin\java.exe"
)
if not defined JAVA_CMD (
    where java >nul 2>&1
    if !errorlevel! equ 0 set "JAVA_CMD=java"
)

if not defined JAVA_CMD (
    echo.
    echo [ERROR] Java 17 or newer runtime was not found.
    echo Please install Eclipse Temurin JDK 17+ or build the bundled package via jpackage.
    pause
    exit /b 1
)

set "APP_JAR=%ROOT_DIR%\windows-app\target\arena-x-desktop-2.0.0.jar"
set "LIB_DIR=%ROOT_DIR%\windows-app\target\lib"

if not exist "%APP_JAR%" (
    echo [ARENA X] Desktop JAR not found. Building with Maven...
    where mvn >nul 2>&1
    if !errorlevel! neq 0 (
        echo [ERROR] Maven ^(mvn^) is not installed and prebuilt JAR is missing.
        pause
        exit /b 1
    )
    pushd "%ROOT_DIR%\backend-core"
    call mvn -q install -DskipTests
    if !errorlevel! neq 0 (
        popd
        echo [ERROR] Failed to build backend-core.
        pause
        exit /b 1
    )
    popd
    pushd "%ROOT_DIR%\windows-app"
    call mvn -q package
    if !errorlevel! neq 0 (
        popd
        echo [ERROR] Failed to build windows-app.
        pause
        exit /b 1
    )
    popd
)

if not exist "%LIB_DIR%\*" (
    echo [ERROR] Required runtime libraries in "%LIB_DIR%" are missing.
    pause
    exit /b 1
)

echo [ARENA X] Starting JavaFX Desktop Application with SQLite database...
"%JAVA_CMD%" -cp "%APP_JAR%;%LIB_DIR%\*" com.arenax.desktop.DesktopLauncher
if errorlevel 1 (
    echo.
    echo [ERROR] ARENA X exited with an error. Check logs or database permissions in %%USERPROFILE%%\.arenax
    pause
    exit /b 1
)
exit /b 0
