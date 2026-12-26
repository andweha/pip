package app.pip;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The home screen widget. It redraws only when something changes, never on a timer. */
public class PipWidget extends AppWidgetProvider {
    private static final int FLAGS = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

    /** Each layout and the smallest size, in dp, that it fits. Smaller ones come first. */
    private static final int[][] SIZES = {
            {R.layout.widget_tiny, 110, 40},
            {R.layout.widget_strip, 190, 40},
            {R.layout.widget_small, 110, 116},
            {R.layout.widget_wide, 290, 116},
            {R.layout.widget_large, 250, 236},
    };

    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        refresh(c);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager manager, int id, Bundle options) {
        // From Android 12 the launcher holds every size and switches between them itself.
        if (Build.VERSION.SDK_INT < 31) refresh(c);
    }

    static void refresh(Context c) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        int[] ids = manager.getAppWidgetIds(new ComponentName(c, PipWidget.class));
        if (ids == null || ids.length == 0) return;

        if (Build.VERSION.SDK_INT >= 31) {
            Map<SizeF, RemoteViews> sizes = new HashMap<>();
            for (int[] s : SIZES) sizes.put(new SizeF(s[1], s[2]), build(c, s[0]));
            manager.updateAppWidget(ids, new RemoteViews(sizes));
        } else {
            for (int id : ids) {
                Bundle o = manager.getAppWidgetOptions(id);
                manager.updateAppWidget(id, build(c, layoutFor(
                        o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0),
                        o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0))));
            }
        }
        scheduleNextRefresh(c);
    }

    static int layoutFor(int width, int height) {
        if (width == 0 || height == 0) return R.layout.widget_wide;
        int best = SIZES[0][0];
        for (int[] s : SIZES) if (width >= s[1] && height >= s[2]) best = s[0];
        return best;
    }

    static int backgroundAlpha(int transparency) {
        return Math.round(255 * (100 - transparency) / 100f);
    }

    static RemoteViews build(Context c, int layout) {
        long budget = Store.budget(c);
        long spent = Store.spent(c);
        Mood mood = Mood.of(spent, budget);
        int look = Store.widgetAppearance(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);

        PipPainter.Pose pose = new PipPainter.Pose();
        pose.mood = mood;
        pose.level = Mood.level(spent, budget);
        v.setImageViewBitmap(R.id.pip, new PipPainter().bitmap(400, pose));

        // The layouts follow the system's dark mode by themselves. A fixed choice overrides them.
        if (look != Palette.AUTOMATIC) {
            Palette p = Palette.of(look == Palette.DARK);
            v.setInt(R.id.bg, "setColorFilter", p.card);
            v.setTextColor(R.id.left, p.label);
            v.setTextColor(R.id.of, Palette.alpha(p.label, p.dark ? 0.77f : 0.66f));
            v.setInt(R.id.plus_bg, "setColorFilter", p.label);
            v.setInt(R.id.plus_icon, "setColorFilter", p.card);
        }
        v.setInt(R.id.bg, "setImageAlpha", backgroundAlpha(Store.transparency(c)));

        // From here on, a view that a small layout leaves out is simply skipped.
        PendingIntent app = open(c, new Intent(c, MainActivity.class), 1);
        v.setOnClickPendingIntent(android.R.id.background, app);
        v.setOnClickPendingIntent(R.id.of, app);
        if (budget <= 0) {
            v.setTextViewText(R.id.left, c.getString(R.string.widget_hello));
            v.setTextViewText(R.id.of, c.getString(R.string.widget_setup));
            v.setOnClickPendingIntent(R.id.plus, open(c, AddActivity.budget(c), 2));
        } else {
            String left = Money.left(budget - spent, Store.currency(c));
            v.setTextViewText(R.id.left, left);
            v.setOnClickPendingIntent(R.id.plus, open(c, AddActivity.expense(c), 3));
            v.setContentDescription(android.R.id.background,
                    c.getString(R.string.widget_description, left, Store.money(c, budget)));
            fillSubline(c, v, budget, budget >= spent);
        }
        if (layout == R.layout.widget_wide || layout == R.layout.widget_large) fillButtons(c, v, look, budget > 0);
        if (layout == R.layout.widget_large) v.setImageViewBitmap(R.id.chart, chart(c));
        return v;
    }

    /** Normally "left of $40". For a moment it can offer an undo, or ask about a payment. */
    private static void fillSubline(Context c, RemoteViews v, long budget, boolean within) {
        List<Store.Entry> pending = Store.pending(c);
        Store.Entry undo = Store.undoable(c);
        if (!pending.isEmpty()) {
            v.setTextViewText(R.id.of, c.getString(R.string.count_question, Store.money(c, pending.get(0).cents)));
        } else if (undo != null) {
            v.setTextViewText(R.id.of, c.getString(R.string.undo_amount, Store.money(c, undo.cents)));
            v.setOnClickPendingIntent(R.id.of, send(c, new Intent(c, ActionReceiver.class)
                    .setAction(ActionReceiver.UNDO).putExtra("id", undo.id), 4));
        } else {
            v.setTextViewText(R.id.of, c.getString(within ? R.string.left_of : R.string.over_your, Store.money(c, budget)));
        }
    }

    private static void fillButtons(Context c, RemoteViews v, int look, boolean ready) {
        int[] views = {R.id.button_a, R.id.button_b, R.id.button_c};
        for (int slot = 0; slot < Store.BUTTONS; slot++) {
            long cents = Store.button(c, slot);
            boolean show = ready && cents > 0;
            v.setViewVisibility(views[slot], show ? View.VISIBLE : View.GONE);
            if (!show) continue;
            v.setTextViewText(views[slot], Money.plus(cents));
            if (look != Palette.AUTOMATIC) {
                boolean dark = look == Palette.DARK;
                v.setTextColor(views[slot], Palette.of(dark).label);
                v.setInt(views[slot], "setBackgroundResource", dark ? R.drawable.pill_dark : R.drawable.pill_light);
            }
            v.setContentDescription(views[slot], c.getString(R.string.add_amount, Store.money(c, cents)));
            v.setOnClickPendingIntent(views[slot], send(c, new Intent(c, ActionReceiver.class)
                    .setAction(ActionReceiver.ADD).putExtra("cents", cents), 10 + slot));
        }
    }

    /** The last seven days, in colors that read on light and dark alike. */
    private static Bitmap chart(Context c) {
        int w = 900;
        int h = 300;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Bars.paint(new Canvas(b), w, h, 3, Store.week(c), 0xFF34B87C, 0xFF8C8C93, 0x338C8C93, 1, -1);
        return b;
    }

    private static PendingIntent open(Context c, Intent i, int code) {
        return PendingIntent.getActivity(c, code, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS);
    }

    private static PendingIntent send(Context c, Intent i, int code) {
        return PendingIntent.getBroadcast(c, code, i, FLAGS);
    }

    /** One quiet alarm: when Undo should go away, or else at midnight. It never wakes the phone. */
    private static void scheduleNextRefresh(Context c) {
        AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) return;
        long at = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault())
                .toInstant().toEpochMilli() + 1_000;
        if (Store.undoable(c) != null) at = Math.min(at, System.currentTimeMillis() + 61_000);
        alarms.set(AlarmManager.RTC, at,
                send(c, new Intent(c, ActionReceiver.class).setAction(ActionReceiver.REFRESH), 5));
    }
}
