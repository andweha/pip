package app.pip;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The handful of parts every screen is made from. */
final class Ui {
    static final int CARD_RADIUS = 24;

    final Context c;
    final Palette p;
    private final float density;

    Ui(Context c, Palette p) {
        this.c = c;
        this.p = p;
        this.density = c.getResources().getDisplayMetrics().density;
    }

    int dp(float v) {
        return Math.round(v * density);
    }

    static Typeface weight(int weight) {
        if (Build.VERSION.SDK_INT >= 28) return Typeface.create(Typeface.DEFAULT, weight, false);
        if (weight >= 700) return Typeface.DEFAULT_BOLD;
        return Typeface.create(weight >= 500 ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL);
    }

    TextView text(String s, float sp, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(weight(weight));
        if (sp >= 20) t.setLetterSpacing(-0.02f);
        return t;
    }

    GradientDrawable round(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(density * radius);
        return d;
    }

    /** A background that answers a touch. */
    Drawable touchable(int color, float radius) {
        return new RippleDrawable(ColorStateList.valueOf(p.fill), round(color, radius), round(0xFFFFFFFF, radius));
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout card() {
        LinearLayout l = column();
        l.setBackground(round(p.card, CARD_RADIUS));
        l.setClipToOutline(true);
        return l;
    }

    TextView button(String s, boolean primary, View.OnClickListener tap) {
        TextView b = text(s, 17, primary ? p.background : p.label, 600);
        b.setGravity(Gravity.CENTER);
        b.setMaxLines(1);
        b.setBackground(round(primary ? p.label : p.fill, 26));
        b.setOnClickListener(tap);
        Motion.press(b);
        return b;
    }

    ImageView icon(int drawable, int color, String description, View.OnClickListener tap) {
        ImageView i = new ImageView(c);
        i.setImageResource(drawable);
        i.setColorFilter(color);
        i.setScaleType(ImageView.ScaleType.CENTER);
        if (tap != null) {
            i.setContentDescription(description);
            i.setBackground(round(p.fill, 22));
            i.setOnClickListener(tap);
            Motion.press(i);
        }
        return i;
    }

    TextView heading(String s) {
        TextView t = text(s, 20, p.label, 700);
        t.setPadding(dp(4), dp(30), dp(4), dp(10));
        return t;
    }

    TextView note(String s) {
        TextView t = text(s, 14, p.secondary, 400);
        t.setPadding(dp(18), dp(8), dp(18), 0);
        return t;
    }

    View line() {
        View v = new View(c);
        v.setBackgroundColor(p.separator);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(0.7f)));
        lp.setMargins(dp(18), 0, 0, 0);
        v.setLayoutParams(lp);
        return v;
    }

    /** A line of a settings card. A null tap makes it plain information. */
    LinearLayout item(String name, String value, View.OnClickListener tap) {
        LinearLayout row = row();
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(18), dp(8), dp(tap == null ? 18 : 12), dp(8));
        row.addView(text(name, 17, p.label, 400), new LinearLayout.LayoutParams(0, -2, 1));
        TextView v = text(value, 17, p.secondary, 400);
        v.setPadding(dp(12), 0, 0, 0);
        row.addView(v);
        if (tap != null) {
            row.addView(icon(R.drawable.ic_next, p.secondary, null, null), new LinearLayout.LayoutParams(dp(22), dp(22)));
            row.setBackground(touchable(0, 0));
            row.setOnClickListener(tap);
        }
        return row;
    }
}
