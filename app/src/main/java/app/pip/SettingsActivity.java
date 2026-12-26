package app.pip;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Currency;
import java.util.List;

/** The few things there are to change. */
public class SettingsActivity extends Screen {
    private LinearLayout budget;
    private LinearLayout buttons;
    private LinearLayout payments;

    @Override
    protected void build(Bundle state) {
        title(getString(R.string.settings));

        budget = ui.card();
        content.addView(budget);

        content.addView(ui.heading(getString(R.string.quick_buttons)));
        LinearLayout card = ui.card();
        card.setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(14));
        buttons = ui.row();
        card.addView(buttons);
        content.addView(card);
        content.addView(ui.note(getString(R.string.quick_buttons_note)));

        content.addView(ui.heading(getString(R.string.appearance)));
        String[] looks = {getString(R.string.automatic), getString(R.string.light), getString(R.string.dark)};
        content.addView(new Segmented(ui, looks, Store.appearance(this), choice -> {
            Store.setAppearance(this, choice);
            // Lets the thumb arrive before the page changes color.
            if (Palette.app(this).dark != p.dark) content.postDelayed(this::recreate, 260);
        }));
        LinearLayout widget = ui.card();
        widget.addView(ui.item(getString(R.string.widget), getString(R.string.widget_hint),
                v -> startActivity(new Intent(this, WidgetActivity.class))));
        content.addView(widget, wide(ui.dp(14)));

        content.addView(ui.heading(getString(R.string.payments)));
        payments = ui.card();
        content.addView(payments);
        content.addView(ui.note(getString(R.string.auto_add_note)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        budget.removeAllViews();
        budget.addView(ui.item(getString(R.string.daily_budget), Store.money(this, Store.budget(this)),
                v -> startActivity(AddActivity.budget(this))));
        budget.addView(ui.line());
        budget.addView(ui.item(getString(R.string.currency), Store.currency(this), v -> pickCurrency()));

        buttons.removeAllViews();
        for (int i = 0; i < Store.BUTTONS; i++) {
            int slot = i;
            long cents = Store.button(this, slot);
            TextView b = ui.button(cents > 0 ? Money.plus(cents) : getString(R.string.off), false,
                    v -> startActivity(AddActivity.button(this, slot)));
            b.setContentDescription(getString(R.string.change_button, slot + 1, b.getText()));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ui.dp(52), 1);
            lp.setMarginEnd(i < Store.BUTTONS - 1 ? ui.dp(8) : 0);
            buttons.addView(b, lp);
        }

        payments.removeAllViews();
        payments.addView(ui.item(getString(R.string.auto_add), getString(canReadNotifications() ? R.string.on : R.string.off),
                v -> explainAutoAdd()));
        if (Store.appChoices(this) > 0) {
            payments.addView(ui.line());
            payments.addView(ui.item(getString(R.string.app_choices), getString(R.string.forget), v -> {
                Store.forgetAppChoices(this);
                render();
            }));
        }
    }

    private boolean canReadNotifications() {
        String on = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return on != null && on.contains(getPackageName() + "/");
    }

    private AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this, p.dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);
    }

    private void explainAutoAdd() {
        dialog().setTitle(R.string.auto_add)
                .setMessage(R.string.auto_add_detail)
                .setPositiveButton(R.string.open_settings, (d, w) ->
                        startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
                .setNeutralButton(R.string.app_info, (d, w) ->
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + getPackageName()))))
                .setNegativeButton(R.string.not_now, null)
                .show();
    }

    private void pickCurrency() {
        List<Currency> all = new ArrayList<>(Currency.getAvailableCurrencies());
        all.sort((a, b) -> a.getCurrencyCode().compareTo(b.getCurrencyCode()));
        String[] names = new String[all.size()];
        int current = -1;
        for (int i = 0; i < names.length; i++) {
            Currency c = all.get(i);
            names[i] = c.getCurrencyCode() + "  " + c.getDisplayName();
            if (c.getCurrencyCode().equals(Store.currency(this))) current = i;
        }
        dialog().setTitle(R.string.currency)
                .setSingleChoiceItems(names, current, (d, which) -> {
                    Store.setCurrency(this, all.get(which).getCurrencyCode());
                    d.dismiss();
                    render();
                })
                .show();
    }
}
