package com.mycompany.myapp.buddy;

/**
 * Selectable animated face styles for Desk Buddy (zero generic emojis).
 */
public enum FacePack {
    BLOUB("Face: Bloub"),
    OTTO_BOT("Face: Otto"),
    DASAI_MOCHI("Face: Mochi"),
    VECTOR_BOT("Face: Vector");

    public final String label;

    FacePack(String label) {
        this.label = label;
    }

    public FacePack next() {
        FacePack[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
