package app.pip;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Everything Pip remembers, in one small preferences file on the phone. Only today's spending
 * is itemised. Earlier days keep a total, for about a year.
 */
final class Store {
    static final class Entry {
        final String id;
        final long cents;
        final String label;
        final String pkg;   // the app it came from, empty when added by hand
        final long at;

        Entry(String id, long cents, String label, String pkg, long at) {
            this.id = id;
            this.cents = cents;
            this.label = label;
            this.pkg = pkg;
            this.at = at;
        }

        JSONObject json() throws JSONException {
            return new JSONObject().put("id", id).put("cents", cents).put("label", label)
                    .put("pkg", pkg).put("at", at);
        }

        static Entry from(JSONObject o) {
            return new Entry(o.optString("id"), o.optLong("cents"), o.optString("label"),
                    o.optString("pkg"), o.optLong("at"));
        }
    }

    static final class Day {
        final LocalDate date;
        final long spent;   // -1 when nothing was recorded
        final long budget;

        Day(LocalDate date, long spent, long budget) {
            this.date = date;
            this.spent = spent;
            this.budget = budget;
        }
    }

    private static final int KEEP_DAYS = 400;
    private static final long UNDO_MS = 60_000;
    private static final long SAME_PAYMENT_MS = 3 * 60_000;

