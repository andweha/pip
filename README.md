# Pip

An Android widget that shows what's left of today's budget, with a character called Pip whose
mood follows your spending. At midnight he starts fresh.

| Mood | When | Change it in `Mood.java` |
|---|---|---|
| Chilling | up to 70% of the budget spent | `CHILLING_UNTIL` |
| Nervous | up to 100% | `NERVOUS_UNTIL` |
| Sad | up to 150% | `SAD_UNTIL` |
| Dead | beyond that | |

Pip is a receipt. He's short and smug in the morning, and prints longer with everything you buy.

![The widget in each mood](preview.png)

## Get it on your phone

**With Android Studio:** open this folder, let it sync, plug in your phone and press Run.

**Without installing anything:** push this folder to a GitHub repository. The included workflow
builds the app. Open the Actions tab, choose the latest run, download `pip-apk`, unzip it, and
open the APK on your phone.

Needs Android 8 or newer.

## Set it up

1. Open Pip and set a daily budget.
2. Tap "Put Pip on my home screen", or add the widget from your launcher. It resizes from 2x2 to
   full width.
3. Optional: tap "Add card payments automatically" and turn Pip on in Settings. If the switch is
   greyed out (Android 13 and newer do this to apps installed from a file), open App info, tap the
   three dots, choose "Allow restricted settings", then try again.

## Adding spending

- **One tap:** the quick buttons on the wide widget. They start at 1, 5 and 10. Tap one under Quick
  buttons in the app to change it, or save it empty to hide it.
- **Three or four taps:** the + button opens a keypad over your home screen. Pip reacts as you type.
- **No taps:** payment notifications. The first one from each app asks before it counts. After you
  say yes, that app's payments are added by themselves.

Undo shows on the widget for about a minute. You can remove anything from today in the app.

## Daily totals

The app shows the last seven days, and "See all" opens every day by month with the total, daily
average and number of days within budget. Totals are kept for 400 days. Individual purchases are
kept only for the current day.

## What it does with notifications

Text is checked on the phone. Only the amount, the shop, the app and the time of a payment are
saved. The app requests no internet permission, so it can't send anything anywhere.

- Refunds, declined payments, money received, bills due and one-time codes are ignored.
- The same amount twice within three minutes counts once, because a bank and a wallet often both
  report one payment. If you really did pay the same amount twice, add the second by hand.
- Only your own currency is read.
- If your bank's wording is missed, add a word to `SPENT` in `PaymentParser.java` and a case to
  `PaymentParserTest.java`.

## Where things are

| File | What it does |
|---|---|
| `Mood.java` | Mood thresholds, colours and what Pip says when you poke him in the app |
| `PipPainter.java` | Draws Pip |
| `PipWidget.java` | The widget |
| `AddActivity.java` | The keypad, for spending, the budget and the quick buttons |
| `MainActivity.java` | The app screen |
| `HistoryActivity.java` | Daily totals by month |
| `PaymentListener.java`, `PaymentParser.java` | Finding payments in notifications |
| `Store.java` | Everything that's saved |

Plain Java with no libraries. The widget redraws only when something changes.
