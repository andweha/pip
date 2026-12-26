package app.pip;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One month: its total, a chart, and what each day came to. */
public class SpendingActivity extends Screen {
    private YearMonth month;
    private ImageView earlier;
    private ImageView later;
    private TextView monthName;
    private LinearLayout page;
    private RollingText total;
    private TextView caption;
    private Bars chart;
    private LinearLayout summary;
    private LinearLayout list;
    private View listTitle;
    private long monthTotal;

    @Override
    protected void build(Bundle state) {
        month = state == null ? YearMonth.now() : YearMonth.parse(state.getString("month", YearMonth.now().toString()));
        title(getString(R.string.spending));

        LinearLayout switcher = ui.row();
        monthName = ui.text("", 20, p.label, 600);
        switcher.addView(monthName, new LinearLayout.LayoutParams(0, -2, 1));
        earlier = ui.icon(R.drawable.ic_back, p.label, getString(R.string.earlier), v -> go(-1));
        later = ui.icon(R.drawable.ic_next, p.label, getString(R.string.later), v -> go(1));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44));
        gap.setMarginEnd(ui.dp(8));
        switcher.addView(earlier, gap);
        switcher.addView(later, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
        content.addView(switcher, wide(0));

        page = ui.column();
        LinearLayout card = ui.card();
        card.setPadding(ui.dp(18), ui.dp(16), ui.dp(18), ui.dp(14));
        caption = ui.text("", 15, p.secondary, 500);
        card.addView(caption);
        total = new RollingText(this, ui.dp(44), p.label, false);
        card.addView(total, wide(ui.dp(2)));
        chart = new Bars(this, p);
        chart.onSelect(this::describe);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, ui.dp(168));
        size.topMargin = ui.dp(16);
        card.addView(chart, size);
        page.addView(card, wide(ui.dp(14)));

        summary = ui.card();
        page.addView(summary, wide(ui.dp(14)));
        listTitle = ui.heading(getString(R.string.daily_totals));
        page.addView(listTitle);
        list = ui.card();
        page.addView(list);
        content.addView(page);
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("month", month.toString());
    }

    private void go(int step) {
        // The old month leaves one way and the new one follows it in.
        float distance = ui.dp(48) * step;
        page.animate().alpha(0).translationX(-distance).setDuration(140).setInterpolator(Motion.GLIDE)
                .withEndAction(() -> {
                    month = month.plusMonths(step);
                    render();
                    page.setTranslationX(distance);
                    page.animate().alpha(1).translationX(0).setDuration(Motion.LONG)
                            .setInterpolator(Motion.GLIDE).withEndAction(null).start();
                }).start();
    }

    private void render() {
        monthName.setText(month.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault())));
        enable(earlier, month.isAfter(Store.firstMonth(this)));
        enable(later, month.isBefore(YearMonth.now()));

        List<Store.Day> recorded = Store.month(this, month);
        monthTotal = 0;
        int within = 0;
        for (Store.Day d : recorded) {
            monthTotal += d.spent;
            if (d.spent <= d.budget) within++;
        }
        describe(null);

        // The chart needs every day of the month, with gaps where nothing was recorded.
        List<Store.Day> all = new ArrayList<>();
        for (int n = 1; n <= month.lengthOfMonth(); n++) {
            Store.Day day = new Store.Day(month.atDay(n), -1, 0);
            for (Store.Day d : recorded) if (d.date.getDayOfMonth() == n) day = d;
            all.add(day);
        }
        chart.show(all, true);

        summary.removeAllViews();
        list.removeAllViews();
        boolean any = !recorded.isEmpty();
        summary.setVisibility(any ? View.VISIBLE : View.GONE);
        list.setVisibility(any ? View.VISIBLE : View.GONE);
        listTitle.setVisibility(any ? View.VISIBLE : View.GONE);
        if (!any) return;

        summary.addView(ui.item(getString(R.string.average),
                Store.money(this, Math.round((double) monthTotal / recorded.size())), null));
        summary.addView(ui.line());
        summary.addView(ui.item(getString(R.string.within_budget),
                getString(R.string.days_of, within, recorded.size()), null));
        for (Store.Day d : recorded) {
            if (list.getChildCount() > 0) list.addView(ui.line());
            list.addView(day(d));
        }
    }

    /** The heading over the chart: the whole month, or the day under the finger. */
    private void describe(Store.Day d) {
        caption.setText(d == null ? getString(R.string.month_total)
                : d.date.format(DateTimeFormatter.ofPattern("EEEE d", Locale.getDefault())));
        total.setText(Store.money(this, d == null ? monthTotal : d.spent), d == null);
    }

    private View day(Store.Day d) {
        LinearLayout row = ui.row();
        row.setMinimumHeight(ui.dp(56));
        row.setPadding(ui.dp(18), ui.dp(8), ui.dp(18), ui.dp(8));
        String name = d.date.equals(LocalDate.now()) ? getString(R.string.today)
                : d.date.format(DateTimeFormatter.ofPattern("EEEE d", Locale.getDefault()));
        row.addView(ui.text(name, 17, p.label, 400), new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout amounts = ui.column();
        TextView spent = ui.text(Store.money(this, d.spent), 17, p.label, 600);
        spent.setGravity(Gravity.END);
        amounts.addView(spent);
        if (d.budget > 0 && d.spent > d.budget) {
            TextView over = ui.text(getString(R.string.over_by, Store.money(this, d.spent - d.budget)),
                    14, p.dark ? Palette.OVER : 0xFFC93A2E, 500);
            over.setGravity(Gravity.END);
            amounts.addView(over);
        }
        row.addView(amounts);
        return row;
    }

    private static void enable(View v, boolean on) {
        v.setEnabled(on);
        v.setAlpha(on ? 1f : 0.3f);
    }
}
