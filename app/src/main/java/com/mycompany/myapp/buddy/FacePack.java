package com.mycompany.myapp.buddy;

/**
 * Selectable animated face styles for Desk Buddy (switchable in Menu).
 */
public enum FacePack {
    STAR_SPIRIT("Mochi Boo"),
    FLUFFY_PUPPY("Fluffy Pup"),
    VECTOR_BOT("Vector"),
    KAWAII_EMOJI("Kawaii"),
    CUTE_CAT("Cat"),
    OTTO_BOT("Otto"),
    DASAI_MOCHI("Mochi"),
    BLOUB("Bloub"),
    NEKO_BOT("NekoBot");

    public final String label;

    FacePack(String label) {
        this.label = label;
    }

    public FacePack next() {
        FacePack[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
