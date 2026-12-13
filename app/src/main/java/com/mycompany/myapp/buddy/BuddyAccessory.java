package com.mycompany.myapp.buddy;

/**
 * Cute wearable accessories drawn on Desk Buddy's face.
 */
public enum BuddyAccessory {
    CAT_EARS("Cat Ears"),
    HEADPHONES("Headphones"),
    HALO("Angel Halo"),
    CROWN("Tiny Crown"),
    NONE("No Hat");

    public final String label;

    BuddyAccessory(String label) {
        this.label = label;
    }

    public BuddyAccessory next() {
        BuddyAccessory[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