    private Store() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("pip", Context.MODE_PRIVATE);
    }

    // Settings

    static long budget(Context c) {
        return prefs(c).getLong("budget", 0);
    }

    static void setBudget(Context c, long cents) {
        prefs(c).edit().putLong("budget", cents).apply();
        PipWidget.refresh(c);
    }

    static String currency(Context c) {
        return prefs(c).getString("currency", Money.defaultCode());
    }

    static void setCurrency(Context c, String code) {
        prefs(c).edit().putString("currency", code).apply();
        PipWidget.refresh(c);
    }

    static String money(Context c, long cents) {
        return Money.format(cents, currency(c));
    }

    // How it looks. Appearances are Palette.AUTOMATIC, LIGHT or DARK.

    static int appearance(Context c) {
        return (int) prefs(c).getLong("appearance", Palette.AUTOMATIC);
    }

    static void setAppearance(Context c, int choice) {
        prefs(c).edit().putLong("appearance", choice).apply();
    }

    static int widgetAppearance(Context c) {
        return (int) prefs(c).getLong("widgetAppearance", Palette.AUTOMATIC);
    }

    static void setWidgetAppearance(Context c, int choice) {
        prefs(c).edit().putLong("widgetAppearance", choice).apply();
        PipWidget.refresh(c);
    }

    /** How see-through the widget's background is, from 0 (solid) to 100 (no background). */
    static int transparency(Context c) {
        return (int) prefs(c).getLong("transparency", 0);
    }

    static void setTransparency(Context c, int percent) {
        prefs(c).edit().putLong("transparency", percent).apply();
        PipWidget.refresh(c);
    }

    // Today

    static synchronized List<Entry> entries(Context c) {
        rollover(c);
        return readList(c, "entries");
    }

    static long spent(Context c) {
        long sum = 0;
        for (Entry e : entries(c)) sum += e.cents;
        return sum;
    }

    static synchronized void add(Context c, long cents, String label, String pkg) {
        if (cents <= 0) return;
        List<Entry> list = entries(c);
        list.add(new Entry(newId(), cents, label, pkg, System.currentTimeMillis()));
        writeList(c, "entries", list);
        PipWidget.refresh(c);
    }

    static synchronized void remove(Context c, String id) {
        List<Entry> list = entries(c);
        list.removeIf(e -> e.id.equals(id));
        writeList(c, "entries", list);
        PipWidget.refresh(c);
    }

    /** The newest entry, for about a minute after it was added. */
    static Entry undoable(Context c) {
        List<Entry> list = entries(c);
        if (list.isEmpty()) return null;
        Entry last = list.get(list.size() - 1);
        long age = System.currentTimeMillis() - last.at;
        return age >= 0 && age < UNDO_MS ? last : null;
    }

    // Payments spotted in notifications

    static synchronized List<Entry> pending(Context c) {
        rollover(c);
        return readList(c, "pending");
    }

    /**
     * Counts a payment from an app the person has approved. The first payment from any other
     * app waits for a yes, so a stray notification can never change the total by itself.
     */
    static synchronized void payment(Context c, String pkg, long cents, String label, long when) {
        if (budget(c) <= 0 || set(c, "muted").contains(pkg)) return;

        // Phones re-post the same notification, and a bank and a wallet often both report
        // one tap of a card. Count it once.
        String key = pkg + "|" + cents + "|" + when / 1000;
        List<String> seen = readStrings(c, "seen");
        if (seen.contains(key)) return;
        seen.add(key);
        while (seen.size() > 50) seen.remove(0);
        prefs(c).edit().putString("seen", new JSONArray(seen).toString()).apply();

        long now = System.currentTimeMillis();
        List<Entry> recent = entries(c);
        recent.addAll(pending(c));
        for (Entry e : recent) {
            if (e.cents == cents && Math.abs(now - e.at) < SAME_PAYMENT_MS) return;
        }

        if (set(c, "trusted").contains(pkg)) {
            add(c, cents, label, pkg);
        } else {
            List<Entry> list = pending(c);
            list.add(new Entry(newId(), cents, label, pkg, now));
            while (list.size() > 5) list.remove(0);
            writeList(c, "pending", list);
            PipWidget.refresh(c);
        }
    }

    /** Count it, and trust this app from now on. */
    static synchronized void accept(Context c, Entry e) {
        putInSet(c, "trusted", e.pkg);
        List<Entry> waiting = pending(c);
        List<Entry> keep = new ArrayList<>();
        List<Entry> counted = entries(c);
        for (Entry p : waiting) {
            if (p.id.equals(e.id)) counted.add(p);
            else keep.add(p);
        }
        writeList(c, "entries", counted);
        writeList(c, "pending", keep);
        PipWidget.refresh(c);
    }

    static synchronized void skip(Context c, String id) {
        List<Entry> list = pending(c);
        list.removeIf(p -> p.id.equals(id));
        writeList(c, "pending", list);
        PipWidget.refresh(c);
    }

    static synchronized void mute(Context c, String pkg) {
        putInSet(c, "muted", pkg);
        List<Entry> list = pending(c);
        list.removeIf(p -> p.pkg.equals(pkg));
        writeList(c, "pending", list);
        PipWidget.refresh(c);
    }

    static int appChoices(Context c) {
        return set(c, "trusted").size() + set(c, "muted").size();
    }

    static void forgetAppChoices(Context c) {
        prefs(c).edit().remove("trusted").remove("muted").apply();
    }

    // The widget's quick buttons

    static final int BUTTONS = 3;
    private static final long[] BUTTON_DEFAULTS = {100, 500, 1000};

    /** What a quick button adds. 0 means the button is hidden. */
    static long button(Context c, int slot) {
        return prefs(c).getLong("button" + slot, BUTTON_DEFAULTS[slot]);
    }

    static void setButton(Context c, int slot, long cents) {
        prefs(c).edit().putLong("button" + slot, cents).apply();
        PipWidget.refresh(c);
    }

    // Days

    /** The last seven days, oldest first, ending with today. */
    static List<Day> week(Context c) {
        long spentToday = spent(c);
        JSONObject history = history(c);
        List<Day> days = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int back = 6; back >= 1; back--) {
            LocalDate d = today.minusDays(back);
            JSONArray row = history.optJSONArray(d.toString());
            days.add(row == null ? new Day(d, -1, 0) : new Day(d, row.optLong(0), row.optLong(1)));
        }
        days.add(new Day(today, spentToday, budget(c)));
        return days;
    }

    /** Every recorded day of a month, newest first. Today is included if it falls in the month. */
    static List<Day> month(Context c, YearMonth month) {
        long spentToday = spent(c);
        JSONObject history = history(c);
        LocalDate today = LocalDate.now();
        List<Day> days = new ArrayList<>();
        for (int n = month.lengthOfMonth(); n >= 1; n--) {
            LocalDate d = month.atDay(n);
            if (d.equals(today)) {
                days.add(new Day(d, spentToday, budget(c)));
                continue;
            }
            JSONArray row = history.optJSONArray(d.toString());
            if (row != null) days.add(new Day(d, row.optLong(0), row.optLong(1)));
        }
        return days;
    }

    /** The first month with anything in it. */
    static YearMonth firstMonth(Context c) {
        spent(c);
        String first = LocalDate.now().toString();
        for (Iterator<String> it = history(c).keys(); it.hasNext(); ) {
            String k = it.next();
            if (k.compareTo(first) < 0) first = k;
        }
        return YearMonth.from(LocalDate.parse(first));
    }

    /** Files yesterday away the first time anything asks about a new day. */
    private static void rollover(Context c) {
        SharedPreferences p = prefs(c);
        String today = LocalDate.now().toString();
        String day = p.getString("day", null);
        if (today.equals(day)) return;
        SharedPreferences.Editor edit = p.edit().putString("day", today);
        if (day != null) {
            long sum = 0;
            for (Entry e : readList(c, "entries")) sum += e.cents;
            JSONObject history = history(c);
            try {
                history.put(day, new JSONArray().put(sum).put(budget(c)));
            } catch (JSONException ignored) {
                // Only non-finite numbers throw here, and these are whole numbers.
            }
            String oldest = LocalDate.now().minusDays(KEEP_DAYS).toString();
            List<String> old = new ArrayList<>();
            for (Iterator<String> it = history.keys(); it.hasNext(); ) {
                String k = it.next();
                if (k.compareTo(oldest) < 0) old.add(k);
            }
            for (String k : old) history.remove(k);
            edit.putString("history", history.toString()).remove("entries").remove("pending");
        }
        edit.apply();
    }

    private static JSONObject history(Context c) {
        try {
            return new JSONObject(prefs(c).getString("history", "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    // Reading and writing

    private static String newId() {
        return Long.toString(System.nanoTime(), 36);
    }

    private static List<Entry> readList(Context c, String key) {
        List<Entry> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString(key, "[]"));
            for (int i = 0; i < a.length(); i++) out.add(Entry.from(a.getJSONObject(i)));
        } catch (JSONException ignored) {
            // Unreadable data is treated as an empty list.
        }
        return out;
    }

    private static void writeList(Context c, String key, List<Entry> list) {
        JSONArray a = new JSONArray();
        try {
            for (Entry e : list) a.put(e.json());
        } catch (JSONException e) {
            return;
        }
        prefs(c).edit().putString(key, a.toString()).apply();
    }

    private static List<String> readStrings(Context c, String key) {
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString(key, "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (JSONException ignored) {
            // Unreadable data is treated as an empty list.
        }
        return out;
    }

    private static Set<String> set(Context c, String key) {
        return new HashSet<>(prefs(c).getStringSet(key, Collections.emptySet()));
    }

    private static void putInSet(Context c, String key, String value) {
        Set<String> s = set(c, key);
        s.add(value);
        prefs(c).edit().putStringSet(key, s).apply();
    }
}
