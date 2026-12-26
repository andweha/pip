# Pip

An Android widget that shows what's left of today's budget, with a character called Pip whose
mood follows your spending. At midnight he starts fresh.

| Mood | When | Change it in `Mood.java` |
|---|---|---|
| Chilling | up to 70% of the budget spent | `CHILLING_UNTIL` |
| Nervous | up to 100% | `NERVOUS_UNTIL` |
| Sad | up to 150% | `SAD_UNTIL` |
| Dead | beyond that | |

Pip is a coin sitting in a slot. He starts the day standing proud and sinks as the money goes, so
you can read him from across the room. Go far enough over and it turns out it was never a slot.

![The widget in each mood](preview.png)

## Get it on your phone

**With Android Studio:** open this folder, let it sync, plug in your phone and press Run.

**Without installing anything:** push this folder to a GitHub repository. The included workflow
builds the app. Open the Actions tab, choose the latest run, download `pip-apk`, unzip it, and
open the APK on your phone.

Needs Android 8 or newer.

## Set it up

1. Open Pip and set a daily budget.
2. Tap "Add widget to home screen", or add it from your launcher's widget list.
3. To resize it, press and hold the widget, let go, then drag its edges. It has five layouts, from
   a small strip to a large one with a chart, and switches between them as it grows.
4. Settings > Widget sets its light or dark look and how transparent it is. The app's own light or
   dark mode is under Settings > Appearance.
5. Optional: turn on Settings > Add automatically. If the switch is greyed out (Android 13 and newer
   do this to apps installed from a file), open App info, tap the three dots, choose "Allow
   restricted settings", then try again.

## Adding spending

- **One tap:** the quick buttons, in the app and on the wide and large widgets. They start at 1, 5
  and 10. Change them in Settings, or save one empty to hide it.
- **Keypad:** the + button opens it over your home screen. Pip reacts as you type.
- **No taps:** payment notifications. The first one from each app asks before it counts. After you
  say yes, that app's payments are added by themselves.

Undo shows on the widget for about a minute. You can remove anything from today in the app.

## Spending

Tap the seven-day chart to see a month: its total at the top, a chart you can slide a finger along,
and what each day came to. Anything over that day's budget is red. Totals are kept for 400 days.
Individual purchases are kept only for the current day.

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
| `Mood.java` | Mood thresholds, accent colors and what Pip says when tapped |
| `PipPainter.java`, `PipView.java` | Draws Pip, and his breathing and blinking in the app |
| `PipWidget.java` | The widget and its sizes |
| `Palette.java`, `Ui.java`, `Motion.java` | Colors, shared parts and movement |
| `RollingText.java`, `Meter.java`, `Bars.java`, `Segmented.java` | Custom controls |
| `MainActivity.java`, `SpendingActivity.java` | Today, and spending by month |
| `SettingsActivity.java`, `WidgetActivity.java` | Settings |
| `AddActivity.java` | The keypad sheet |
| `PaymentListener.java`, `PaymentParser.java` | Finding payments in notifications |
| `Store.java` | Everything that's saved |

Plain Java with no libraries. The widget redraws only when something changes.
