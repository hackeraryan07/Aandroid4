package com.mycompany.myapp.buddy;

/**
 * Selectable animated face styles for Desk Buddy (switchable in Menu).
 */
public enum FacePack {
    VECTOR_BOT("Face: Vector"),
    KAWAII_EMOJI("Face: Kawaii"),
    CUTE_CAT("Face: Cat"),
    OTTO_BOT("Face: Otto"),
    DASAI_MOCHI("Face: Mochi"),
    BLOUB("Face: Bloub"),
    NEKO_BOT("Face: NekoBot");

    public final String label;

    FacePack(String label) {
        this.label = label;
    }

    public FacePack next() {
        FacePack[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
