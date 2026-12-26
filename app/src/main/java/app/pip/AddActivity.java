package app.pip;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The keypad that slides up over the home screen. Also sets the budget and the quick buttons. */
public class AddActivity extends Activity {
    private static final String BUDGET = "budget";
    private static final String BUTTON = "button";
    private static final int MAX_WHOLE_DIGITS = 7;

    private boolean budgetMode;
    private int slot = -1;   // the quick button being changed, or -1
    private String typed = "";
    private PipView pip;
    private TextView amount;
    private TextView hint;
    private TextView done;
    private View sheet;
    private LinearLayout keys;
    private LinearLayout chips;

    static Intent expense(Context c) {
        return new Intent(c, AddActivity.class);
    }

    static Intent budget(Context c) {
        return new Intent(c, AddActivity.class).setAction(BUDGET);
    }

    static Intent button(Context c, int slot) {
        return new Intent(c, AddActivity.class).setAction(BUTTON).putExtra("slot", slot);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (BUTTON.equals(getIntent().getAction())) slot = getIntent().getIntExtra("slot", 0);
        budgetMode = slot < 0 && (BUDGET.equals(getIntent().getAction()) || Store.budget(this) <= 0);
        if (state != null) typed = state.getString("typed", "");

        setContentView(R.layout.activity_add);
        pip = findViewById(R.id.pip);
        amount = findViewById(R.id.amount);
        hint = findViewById(R.id.hint);
        done = findViewById(R.id.done);
        sheet = findViewById(R.id.sheet);
        keys = findViewById(R.id.keys);
        chips = findViewById(R.id.chips);

        int pad = dp(20);
        sheet.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(pad, pad, pad, pad + insets.getSystemWindowInsetBottom());
            return insets;
        });
        findViewById(R.id.outside).setOnClickListener(v -> finish());
        sheet.setOnClickListener(v -> { });
        done.setOnClickListener(v -> save(cents()));

        buildKeys();
        if (!budgetMode && slot < 0) buildChips();
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("typed", typed);
    }

    private void buildKeys() {
        boolean hasCents = Money.currency(Store.currency(this)).getDefaultFractionDigits() > 0;
        String[][] rows = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {hasCents ? "." : "", "0", "\u232B"}};
        for (String[] row : rows) {
            LinearLayout line = new LinearLayout(this);
            for (String key : row) {
                TextView k = new TextView(this);
                k.setText(key);
                k.setTextSize(26);
                k.setGravity(Gravity.CENTER);
                k.setTypeface(amount.getTypeface());
                if (!key.isEmpty()) {
                    k.setBackgroundResource(R.drawable.key);
                    k.setOnClickListener(v -> press(key));
                    if (key.equals("\u232B")) k.setContentDescription(getString(R.string.delete_digit));
                }
                line.addView(k, new LinearLayout.LayoutParams(0, dp(58), 1));
            }
            keys.addView(line);
        }
    }

    private void buildChips() {
        for (int i = 0; i < Store.BUTTONS; i++) {
            long cents = Store.button(this, i);
            if (cents <= 0) continue;
            TextView chip = new TextView(this);
            String money = Store.money(this, cents);
            chip.setText(Money.plus(cents));
            chip.setTextSize(17);
            chip.setMaxLines(1);
            chip.setGravity(Gravity.CENTER);
            chip.setTypeface(done.getTypeface());
            chip.setBackgroundResource(R.drawable.chip);
            chip.setContentDescription(getString(R.string.add_amount, money));
            chip.setOnClickListener(v -> save(cents));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1);
            lp.setMargins(dp(4), 0, dp(4), 0);
            chips.addView(chip, lp);
        }
    }

    private void press(String key) {
        sheet.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        int dot = typed.indexOf('.');
        if (key.equals("\u232B")) {
            if (!typed.isEmpty()) typed = typed.substring(0, typed.length() - 1);
        } else if (key.equals(".")) {
            if (dot < 0) typed = (typed.isEmpty() ? "0" : typed) + ".";
        } else if (dot >= 0 ? typed.length() - dot <= 2 : typed.length() < MAX_WHOLE_DIGITS) {
            typed = typed.equals("0") ? key : typed + key;
        }
        render();
    }

    private long cents() {
        return typed.isEmpty() ? 0 : Math.max(0, Money.parse(typed));
    }

    private void render() {
        long cents = cents();
        long budget = budgetMode ? cents : Store.budget(this);
        long spent = budgetMode ? 0 : Store.spent(this) + (slot < 0 ? cents : 0);

        // Pip reacts while you type, so you see what this purchase does before you add it.
        Mood mood = Mood.of(spent, budget);
        pip.show(spent, budget);

        String symbol = Money.currency(Store.currency(this)).getSymbol();
        amount.setText(symbol + (typed.isEmpty() ? "0" : typed));
        if (slot >= 0) {
            hint.setText(cents == 0 ? getString(R.string.button_question)
                    : getString(R.string.button_preview, Money.plus(cents)));
            done.setText(cents == 0 ? R.string.hide_button : R.string.save_button);
        } else if (budgetMode) {
            hint.setText(cents == 0 ? getString(R.string.budget_question)
                    : getString(R.string.budget_month, Store.money(this, Math.round(cents * 30 / 100.0) * 100)));
            done.setText(R.string.set_budget);
        } else {
            long left = budget - spent;
            hint.setText(getString(left >= 0 ? R.string.leaves : R.string.goes_over,
                    Store.money(this, Math.abs(left))));
            done.setText(cents == 0 ? getString(R.string.add)
                    : getString(R.string.add_amount, Store.money(this, cents)));
        }
        boolean ready = cents > 0 || slot >= 0;
        done.setEnabled(ready);
        done.setAlpha(ready ? 1f : 0.35f);

        sheet.setBackgroundTintList(ColorStateList.valueOf(mood.background));
        done.setBackgroundTintList(ColorStateList.valueOf(mood.ink));
        done.setTextColor(mood.background);
        amount.setTextColor(mood.ink);
        hint.setTextColor(mood.ink);
        for (int i = 0; i < chips.getChildCount(); i++) {
            ((TextView) chips.getChildAt(i)).setTextColor(mood.ink);
        }
        for (int r = 0; r < keys.getChildCount(); r++) {
            LinearLayout row = (LinearLayout) keys.getChildAt(r);
            for (int k = 0; k < row.getChildCount(); k++) {
                ((TextView) row.getChildAt(k)).setTextColor(mood.ink);
            }
        }
    }

    private void save(long cents) {
        if (cents <= 0 && slot < 0) return;
        if (slot >= 0) Store.setButton(this, slot, cents);
        else if (budgetMode) Store.setBudget(this, cents);
        else Store.add(this, cents, "", "");
        finish();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
