package app.pip;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** What each day came to, one month at a time, printed as a receipt. */
public class HistoryActivity extends Activity {
    private static final int INK = 0xFF2B2A33;

    private YearMonth month;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_history);
        month = state == null ? YearMonth.now() : YearMonth.parse(state.getString("month", YearMonth.now().toString()));
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.earlier).setOnClickListener(v -> go(-1));
        findViewById(R.id.later).setOnClickListener(v -> go(1));
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("month", month.toString());
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void go(int months) {
        month = month.plusMonths(months);
        render();
    }

    private void render() {
        Mood today = Mood.of(Store.spent(this), Store.budget(this));
        findViewById(R.id.root).setBackgroundColor(today.background);
        getWindow().setStatusBarColor(today.background);
        ((TextView) findViewById(R.id.back)).setTextColor(today.ink);

        ((TextView) findViewById(R.id.month)).setText(
                month.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault())));
        enable(R.id.earlier, month.isAfter(Store.firstMonth(this)));
        enable(R.id.later, month.isBefore(YearMonth.now()));

        List<Store.Day> days = Store.month(this, month);
        LinearLayout list = findViewById(R.id.days);
        list.removeAllViews();
        long total = 0;
        int under = 0;
        for (Store.Day d : days) {
            total += d.spent;
            if (d.spent <= d.budget) under++;
            list.addView(row(d));
        }
        boolean any = !days.isEmpty();
        findViewById(R.id.totals).setVisibility(any ? View.VISIBLE : View.GONE);
        findViewById(R.id.nothing).setVisibility(any ? View.GONE : View.VISIBLE);
        if (any) {
            set(R.id.total, Store.money(this, total));
            set(R.id.average, Store.money(this, Math.round((double) total / days.size())));
            set(R.id.under, getString(R.string.under_value, under, days.size()));
        }
    }

    private View row(Store.Day d) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(46));

        PipView mini = new PipView(this);
        mini.still();
        mini.show(d.spent, d.budget);
        mini.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(mini, new LinearLayout.LayoutParams(dp(38), dp(38)));

        String name = d.date.equals(LocalDate.now()) ? getString(R.string.today)
                : d.date.format(DateTimeFormatter.ofPattern("EEE d", Locale.getDefault()));
        TextView date = text(name, 16, false);
        date.setPadding(dp(12), 0, dp(8), 0);
        row.addView(date, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout amounts = new LinearLayout(this);
        amounts.setOrientation(LinearLayout.VERTICAL);
        TextView spent = text(Store.money(this, d.spent), 17, true);
        spent.setGravity(Gravity.END);
        amounts.addView(spent);
        // Only worth mentioning when it happened.
        if (d.budget > 0 && d.spent > d.budget) {
            TextView over = text(getString(R.string.over_by, Store.money(this, d.spent - d.budget)), 13, false);
            over.setGravity(Gravity.END);
            amounts.addView(over);
        }
        row.addView(amounts);
        return row;
    }

    private TextView text(String s, int sp, boolean strong) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(INK);
        t.setTypeface(Typeface.create(Typeface.MONOSPACE, strong ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    private void set(int id, String s) {
        ((TextView) findViewById(id)).setText(s);
    }

    private void enable(int id, boolean on) {
        View v = findViewById(id);
        v.setEnabled(on);
        v.setAlpha(on ? 1f : 0.25f);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
