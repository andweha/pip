package app.pip;

/** How Pip feels, decided only by how much of today's budget is gone. */
enum Mood {
    //        accent, light and dark    what Pip says when tapped
    CHILLING(0xFF26A269, 0xFF46CF93, "All good here.", "Take it easy.", "Life is sweet."),
    NERVOUS(0xFFE59A0C, 0xFFFFB83D, "Um, how much was that?", "Do we need it?", "Getting low\u2026"),
    SAD(0xFF3D7BDB, 0xFF72A7FF, "It\u2019s all gone.", "We went over.", "Tomorrow, then."),
    DEAD(0xFF8A57CC, 0xFFBB8FF2, "it was never a slot", "I can hear it chewing", "tell my change I love them",
            "see you at midnight");

    /** Shares of the budget where each mood ends. Past the last one, Pip is dead. */
    static final double CHILLING_UNTIL = 0.70;
    static final double NERVOUS_UNTIL = 1.00;
    static final double SAD_UNTIL = 1.50;

    private final int accentLight;
    private final int accentDark;
    private final String[] lines;

    Mood(int accentLight, int accentDark, String... lines) {
        this.accentLight = accentLight;
        this.accentDark = accentDark;
        this.lines = lines;
    }

    int accent(boolean dark) {
        return dark ? accentDark : accentLight;
    }

    static Mood of(long spent, long budget) {
        if (budget <= 0) return CHILLING;
        double used = (double) spent / budget;
        if (used <= CHILLING_UNTIL) return CHILLING;
        if (used <= NERVOUS_UNTIL) return NERVOUS;
        if (used <= SAD_UNTIL) return SAD;
        return DEAD;
    }

    /** Share of the budget that's left, from 1 (untouched) down to 0. */
    static float level(long spent, long budget) {
        if (budget <= 0) return 1f;
        return Math.max(0f, Math.min(1f, 1f - (float) spent / budget));
    }

    String line(int seed) {
        return lines[Math.floorMod(seed, lines.length)];
    }
}
