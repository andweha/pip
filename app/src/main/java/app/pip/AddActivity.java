package app.pip;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.window.OnBackInvokedDispatcher;

/** The keypad sheet, over the home screen or the app. Also sets the budget and the quick buttons. */
public class AddActivity extends Activity {
    private static final String BUDGET = "budget";
    private static final String BUTTON = "button";
    private static final String DELETE = "delete";
    private static final int MAX_WHOLE_DIGITS = 7;

    private Ui ui;
    private Palette p;
    private boolean budgetMode;
    private int slot = -1;   // the quick button being changed, or -1
    private String typed = "";
    private boolean closing;

    private View scrim;
    private LinearLayout sheet;
    private PipView pip;
    private RollingText amount;
    private TextView hint;
    private TextView done;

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
        p = Palette.app(this);
        ui = new Ui(this, p);
        if (BUTTON.equals(getIntent().getAction())) slot = getIntent().getIntExtra("slot", 0);
        budgetMode = slot < 0 && (BUDGET.equals(getIntent().getAction()) || Store.budget(this) <= 0);
        if (state != null) typed = state.getString("typed", "");

        FrameLayout root = new FrameLayout(this);
        scrim = new View(this);
        scrim.setBackgroundColor(0x73000000);
        scrim.setOnClickListener(v -> close());
        scrim.setContentDescription(getString(R.string.close));
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        root.addView(buildSheet(), new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(root);
        // Draw behind the system bars, so the dimming covers the whole screen.
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            int lightBar = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(p.dark ? 0 : lightBar, lightBar);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::close);
        }
        render();
        if (state == null) enter();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("typed", typed);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        close();   // Android 12 and older. Newer versions use the callback above.
    }

    private View buildSheet() {
        sheet = ui.column();
        android.graphics.drawable.GradientDrawable shape = ui.round(p.dark ? p.card : p.background, 0);
        float r = ui.dp(32);
        shape.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
        sheet.setBackground(shape);
        int side = ui.dp(20);
        sheet.setPadding(side, ui.dp(8), side, ui.dp(16));
        sheet.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(side, ui.dp(8), side, ui.dp(16) + insets.getSystemWindowInsetBottom());
            return insets;
        });
        sheet.setClickable(true);

        // Everything above the keys can be dragged down to dismiss.
        LinearLayout head = ui.column();
        head.setGravity(Gravity.CENTER_HORIZONTAL);
        View grabber = new View(this);
        grabber.setBackground(ui.round(p.separator, 3));
        head.addView(grabber, new LinearLayout.LayoutParams(ui.dp(38), ui.dp(5)));
        pip = new PipView(this);
        pip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams pipSize = new LinearLayout.LayoutParams(ui.dp(128), ui.dp(128));
        pipSize.topMargin = ui.dp(6);
        head.addView(pip, pipSize);
        amount = new RollingText(this, ui.dp(58), p.label, true);
        head.addView(amount, new LinearLayout.LayoutParams(-1, -2));
        hint = ui.text("", 16, p.secondary, 500);
        hint.setGravity(Gravity.CENTER);
        head.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        head.setOnTouchListener(this::drag);
        sheet.addView(head);

        if (!budgetMode && slot < 0) buildQuickButtons();
        buildKeys();
        done = ui.button("", true, v -> save(cents()));
        sheet.addView(done, new LinearLayout.LayoutParams(-1, ui.dp(54)));
        return sheet;
    }

    private void buildQuickButtons() {
        LinearLayout row = ui.row();
        for (int i = 0; i < Store.BUTTONS; i++) {
            long cents = Store.button(this, i);
            if (cents <= 0) continue;
            TextView b = ui.button(Money.plus(cents), false, v -> save(cents));
            b.setContentDescription(getString(R.string.add_amount, Store.money(this, cents)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ui.dp(46), 1);
            lp.setMargins(ui.dp(4), 0, ui.dp(4), 0);
            row.addView(b, lp);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = ui.dp(16);
        sheet.addView(row, lp);
    }

    private void buildKeys() {
        boolean hasCents = Money.currency(Store.currency(this)).getDefaultFractionDigits() > 0;
        String[][] rows = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {hasCents ? "." : "", "0", DELETE}};
        LinearLayout keys = ui.column();
        keys.setPadding(0, ui.dp(8), 0, ui.dp(10));
        for (String[] row : rows) {
            LinearLayout line = ui.row();
            for (String key : row) {
                View k;
                if (key.equals(DELETE)) {
                    k = ui.icon(R.drawable.ic_delete, p.label, null, null);
                    k.setContentDescription(getString(R.string.delete_digit));
                } else {
                    TextView t = ui.text(key, 27, p.label, 500);
                    t.setGravity(Gravity.CENTER);
                    k = t;
                }
                if (!key.isEmpty()) {
                    k.setBackground(ui.touchable(0, 20));
                    k.setOnClickListener(v -> press(key));
                    Motion.press(k);
                }
                line.addView(k, new LinearLayout.LayoutParams(0, ui.dp(56), 1));
            }
            keys.addView(line);
        }
        sheet.addView(keys);
    }

    private void press(String key) {
        sheet.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        long before = cents();
        int dot = typed.indexOf('.');
        if (key.equals(DELETE)) {
            if (!typed.isEmpty()) typed = typed.substring(0, typed.length() - 1);
        } else if (key.equals(".")) {
            if (dot < 0) typed = (typed.isEmpty() ? "0" : typed) + ".";
        } else if (dot >= 0 ? typed.length() - dot <= 2 : typed.length() < MAX_WHOLE_DIGITS) {
            typed = typed.equals("0") ? key : typed + key;
        }
        amount.setText(display(), cents() >= before);
        render();
    }

    private long cents() {
        return typed.isEmpty() ? 0 : Math.max(0, Money.parse(typed));
    }

    private String display() {
        return Money.currency(Store.currency(this)).getSymbol() + (typed.isEmpty() ? "0" : typed);
    }

    private void render() {
        long cents = cents();
        long budget = budgetMode ? cents : Store.budget(this);
        long spent = budgetMode ? 0 : Store.spent(this) + (slot < 0 ? cents : 0);

        // Pip reacts while you type, so you see what this purchase does before you add it.
        pip.show(spent, budget);
        amount.setText(display(), true);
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
        done.animate().alpha(ready ? 1f : 0.35f).setDuration(Motion.SHORT).start();
    }

    private void save(long cents) {
        if (closing || cents <= 0 && slot < 0) return;
        if (slot >= 0) Store.setButton(this, slot, cents);
        else if (budgetMode) Store.setBudget(this, cents);
        else Store.add(this, cents, "", "");
        close();
    }

    // Moving the sheet

    private void enter() {
        scrim.setAlpha(0);
        sheet.setVisibility(View.INVISIBLE);
        sheet.post(() -> {
            sheet.setTranslationY(sheet.getHeight());
            sheet.setVisibility(View.VISIBLE);
            sheet.animate().translationY(0).setDuration(Motion.LONG).setInterpolator(Motion.GLIDE).start();
            scrim.animate().alpha(1).setDuration(Motion.LONG).setInterpolator(Motion.GLIDE).start();
        });
    }

    private void close() {
        if (closing) return;
        closing = true;
        scrim.animate().alpha(0).setDuration(300).setInterpolator(Motion.GLIDE).start();
        sheet.animate().translationY(sheet.getHeight()).setDuration(340).setInterpolator(Motion.GLIDE)
                .withEndAction(this::finish).start();
    }

    private float grabbedAt;
    private VelocityTracker speed;

    private boolean drag(View v, MotionEvent e) {
        if (closing) return true;
        // Measured on screen, because the sheet moves under the finger.
        MotionEvent onScreen = MotionEvent.obtain(e);
        onScreen.setLocation(e.getRawX(), e.getRawY());
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                grabbedAt = e.getRawY();
                speed = VelocityTracker.obtain();
                speed.addMovement(onScreen);
                break;
            case MotionEvent.ACTION_MOVE:
                speed.addMovement(onScreen);
                float pulled = Math.max(0, e.getRawY() - grabbedAt);
                sheet.setTranslationY(pulled);
                scrim.setAlpha(1 - pulled / sheet.getHeight());
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                speed.computeCurrentVelocity(1000);
                boolean flung = speed.getYVelocity() > ui.dp(700);
                speed.recycle();
                if (flung || sheet.getTranslationY() > sheet.getHeight() / 3f) {
                    close();
                } else {
                    sheet.animate().translationY(0).setDuration(Motion.LONG).setInterpolator(Motion.SPRING).start();
                    scrim.animate().alpha(1).setDuration(Motion.SHORT).start();
                }
                break;
            default:
                break;
        }
        onScreen.recycle();
        return true;
    }
}
