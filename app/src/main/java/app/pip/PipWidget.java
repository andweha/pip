package app.pip;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** The home screen widget. It redraws only when something changes, never on a timer. */
public class PipWidget extends AppWidgetProvider {
    private static final int FLAGS = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    private static final int WIDE_FROM_DP = 260;   // narrower than this, quick buttons get too small to tap
    private static final int SHORT_UNDER_DP = 140;

    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        refresh(c);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager manager, int id, Bundle options) {
        refresh(c);
    }

    static void refresh(Context c) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        int[] ids = manager.getAppWidgetIds(new ComponentName(c, PipWidget.class));
        if (ids == null || ids.length == 0) return;

        long budget = Store.budget(c);
        long spent = Store.spent(c);
        Mood mood = Mood.of(spent, budget);

        // Two poses that the widget flips between, so Pip looks around while idle.
        PipPainter painter = new PipPainter();
        PipPainter.Pose pose = new PipPainter.Pose();
        pose.mood = mood;
        pose.level = Mood.level(spent, budget);
        Bitmap a = painter.bitmap(420, pose);
        pose.look = 0.9f;
        pose.sway = 0.9f;
        pose.squash = 0.35f;
        Bitmap b = painter.bitmap(420, pose);

        for (int id : ids) {
            Bundle o = manager.getAppWidgetOptions(id);
            int width = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
            int height = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            boolean wide = width == 0 || width >= WIDE_FROM_DP;

            RemoteViews v = new RemoteViews(c.getPackageName(),
                    wide ? R.layout.widget_wide : R.layout.widget_small);
            v.setImageViewBitmap(R.id.pip_a, a);
            v.setImageViewBitmap(R.id.pip_b, b);
            v.setInt(R.id.bg, "setColorFilter", mood.background);
            v.setTextColor(R.id.left, mood.ink);
            v.setTextColor(R.id.of, mood.ink);
            v.setInt(R.id.plus_bg, "setColorFilter", mood.ink);
            v.setInt(R.id.plus_icon, "setColorFilter", mood.background);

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
                boolean offer = fillSubline(c, v, budget, budget >= spent);
                // A short widget gives its height to the number, unless there's something to tap.
                boolean small = wide && height > 0 && height < SHORT_UNDER_DP;
                v.setViewVisibility(R.id.of, small && !offer ? View.GONE : View.VISIBLE);
            }
            if (wide) fillButtons(c, v, mood, budget > 0);
            manager.updateAppWidget(id, v);
        }
        scheduleNextRefresh(c);
    }

    /** Normally "left of $40". For a moment it can offer an undo, or ask about a payment: then it returns true. */
    private static boolean fillSubline(Context c, RemoteViews v, long budget, boolean within) {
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
        return !pending.isEmpty() || undo != null;
    }

    private static void fillButtons(Context c, RemoteViews v, Mood mood, boolean ready) {
        int[] views = {R.id.button_a, R.id.button_b, R.id.button_c};
        for (int slot = 0; slot < Store.BUTTONS; slot++) {
            long cents = Store.button(c, slot);
            boolean show = ready && cents > 0;
            v.setViewVisibility(views[slot], show ? View.VISIBLE : View.GONE);
            if (!show) continue;
            v.setTextViewText(views[slot], Money.plus(cents));
            v.setTextColor(views[slot], mood.ink);
            v.setContentDescription(views[slot], c.getString(R.string.add_amount, Store.money(c, cents)));
            v.setOnClickPendingIntent(views[slot], send(c, new Intent(c, ActionReceiver.class)
                    .setAction(ActionReceiver.ADD).putExtra("cents", cents), 10 + slot));
        }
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
