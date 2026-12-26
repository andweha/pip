package app.pip;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Locale;

/** Amounts are stored as whole hundredths (12.50 becomes 1250), so sums never drift. */
final class Money {
    private Money() {}

    /** "$12.50", or "$12" when there are no cents to show. */
    static String format(long cents, String code) {
        Currency currency = currency(code);
        NumberFormat f = NumberFormat.getCurrencyInstance(Locale.getDefault());
        f.setCurrency(currency);
        int digits = cents % 100 == 0 ? 0 : Math.min(2, currency.getDefaultFractionDigits());
        f.setMinimumFractionDigits(digits);
        f.setMaximumFractionDigits(digits);
        return f.format(cents / 100.0);
    }

    /** "+5" or "+12.50". Leaves out the currency so it fits on a small button. */
    static String plus(long cents) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.getDefault());
        f.setMinimumFractionDigits(cents % 100 == 0 ? 0 : 2);
        f.setMaximumFractionDigits(2);
        return "+" + f.format(cents / 100.0);
    }

    /** What's left, with a real minus sign once it goes below zero. */
    static String left(long cents, String code) {
        return cents < 0 ? "\u2212" + format(-cents, code) : format(cents, code);
    }

    static Currency currency(String code) {
        try {
            return Currency.getInstance(code);
        } catch (Exception e) {
            return Currency.getInstance("USD");
        }
    }

    static String defaultCode() {
        try {
            Currency c = Currency.getInstance(Locale.getDefault());
            if (c != null) return c.getCurrencyCode();
        } catch (Exception ignored) {
            // The locale has no country, so there is no currency to infer.
        }
        return "USD";
    }

    /** Reads "1,234.50", "1.234,50", "1 234,50", "1,00,000" and "4.75". Returns -1 if it can't. */
    static long parse(String raw) {
        String s = raw.replaceAll("[^0-9.,]", "").replaceAll("[.,]+$", "");
        if (s.isEmpty()) return -1;
        int sep = Math.max(s.lastIndexOf('.'), s.lastIndexOf(','));
        String whole = s;
        String cents = "00";
        // One or two digits after the last separator are cents. Three are a thousands group.
        if (sep >= 0 && s.length() - sep - 1 <= 2) {
            whole = s.substring(0, sep);
            cents = (s.substring(sep + 1) + "00").substring(0, 2);
        }
        whole = whole.replaceAll("[.,]", "");
        if (whole.isEmpty()) whole = "0";
        if (whole.length() > 10) return -1;
        return Long.parseLong(whole) * 100 + Long.parseLong(cents);
    }

    /** The ways banks tend to write a currency. */
    static List<String> tokens(String code) {
        List<String> t = new ArrayList<>();
        t.add(code);
        switch (code) {
            case "USD": add(t, "US$", "$"); break;
            case "CAD": add(t, "CA$", "C$", "$"); break;
            case "AUD": add(t, "AU$", "A$", "$"); break;
            case "NZD": add(t, "NZ$", "$"); break;
            case "SGD": add(t, "S$", "$"); break;
            case "HKD": add(t, "HK$", "$"); break;
            case "TWD": add(t, "NT$", "$"); break;
            case "MXN": add(t, "MX$", "$"); break;
            case "ARS": case "CLP": case "COP": add(t, "$"); break;
            case "BRL": add(t, "R$"); break;
            case "EUR": add(t, "€"); break;
            case "GBP": add(t, "£"); break;
            case "INR": add(t, "₹", "Rs.", "Rs"); break;
            case "PKR": case "LKR": case "NPR": add(t, "Rs.", "Rs"); break;
            case "JPY": add(t, "¥", "￥", "円"); break;
            case "CNY": add(t, "¥", "￥", "元"); break;
            case "KRW": add(t, "₩", "원"); break;
            case "ILS": add(t, "₪", "NIS"); break;
            case "TRY": add(t, "₺", "TL"); break;
            case "VND": add(t, "₫", "đ"); break;
            case "PHP": add(t, "₱"); break;
            case "THB": add(t, "฿"); break;
            case "NGN": add(t, "₦"); break;
            case "PLN": add(t, "zł"); break;
            case "UAH": add(t, "₴"); break;
            case "RUB": add(t, "₽"); break;
            case "CZK": add(t, "Kč"); break;
            case "HUF": add(t, "Ft"); break;
            case "SEK": case "NOK": case "DKK": add(t, "kr.", "kr"); break;
            case "MYR": add(t, "RM"); break;
            case "IDR": add(t, "Rp.", "Rp"); break;
            case "ZAR": add(t, "R"); break;
            case "CHF": add(t, "Fr."); break;
            case "AED": add(t, "Dhs.", "Dhs", "Dh"); break;
            default: break;
        }
        return t;
    }

    private static void add(List<String> t, String... more) {
        for (String m : more) t.add(m);
    }
}
