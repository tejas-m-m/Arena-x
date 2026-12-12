package com.arenax.desktop;

/**
 * Non-JavaFX-Application launcher entry point so JavaFX runs cleanly from
 * classpath JARs and jpackage executables without module-path issues.
 */
public class DesktopLauncher {
    public static void main(String[] args) {
        ArenaDesktopApp.main(args);
    }
}
