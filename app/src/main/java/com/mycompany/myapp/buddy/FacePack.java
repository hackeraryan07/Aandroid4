package com.mycompany.myapp.buddy;

/**
 * Selectable animated face styles for Desk Buddy.
 */
public enum FacePack {
    KAWAII_EMOJI("Face: Kawaii"),
    CUTE_CAT("Face: Cat"),
    OTTO_BOT("Face: Otto"),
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
