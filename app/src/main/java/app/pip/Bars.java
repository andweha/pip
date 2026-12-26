package app.pip;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.time.format.TextStyle;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Spending by day. Anything past that day's budget is drawn in a second color. */
public class Bars extends View {
    private final Palette p;
    private final float unit;
    private final int accent;
    private List<Store.Day> days = Collections.emptyList();
    private float grow = 1;
    private int selected = -1;
    private Consumer<Store.Day> onSelect;

    Bars(Context c, Palette p) {
        super(c);
        this.p = p;
        this.accent = Mood.CHILLING.accent(p.dark);
        this.unit = c.getResources().getDisplayMetrics().density;
    }

    void show(List<Store.Day> next, boolean animate) {
        days = next;
        selected = -1;
        if (!animate) {
            invalidate();
            return;
        }
        ValueAnimator a = ValueAnimator.ofFloat(0, 1);
        a.setDuration(700);
        a.setInterpolator(Motion.SPRING);
        a.addUpdateListener(v -> {
            grow = (float) v.getAnimatedValue();
            invalidate();
        });
        a.start();
    }

    /** Lets a finger slide along the chart to read single days. Gets null when it lifts. */
    void onSelect(Consumer<Store.Day> listener) {
        onSelect = listener;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (onSelect == null || days.isEmpty()) return super.onTouchEvent(e);
        int action = e.getActionMasked();
        int next = -1;
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            next = Math.max(0, Math.min(days.size() - 1, (int) (e.getX() / getWidth() * days.size())));
            if (days.get(next).spent < 0) next = selected;
        }
        if (next != selected) {
            selected = next;
            if (next >= 0) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            onSelect.accept(next < 0 ? null : days.get(next));
            invalidate();
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        paint(c, getWidth(), getHeight(), unit, days, accent, p.secondary, p.fill, grow, selected);
    }

    /** Also used by the widget, which can only show a picture of the chart. */
    static void paint(Canvas c, float w, float h, float unit, List<Store.Day> days,
            int accent, int label, int track, float grow, int selected) {
        int n = days.size();
        if (n == 0) return;
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean week = n <= 7;
        float slot = w / n;
        float bar = Math.min(week ? 30 * unit : 14 * unit, slot * (week ? 0.62f : 0.64f));
        float radius = Math.min(bar / 2, 7 * unit);
        float bottom = h - 20 * unit;

        long budget = days.get(n - 1).budget;
        long top = 1;
        for (Store.Day d : days) {
            top = Math.max(top, Math.max(d.spent, d.budget + d.budget / 6));
            if (d.budget > 0) budget = d.budget;
        }

        for (int i = 0; i < n; i++) {
            Store.Day d = days.get(i);
            float x = slot * i + (slot - bar) / 2;
            float dim = selected >= 0 && selected != i ? 0.3f : 1f;
            float height = d.spent <= 0 ? 0 : Math.max(4 * unit, bottom * d.spent / top * grow);
            if (height == 0) {
                fill.setColor(track);
                c.drawRoundRect(x, bottom - 4 * unit, x + bar, bottom, 2 * unit, 2 * unit, fill);
            } else {
                Path shape = new Path();
                shape.addRoundRect(x, bottom - height, x + bar, bottom, radius, radius, Path.Direction.CW);
                c.save();
                c.clipPath(shape);
                fill.setColor(Palette.alpha(accent, dim));
                c.drawRect(x, bottom - height, x + bar, bottom, fill);
                float limit = bottom - (float) bottom * d.budget / top;
                if (d.budget > 0 && d.spent > d.budget && bottom - height < limit) {
                    fill.setColor(Palette.OVER);
                    fill.setAlpha(Math.round(255 * dim));
                    c.drawRect(x, bottom - height, x + bar, limit, fill);
                }
                c.restore();
            }

            String name = week ? d.date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.getDefault())
                    : (d.date.getDayOfMonth() - 1) % 7 == 0 ? String.valueOf(d.date.getDayOfMonth()) : "";
            fill.setColor(label);
            fill.setTextSize(12 * unit);
            fill.setTypeface(Ui.weight(500));
            fill.setTextAlign(Paint.Align.CENTER);
            c.drawText(name, slot * (i + 0.5f), h - 3 * unit, fill);
        }

        if (budget > 0) {
            float y = bottom - (float) bottom * budget / top;
            fill.setColor(Palette.alpha(label, 0.55f));
            for (float x = 0; x < w; x += 7 * unit) {
                c.drawRect(x, y, Math.min(w, x + 3.5f * unit), y + Math.max(1, unit), fill);
            }
        }
    }
}
