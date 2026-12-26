package app.pip;

/** How Pip feels, decided only by how much of today's budget is gone. */
enum Mood {
    //        background   ink         what Pip says when poked in the app
    CHILLING(0xFFBCE8CF, 0xFF103B2A, "All good here.", "Take it easy.", "Life is sweet."),
    NERVOUS(0xFFFFDD87, 0xFF4A3100, "Um, how much was that?", "Do we need it?", "Getting low\u2026"),
    SAD(0xFFB9D0F2, 0xFF1A2D52, "It\u2019s all gone.", "We went over.", "Tomorrow, then."),
    DEAD(0xFFCDB0E0, 0xFF2C1440, "I can hear the prices.", "WE BOUGHT IT ALL", "it\u2019s so cold in the cart",
            "do not check the balance", "hehehehehe");

    /** Shares of the budget where each mood ends. Past the last one, Pip is dead. */
    static final double CHILLING_UNTIL = 0.70;
    static final double NERVOUS_UNTIL = 1.00;
    static final double SAD_UNTIL = 1.50;

    final int background;
    final int ink;
    private final String[] lines;

    Mood(int background, int ink, String... lines) {
        this.background = background;
        this.ink = ink;
        this.lines = lines;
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
