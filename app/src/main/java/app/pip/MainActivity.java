package app.pip;

import android.animation.LayoutTransition;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Today: Pip, what's left, and what was bought. */
public class MainActivity extends Screen {
    private final Runnable render = this::render;
    private final SharedPreferences.OnSharedPreferenceChangeListener onChange = (prefs, key) -> {
        content.removeCallbacks(render);
        content.post(render);
    };
    private final Map<String, View> entryRows = new HashMap<>();
    private final Runnable hush = () -> hideBubble();

    private PipView pip;
    private TextView bubble;
    private RollingText left;
    private TextView caption;
    private Meter meter;
    private TextView spentText;
    private TextView budgetText;
    private View budgetLine;
    private LinearLayout buttons;
    private LinearLayout pending;
    private View purchasesTitle;
    private LinearLayout purchases;
    private View weekTitle;
    private LinearLayout weekCard;
    private TextView weekTotal;
    private Bars week;
    private TextView pin;
    private long lastLeft;
    private int pokes;

    @Override
    protected void build(Bundle state) {
        LinearLayout top = ui.row();
        top.addView(ui.text(getString(R.string.today), 34, p.label, 700), new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(ui.icon(R.drawable.ic_settings, p.label, getString(R.string.settings),
                v -> startActivity(new Intent(this, SettingsActivity.class))),
                new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
        content.addView(top, wide(ui.dp(4)));

        FrameLayout stage = new FrameLayout(this);
        pip = new PipView(this);
        pip.setOnClickListener(v -> speak());
        FrameLayout.LayoutParams pipSize = new FrameLayout.LayoutParams(-1, ui.dp(232));
        pipSize.topMargin = ui.dp(26);
        stage.addView(pip, pipSize);
        bubble = ui.text("", 15, p.label, 500);
        bubble.setBackground(ui.round(p.card, 18));
        bubble.setPadding(ui.dp(16), ui.dp(9), ui.dp(16), ui.dp(9));
        bubble.setVisibility(View.INVISIBLE);
        stage.addView(bubble, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        content.addView(stage, wide(ui.dp(4)));

        left = new RollingText(this, ui.dp(76), p.label, true);
        content.addView(left, wide(ui.dp(10)));
        caption = ui.text("", 17, p.secondary, 500);
        caption.setGravity(Gravity.CENTER);
        content.addView(caption, wide(0));

        meter = new Meter(this, p.fill);
        LinearLayout.LayoutParams meterSize = new LinearLayout.LayoutParams(-1, ui.dp(8));
        meterSize.setMargins(ui.dp(4), ui.dp(24), ui.dp(4), ui.dp(8));
        content.addView(meter, meterSize);
        LinearLayout line = ui.row();
        line.setPadding(ui.dp(4), 0, ui.dp(4), 0);
        spentText = ui.text("", 14, p.secondary, 500);
        budgetText = ui.text("", 14, p.secondary, 500);
        line.addView(spentText, new LinearLayout.LayoutParams(0, -2, 1));
        line.addView(budgetText);
        budgetLine = line;
        content.addView(line);

        buttons = ui.row();
        content.addView(buttons, wide(ui.dp(22)));
        pending = ui.column();
        content.addView(pending);

        purchasesTitle = ui.heading(getString(R.string.purchases));
        content.addView(purchasesTitle);
        purchases = ui.card();
        purchases.setLayoutTransition(fluid());
        content.addView(purchases);

        weekTitle = ui.heading(getString(R.string.last_seven_days));
        content.addView(weekTitle);
        weekCard = ui.card();
        weekCard.setPadding(ui.dp(18), ui.dp(16), ui.dp(18), ui.dp(14));
        weekCard.setBackground(ui.touchable(p.card, Ui.CARD_RADIUS));
        LinearLayout weekTop = ui.row();
        weekTotal = ui.text("", 22, p.label, 700);
        weekTop.addView(weekTotal, new LinearLayout.LayoutParams(0, -2, 1));
        weekTop.addView(ui.text(getString(R.string.all_days), 15, p.secondary, 500));
        weekTop.addView(ui.icon(R.drawable.ic_next, p.secondary, null, null),
                new LinearLayout.LayoutParams(ui.dp(22), ui.dp(22)));
        weekCard.addView(weekTop);
        week = new Bars(this, p);
        LinearLayout.LayoutParams chart = new LinearLayout.LayoutParams(-1, ui.dp(132));
        chart.topMargin = ui.dp(14);
        weekCard.addView(week, chart);
        weekCard.setOnClickListener(v -> startActivity(new Intent(this, SpendingActivity.class)));
        content.addView(weekCard);

        pin = ui.button(getString(R.string.pin_widget), false, v -> AppWidgetManager.getInstance(this)
                .requestPinAppWidget(new ComponentName(this, PipWidget.class), null, null));
        LinearLayout.LayoutParams pinSize = new LinearLayout.LayoutParams(-1, ui.dp(52));
        pinSize.topMargin = ui.dp(28);
        content.addView(pin, pinSize);

        week.show(Store.week(this), state == null);
        if (state == null) {
            for (int i = 0; i < content.getChildCount(); i++) Motion.appear(content.getChildAt(i), i);
        }
        if (state == null && Store.budget(this) <= 0) startActivity(AddActivity.budget(this));
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Kept while the keypad covers this page, so the amount rolls as the keypad leaves.
        Store.prefs(this).registerOnSharedPreferenceChangeListener(onChange);
        render();
    }

    @Override
    protected void onStop() {
        Store.prefs(this).unregisterOnSharedPreferenceChangeListener(onChange);
        super.onStop();
    }

    private void render() {
        long budget = Store.budget(this);
        long spent = Store.spent(this);
        long remaining = budget - spent;
        boolean ready = budget > 0;
        Mood mood = Mood.of(spent, budget);

        pip.show(spent, budget);
        pip.setContentDescription(getString(R.string.pip_description, mood.name().toLowerCase(Locale.ROOT)));
        left.setText(ready ? Money.left(remaining, Store.currency(this)) : getString(R.string.widget_hello),
                remaining >= lastLeft);
        lastLeft = remaining;
        caption.setText(!ready ? R.string.hello_detail : remaining >= 0 ? R.string.left_today : R.string.over_budget);
        spentText.setText(getString(R.string.amount_spent, Store.money(this, spent)));
        budgetText.setText(getString(R.string.amount_budget, Store.money(this, budget)));
        meter.set(1 - Mood.level(spent, budget), mood.accent(p.dark));
        show(meter, ready);
        show(budgetLine, ready);

        renderButtons(ready);
        renderPending();
        renderPurchases();

        List<Store.Day> days = Store.week(this);
        long total = 0;
        for (Store.Day d : days) total += Math.max(0, d.spent);
        weekTotal.setText(Store.money(this, total));
        week.show(days, false);
        show(weekTitle, ready);
        show(weekCard, ready);

        AppWidgetManager widgets = AppWidgetManager.getInstance(this);
        boolean placed = widgets.getAppWidgetIds(new ComponentName(this, PipWidget.class)).length > 0;
        show(pin, ready && !placed && widgets.isRequestPinAppWidgetSupported());
    }

    private void renderButtons(boolean ready) {
        buttons.removeAllViews();
        if (ready) {
            for (int slot = 0; slot < Store.BUTTONS; slot++) {
                long cents = Store.button(this, slot);
                if (cents <= 0) continue;
                TextView b = ui.button(Money.plus(cents), false, v -> {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    Store.add(this, cents, "", "");
                });
                b.setContentDescription(getString(R.string.add_amount, Store.money(this, cents)));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ui.dp(52), 1);
                lp.setMarginEnd(ui.dp(8));
                buttons.addView(b, lp);
            }
        }
        buttons.addView(ui.button(getString(ready ? R.string.add : R.string.set_daily_budget), true,
                v -> startActivity(ready ? AddActivity.expense(this) : AddActivity.budget(this))),
                new LinearLayout.LayoutParams(0, ui.dp(52), 1.5f));
    }

    private void renderPending() {
        pending.removeAllViews();
        for (Store.Entry e : Store.pending(this)) {
            LinearLayout card = ui.card();
            card.setPadding(ui.dp(18), ui.dp(16), ui.dp(18), ui.dp(16));
            card.addView(ui.text(getString(R.string.pending_question, Store.money(this, e.cents), e.label),
                    17, p.label, 600));
            TextView detail = ui.text(getString(R.string.pending_detail), 14, p.secondary, 400);
            detail.setPadding(0, ui.dp(4), 0, ui.dp(14));
            card.addView(detail);
            LinearLayout row = ui.row();
            choice(row, R.string.count_it, true, v -> Store.accept(this, e));
            choice(row, R.string.skip_it, false, v -> Store.skip(this, e.id));
            choice(row, R.string.mute_app, false, v -> Store.mute(this, e.pkg));
            card.addView(row);
            pending.addView(card, wide(ui.dp(16)));
        }
    }

    private void choice(LinearLayout row, int name, boolean primary, View.OnClickListener tap) {
        TextView b = ui.button(getString(name), primary, tap);
        b.setTextSize(15);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ui.dp(44), 1);
        lp.setMarginEnd(row.getChildCount() < 2 ? ui.dp(8) : 0);
        row.addView(b, lp);
    }

    /** Only touches rows that came or went, so the rest can slide into place. */
    private void renderPurchases() {
        List<Store.Entry> entries = Store.entries(this);
        List<String> ids = new ArrayList<>();
        for (Store.Entry e : entries) ids.add(e.id);
        for (String id : new ArrayList<>(entryRows.keySet())) {
            if (!ids.contains(id)) purchases.removeView(entryRows.remove(id));
        }
        for (Store.Entry e : entries) {
            if (entryRows.containsKey(e.id)) continue;
            View row = purchase(e);
            entryRows.put(e.id, row);
            purchases.addView(row, 0);
        }
        show(purchasesTitle, !entries.isEmpty());
        show(purchases, !entries.isEmpty());
    }

    private View purchase(Store.Entry e) {
        LinearLayout row = ui.row();
        row.setPadding(ui.dp(18), ui.dp(8), ui.dp(8), ui.dp(8));
        row.setMinimumHeight(ui.dp(60));
        LinearLayout names = ui.column();
        TextView name = ui.text(e.label.isEmpty() ? getString(R.string.purchase) : e.label, 17, p.label, 500);
        name.setMaxLines(1);
        names.addView(name);
        names.addView(ui.text(DateFormat.getTimeFormat(this).format(new Date(e.at)), 14, p.secondary, 400));
        row.addView(names, new LinearLayout.LayoutParams(0, -2, 1));

        String money = Store.money(this, e.cents);
        row.addView(ui.text(money, 17, p.label, 600));
        View remove = ui.icon(R.drawable.ic_remove, p.secondary, getString(R.string.remove_amount, money),
                v -> Store.remove(this, e.id));
        remove.setBackground(null);
        row.addView(remove, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
        return row;
    }

    private static LayoutTransition fluid() {
        LayoutTransition t = new LayoutTransition();
        t.setDuration(320);
        for (int type : new int[] {LayoutTransition.APPEARING, LayoutTransition.DISAPPEARING,
                LayoutTransition.CHANGE_APPEARING, LayoutTransition.CHANGE_DISAPPEARING}) {
            t.setInterpolator(type, Motion.GLIDE);
            t.setStartDelay(type, 0);
        }
        return t;
    }

    /** Pip only talks when tapped. */
    private void speak() {
        pip.poke();
        bubble.setText(Mood.of(Store.spent(this), Store.budget(this)).line(pokes++));
        bubble.announceForAccessibility(bubble.getText());
        if (bubble.getVisibility() != View.VISIBLE) {
            bubble.setVisibility(View.VISIBLE);
            bubble.setAlpha(0);
            bubble.setScaleX(0.7f);
            bubble.setScaleY(0.7f);
            bubble.setTranslationY(ui.dp(14));
        }
        bubble.animate().alpha(1).scaleX(1).scaleY(1).translationY(0)
                .setDuration(Motion.LONG).setInterpolator(Motion.SPRING).withEndAction(null).start();
        bubble.removeCallbacks(hush);
        bubble.postDelayed(hush, 2600);
    }

    private void hideBubble() {
        bubble.animate().alpha(0).scaleX(0.9f).scaleY(0.9f).setDuration(Motion.SHORT)
                .setInterpolator(Motion.GLIDE).withEndAction(() -> bubble.setVisibility(View.INVISIBLE)).start();
    }

    private static void show(View v, boolean on) {
        v.setVisibility(on ? View.VISIBLE : View.GONE);
    }
}
