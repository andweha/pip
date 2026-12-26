package app.pip;

import android.app.Notification;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Watches for payment notifications. Runs only if the person grants notification access. */
public class PaymentListener extends NotificationListenerService {
    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.isOngoing() || sbn.getPackageName().equals(getPackageName())) return;
        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) return;
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;

        Bundle x = n.extras;
        CharSequence title = x.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence body = x.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (body == null || body.length() == 0) body = x.getCharSequence(Notification.EXTRA_TEXT);

        String pkg = sbn.getPackageName();
        PaymentParser.Payment p = PaymentParser.parse(pkg,
                title == null ? "" : title.toString(),
                body == null ? "" : body.toString(),
                Store.currency(this));
        if (p == null) return;

        String label = p.label.isEmpty() ? appName(pkg) : p.label;
        Store.payment(this, pkg, p.cents, label, n.when > 0 ? n.when : sbn.getPostTime());
    }

    private String appName(String pkg) {
        PackageManager pm = getPackageManager();
        try {
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return getString(R.string.card_payment);
        }
    }
}
