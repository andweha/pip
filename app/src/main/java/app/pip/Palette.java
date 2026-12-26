package app.pip;

import android.content.Context;
import android.content.res.Configuration;

/** The app's colors, in light and in dark. Mood accents are the only other color used. */
final class Palette {
    static final int AUTOMATIC = 0;
    static final int LIGHT = 1;
    static final int DARK = 2;

    /** Spending past the budget, wherever it's charted. */
    static final int OVER = 0xFFFF6B5E;

    final boolean dark;
    final int background;
    final int card;
    final int label;
    final int secondary;
    final int separator;
    final int fill;

    private Palette(boolean dark) {
        this.dark = dark;
        background = dark ? 0xFF000000 : 0xFFF3F3F6;
        card = dark ? 0xFF1B1B1E : 0xFFFFFFFF;
        label = dark ? 0xFFF5F5F7 : 0xFF121214;
        secondary = dark ? 0xFF9C9CA3 : 0xFF6A6A71;
        separator = dark ? 0x24FFFFFF : 0x17000000;
        fill = dark ? 0x1FFFFFFF : 0x0F000000;
    }

    static Palette of(boolean dark) {
        return new Palette(dark);
    }

    static Palette app(Context c) {
        return of(isDark(c, Store.appearance(c)));
    }

    static boolean isDark(Context c, int choice) {
        if (choice != AUTOMATIC) return choice == DARK;
        int night = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    static int mix(int from, int to, float amount) {
        int out = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = (from >>> shift) & 0xFF;
            int b = (to >>> shift) & 0xFF;
            out |= Math.round(a + (b - a) * amount) << shift;
        }
        return out;
    }

    static int alpha(int color, float alpha) {
        return (color & 0x00FFFFFF) | (Math.round(255 * alpha) << 24);
    }
}
