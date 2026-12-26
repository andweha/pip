package app.pip;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Decides whether a notification describes money the person just spent.
 * It is pure text matching: nothing is stored or sent anywhere. To teach it your bank's
 * wording, add words to SPENT or NOT_SPENT.
 */
final class PaymentParser {
    static final class Payment {
        final long cents;
        final String label;

        Payment(long cents, String label) {
            this.cents = cents;
            this.label = label;
        }
    }

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private static final Pattern SPENT = Pattern.compile(
            "\\b(spent|you paid|paid (at|to|for|with)|payment (of|to|at|made)|purchase[ds]?|charged|debited|"
            + "you sent|withdr(ew|awn|awal)|transaction (of|at|for)|used at|approved|"
            + "card ending|ending in \\d{4}|with (visa|mastercard|amex|american express|discover|debit|credit)|"
            + "compra|pagaste|gastaste|has pagado|achat|paiement|vous avez pay\u00e9|"
            + "bezahlt|kartenzahlung|abgebucht|pagamento|hai pagato|hai speso|betaald)\\b"
            + "|[\u2022*x]{2,}\\s?\\d{4}", FLAGS);

    private static final Pattern NOT_SPENT = Pattern.compile(
            "\\b(refund(ed)?|reversed|received|deposit(ed)?|cash\\s?back|declined|failed|unsuccessful|"
            + "otp|one[- ]time|passcode|verification code|requested|requests|request from|is due|due on|"
            + "payment due|statement|reminder|scheduled|upcoming|will be|coupon|promo|offer|"
            + "paid you|sent you|salary|low balance|reembolso|rembours\\w*|erstattung|rimborso)\\b"
            + "|\\d+\\s?% off", FLAGS);

    /** Indian bank texts say both "debited" and "credited", so this only counts on its own. */
    private static final Pattern CREDITED = Pattern.compile("\\bcredited\\b", FLAGS);
    private static final Pattern DEBITED = Pattern.compile("\\b(debited|spent)\\b", FLAGS);

    private static final Pattern BALANCE_BEFORE =
            Pattern.compile("(bal(ance)?|limit|lmt|available|avl|saldo|solde)\\W.{0,12}$", FLAGS);

    private static final Pattern MERCHANT = Pattern.compile(
            "\\b(?:at|to)\\s+(?!your\\b|a/c|ac\\b)([\\p{L}\\d][^.,;:\\n]{1,28}?)"
            + "(?=\\s+(?:on|using|with|for|from|via|ending|was|has)\\b|[.,;:\\n]|$)", FLAGS);

    private PaymentParser() {}

    static Payment parse(String pkg, String title, String text, String currencyCode) {
        String head = title == null ? "" : title.trim();
        String body = text == null ? "" : text.trim();
        String all = head + "\n" + body;

        boolean wallet = pkg.equals("com.google.android.apps.walletnfcrel")
                || pkg.equals("com.google.android.gms")
                || pkg.equals("com.samsung.android.spay");

        if (NOT_SPENT.matcher(all).find()) return null;
        if (!SPENT.matcher(all).find()) return null;
        if (CREDITED.matcher(all).find() && !DEBITED.matcher(all).find()) return null;

        long cents = findAmount(all, currencyCode);
        if (cents <= 0) return null;

        String label = "";
        // Wallet apps put the shop's name in the title.
        if (wallet && findAmount(head, currencyCode) < 0) label = head;
        if (label.isEmpty()) {
            Matcher m = MERCHANT.matcher(body.isEmpty() ? head : body);
            if (m.find()) label = m.group(1).trim();
        }
        return new Payment(cents, label);
    }

    /** The first amount in the person's own currency that isn't a balance or a limit. */
    static long findAmount(String s, String currencyCode) {
        StringBuilder alt = new StringBuilder();
        for (String t : Money.tokens(currencyCode)) {
            if (alt.length() > 0) alt.append('|');
            alt.append(Pattern.quote(t));
        }
        String number = "(\\d{1,3}(?:[ \u00a0\u202f]\\d{3})+(?:[.,]\\d{1,2})?|\\d[\\d.,]*)";
        String gap = "[ \u00a0\u202f]?";
        Pattern p = Pattern.compile(
                "(?<![\\p{L}$])(?:" + alt + ")" + gap + number
                + "|(?<![\\d.,])" + number + gap + "(?:" + alt + ")(?!\\p{L})", FLAGS);
        Matcher m = p.matcher(s);
        while (m.find()) {
            if (BALANCE_BEFORE.matcher(s.substring(0, m.start()) + " ").find()) continue;
            long cents = Money.parse(m.group(1) != null ? m.group(1) : m.group(2));
            if (cents > 0) return cents;
        }
        return -1;
    }
}
