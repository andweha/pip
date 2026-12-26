package app.pip;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** To support your bank, paste one of its notifications here as a new case, then run the tests. */
public class PaymentParserTest {
    private static final String WALLET = "com.google.android.apps.walletnfcrel";
    private static final String BANK = "com.bank";

    @Test
    public void countsMoneySpent() {
        spent("USD", WALLET, "Blue Bottle Coffee",
                "$4.75 with Visa ••1234", 475, "Blue Bottle Coffee");
        spent("USD", BANK, "Transaction alert",
                "You made a $1,204.50 purchase at TRADER JOE'S on Dec 25.", 120450, "TRADER JOE'S");
        spent("USD", BANK, "Chase",
                "Your card ending in 4821 was charged $12.00 at Uber.", 1200, "Uber");
        spent("USD", "com.venmo", "Venmo",
                "You paid Sam $20.00", 2000, null);
        spent("USD", BANK, "Alert",
                "Purchase of €12.00 ($13.10) at Cafe Roma.", 1310, "Cafe Roma");
        spent("INR", "com.sms", "AX-HDFCBK",
                "Rs.500.00 debited from A/c XX1234 on 25-12-26 to swiggy@upi. Avl Bal Rs.10,250.75", 50000, "swiggy@upi");
        spent("INR", "com.sms", "SBI",
                "Avl Bal INR 10,250.75. INR 1,00,000 spent on card XX9876 at CROMA on 25-12", 10000000, "CROMA");
        spent("EUR", BANK, "Kartenzahlung",
                "1.234,56 € bei REWE", 123456, null);
        spent("EUR", BANK, "N26",
                "You spent 4,20 € at Bäckerei Schmidt", 420, "Bäckerei Schmidt");
        spent("EUR", BANK, "Paiement",
                "Achat de 1 234,50 € chez Fnac", 123450, null);
        spent("GBP", "co.uk.getmondo", "Tesco",
                "£7.35 spent at Tesco. Balance £120.10", 735, "Tesco");
        spent("JPY", WALLET, "FamilyMart",
                "¥1,280 with Visa ••9911", 128000, "FamilyMart");
        spent("SEK", BANK, "Swish",
                "Payment of 149 kr to ICA", 14900, "ICA");
        spent("BRL", BANK, "Nubank",
                "Compra de R$ 32,90 aprovada em PADARIA", 3290, null);
        spent("USD", BANK, "Card used",
                "Your Visa was used at Shell for $41.07", 4107, "Shell");
    }

    @Test
    public void ignoresEverythingElse() {
        ignored("USD", "com.venmo", "Venmo",
                "Sam paid you $20.00");
        ignored("USD", BANK, "Refund",
                "Your refund of $30.00 from Target has posted");
        ignored("USD", BANK, "Declined",
                "Your $30.00 purchase at Target was declined");
        ignored("USD", BANK, "Payment due",
                "Your payment of $300 is due on Jan 3");
        ignored("USD", BANK, "Deposit",
                "$2,000.00 deposited to checking");
        ignored("USD", "com.shop", "Sale",
                "Get 20% off your next purchase of $50");
        ignored("USD", BANK, "Alert",
                "Purchase of CA$15.00 at Tim Hortons");
        ignored("USD", "com.chat", "Mia",
                "lunch was $14 lol");
        ignored("INR", "com.sms", "SBI",
                "Rs 5000 credited to your A/c XX1234");
        ignored("INR", "com.sms", "SBI",
                "123456 is your OTP for payment of Rs 500 at Amazon");
    }

    /** Pass a null label to skip checking the shop's name. */
    private static void spent(String currency, String pkg, String title, String text, long cents, String label) {
        PaymentParser.Payment p = PaymentParser.parse(pkg, title, text, currency);
        assertNotNull(text, p);
        assertEquals(text, cents, p.cents);
        if (label != null) assertEquals(text, label, p.label);
    }

    private static void ignored(String currency, String pkg, String title, String text) {
        assertNull(text, PaymentParser.parse(pkg, title, text, currency));
    }
}
