package com.erp;

/**
 * The class named in the installer and in the jar.
 *
 * When JavaFX is on the class path (as in our installers), Java refuses to start
 * a main class that extends Application directly. A plain class that calls it
 * works. This is the standard way around it.
 */
public final class Launcher {

    private Launcher() {}

    public static void main(String[] args) {
        App.main(args);
    }
}
