package com.whitecloud233.modid.omniparticles.settings;

/** A deliberate boarding decision always outranks inherited co-op grants. */
public final class BoardingPolicy {
    private BoardingPolicy() {}

    public static boolean allows(Boolean explicit, boolean inherited, boolean work, boolean board) {
        if (explicit != null) return explicit;
        return inherited || (work && board);
    }
}
