package com.mycompany.myapp.ui;

/**
 * Active screen modes for Desk Buddy in landscape desk view.
 */
public enum DeskMode {
    BUDDY("Buddy"),
    CLOCK("Clock"),
    FOCUS("Focus"),
    LAMP("Lamp"),
    GAMES("Games");

    public final String label;

    DeskMode(String label) {
        this.label = label;
    }
}
