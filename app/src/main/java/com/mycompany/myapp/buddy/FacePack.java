package com.mycompany.myapp.buddy;

/**
 * Selectable animated face styles for Desk Buddy.
 */
public enum FacePack {
    NEKO_BOT("Face: NekoBot"),
    BLOUB("Face: Bloub"),
    OTTO_BOT("Face: Otto"),
    DASAI_MOCHI("Face: Mochi");

    public final String label;

    FacePack(String label) {
        this.label = label;
    }

    public FacePack next() {
        FacePack[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
