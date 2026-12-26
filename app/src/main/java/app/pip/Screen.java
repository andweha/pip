package app.pip;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** What every full page shares: colors, safe areas, a scrolling column and a large title. */
abstract class Screen extends Activity {
    protected Ui ui;
    protected Palette p;
    protected LinearLayout content;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.app(this);
        ui = new Ui(this, p);

        content = ui.column();
        content.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), ui.dp(36));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.background);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            root.setPadding(0, insets.getSystemWindowInsetTop(), 0, 0);
            scroll.setPadding(0, 0, 0, insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(root);
        styleBars(getWindow(), p);
        build(state);
    }

    /** Adds this page's views to content. */
    protected abstract void build(Bundle state);

    @Override
    protected void onStart() {
        super.onStart();
        // The appearance may have been changed on another page.
        if (Palette.app(this).dark != p.dark) recreate();
    }

    private static void styleBars(Window w, Palette p) {
        w.setStatusBarColor(p.background);
        w.setNavigationBarColor(p.background);
        if (Build.VERSION.SDK_INT >= 30) {
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            w.getInsetsController().setSystemBarsAppearance(p.dark ? 0 : light, light);
        } else {
            w.getDecorView().setSystemUiVisibility(p.dark ? 0
                    : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
    }

    /** A back button with the page's title under it. */
    protected void title(String s) {
        content.addView(ui.icon(R.drawable.ic_back, p.label, getString(R.string.back), v -> finish()),
                new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
        TextView t = ui.text(s, 34, p.label, 700);
        t.setPadding(ui.dp(2), ui.dp(14), 0, ui.dp(14));
        content.addView(t);
    }

    protected static LinearLayout.LayoutParams wide(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = top;
        return lp;
    }
}
