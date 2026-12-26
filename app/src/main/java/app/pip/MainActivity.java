package app.pip;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Currency;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Pip at full size, with today's list, the last week and the few settings there are. */
public class MainActivity extends Activity {
    private final SharedPreferences.OnSharedPreferenceChangeListener onChange = (p, key) -> render();

    private PipView pip;
    private int ink;
    private int pokes;
    private final Runnable hush = () -> findViewById(R.id.bubble).setVisibility(View.INVISIBLE);

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        pip = findViewById(R.id.pip);
        pip.setOnClickListener(v -> speak());
        findViewById(R.id.add).setOnClickListener(v -> startActivity(
                Store.budget(this) > 0 ? AddActivity.expense(this) : AddActivity.budget(this)));
        View.OnClickListener history = v -> startActivity(new Intent(this, HistoryActivity.class));
        findViewById(R.id.week).setOnClickListener(history);
        findViewById(R.id.see_all).setOnClickListener(history);
        findViewById(R.id.pin).setOnClickListener(v -> AppWidgetManager.getInstance(this)
                .requestPinAppWidget(new ComponentName(this, PipWidget.class), null, null));
        if (state == null && Store.budget(this) <= 0) startActivity(AddActivity.budget(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
        Store.prefs(this).registerOnSharedPreferenceChangeListener(onChange);
        render();
    }

    @Override
    protected void onPause() {
        Store.prefs(this).unregisterOnSharedPreferenceChangeListener(onChange);
        super.onPause();
    }

    /** Pip only talks when poked. */
    private void speak() {
        pip.poke();
        Mood mood = Mood.of(Store.spent(this), Store.budget(this));
        TextView bubble = findViewById(R.id.bubble);
        bubble.setText(mood.line(pokes++));
        bubble.setTextColor(mood.ink);
        bubble.setVisibility(View.VISIBLE);
        bubble.announceForAccessibility(bubble.getText());
        pip.removeCallbacks(hush);
        pip.postDelayed(hush, 2600);
    }

    private void render() {
        long budget = Store.budget(this);
        List<Store.Entry> entries = Store.entries(this);
        long spent = Store.spent(this);
        Mood mood = Mood.of(spent, budget);
        ink = mood.ink;

        findViewById(R.id.root).setBackgroundColor(mood.background);
        getWindow().setStatusBarColor(mood.background);
        pip.show(spent, budget);
        pip.setContentDescription(getString(R.string.pip_description, mood.name().toLowerCase(Locale.ROOT)));

        long left = budget - spent;
        text(R.id.left, budget > 0 ? Money.left(left, Store.currency(this)) : getString(R.string.widget_hello));
        text(R.id.of, budget <= 0 ? getString(R.string.hello_detail)
                : getString(left >= 0 ? R.string.left_of : R.string.over_your, Store.money(this, budget)));
        text(R.id.spent, budget > 0 ? getString(R.string.spent_today, Store.money(this, spent)) : "");

        TextView add = findViewById(R.id.add);
        add.setText(budget > 0 ? R.string.add_spending : R.string.set_daily_budget);
        add.setTextColor(mood.background);
        add.setBackgroundTintList(ColorStateList.valueOf(ink));

        AppWidgetManager widgets = AppWidgetManager.getInstance(this);
        boolean placed = widgets.getAppWidgetIds(new ComponentName(this, PipWidget.class)).length > 0;
        TextView pin = findViewById(R.id.pin);
        pin.setTextColor(ink);
        pin.setVisibility(budget > 0 && !placed && widgets.isRequestPinAppWidgetSupported()
                ? View.VISIBLE : View.GONE);

        renderPending();
        renderEntries(entries);
        renderWeek();
        renderSettings(budget);
    }

    private void renderPending() {
        LinearLayout box = findViewById(R.id.pending);
        box.removeAllViews();
        for (Store.Entry e : Store.pending(this)) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.panel);
            card.setPadding(dp(18), dp(14), dp(18), dp(6));

            card.addView(label(getString(R.string.pending_question, Store.money(this, e.cents), e.label), 17, true));
            card.addView(label(getString(R.string.pending_detail), 14, false));

            LinearLayout row = new LinearLayout(this);
            row.addView(action(R.string.count_it, v -> Store.accept(this, e)));
            row.addView(action(R.string.skip_it, v -> Store.skip(this, e.id)));
            row.addView(action(R.string.mute_app, v -> Store.mute(this, e.pkg)));
            card.addView(row);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(12);
            box.addView(card, lp);
        }
    }

    private void renderEntries(List<Store.Entry> entries) {
        LinearLayout box = findViewById(R.id.entries);
        box.removeAllViews();
        box.setVisibility(entries.isEmpty() ? View.GONE : View.VISIBLE);
        java.text.DateFormat clock = DateFormat.getTimeFormat(this);
        for (int i = entries.size() - 1; i >= 0; i--) {
            Store.Entry e = entries.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);

            String when = clock.format(new Date(e.at));
            TextView name = label(e.label.isEmpty() ? when : e.label + ", " + when, 16, false);
            name.setMaxLines(2);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));

            String money = Store.money(this, e.cents);
            row.addView(label(money, 17, true));

            TextView remove = label("\u00D7", 24, false);
            remove.setGravity(Gravity.CENTER);
            remove.setBackgroundResource(R.drawable.key);
            remove.setContentDescription(getString(R.string.remove_amount, money));
            remove.setOnClickListener(v -> Store.remove(this, e.id));
            row.addView(remove, new LinearLayout.LayoutParams(dp(48), dp(48)));
            box.addView(row);
        }
    }

    private void renderWeek() {
        ((TextView) findViewById(R.id.week_title)).setTextColor(ink);
        ((TextView) findViewById(R.id.see_all)).setTextColor(ink);
        LinearLayout box = findViewById(R.id.week);
        box.removeAllViews();
        for (Store.Day d : Store.week(this)) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);

            PipView mini = new PipView(this);
            mini.still();
            mini.show(Math.max(0, d.spent), d.budget);
            mini.setAlpha(d.spent < 0 ? 0.2f : 1f);
            mini.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            col.addView(mini, new LinearLayout.LayoutParams(-1, dp(46)));

            TextView day = label(d.date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.getDefault()), 13, true);
            day.setGravity(Gravity.CENTER);
            col.addView(day);

            // Whole units are enough here, and they fit under each day.
            TextView total = label(d.spent < 0 ? "\u2013" : Store.money(this, Math.round(d.spent / 100.0) * 100), 12, false);
            total.setGravity(Gravity.CENTER);
            total.setMaxLines(1);
            col.addView(total);
            box.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        }
    }

    private void renderSettings(long budget) {
        LinearLayout box = findViewById(R.id.settings);
        box.removeAllViews();
        if (budget > 0) {
            setting(box, R.string.daily_budget, Store.money(this, budget),
                    v -> startActivity(AddActivity.budget(this)));
        }
        buttonSettings(box);
        setting(box, R.string.auto_add, getString(canReadNotifications() ? R.string.on : R.string.off),
                v -> explainAutoAdd());
        setting(box, R.string.currency, Store.currency(this), v -> pickCurrency());
        int choices = Store.appChoices(this);
        if (choices > 0) {
            setting(box, R.string.app_choices, getString(R.string.forget), v -> {
                Store.forgetAppChoices(this);
                render();
            });
        }
    }

    private void setting(LinearLayout box, int name, String value, View.OnClickListener tap) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(52));
        row.setBackgroundResource(R.drawable.key);
        row.setOnClickListener(tap);
        row.addView(label(getString(name), 16, false), new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(label(value, 16, true));
        box.addView(row);
    }

    /** Shows the three quick buttons as they look on the widget. Tapping one changes it. */
    private void buttonSettings(LinearLayout box) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.addView(label(getString(R.string.widget_buttons), 16, false), new LinearLayout.LayoutParams(0, -2, 1));
        for (int i = 0; i < Store.BUTTONS; i++) {
            int slot = i;
            long cents = Store.button(this, slot);
            TextView b = label(cents > 0 ? Money.plus(cents) : getString(R.string.hidden), 15, true);
            b.setGravity(Gravity.CENTER);
            b.setMinWidth(dp(56));
            b.setPadding(dp(10), 0, dp(10), 0);
            b.setBackgroundResource(R.drawable.chip);
            b.setContentDescription(getString(R.string.change_button, slot + 1, b.getText()));
            b.setOnClickListener(v -> startActivity(AddActivity.button(this, slot)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(48));
            lp.setMargins(dp(6), 0, 0, 0);
            row.addView(b, lp);
        }
        box.addView(row);
    }

    private boolean canReadNotifications() {
        String on = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return on != null && on.contains(getPackageName() + "/");
    }

    private void explainAutoAdd() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.auto_add)
                .setMessage(R.string.auto_add_detail)
                .setPositiveButton(R.string.open_settings, (d, w) ->
                        startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
                .setNeutralButton(R.string.app_info, (d, w) ->
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + getPackageName()))))
                .setNegativeButton(R.string.not_now, null)
                .show();
    }

    private void pickCurrency() {
        List<Currency> all = new ArrayList<>(Currency.getAvailableCurrencies());
        all.sort((a, b) -> a.getCurrencyCode().compareTo(b.getCurrencyCode()));
        String[] names = new String[all.size()];
        int current = -1;
        for (int i = 0; i < names.length; i++) {
            Currency c = all.get(i);
            names[i] = c.getCurrencyCode() + "  " + c.getDisplayName();
            if (c.getCurrencyCode().equals(Store.currency(this))) current = i;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.currency)
                .setSingleChoiceItems(names, current, (d, which) -> {
                    Store.setCurrency(this, all.get(which).getCurrencyCode());
                    d.dismiss();
                })
                .show();
    }

    // Small view helpers

    private void text(int id, String s) {
        TextView t = findViewById(id);
        t.setText(s);
        t.setTextColor(ink);
    }

    private TextView label(String s, int sp, boolean strong) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(ink);
        if (strong) t.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        return t;
    }

    private TextView action(int name, View.OnClickListener tap) {
        TextView t = label(getString(name), 16, true);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(0, 0, dp(24), 0);
        t.setMinimumHeight(dp(48));
        t.setBackgroundResource(R.drawable.key);
        t.setOnClickListener(tap);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
