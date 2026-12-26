package app.pip;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Handles taps on the widget, the midnight refill, and clock or time zone changes. */
public class ActionReceiver extends BroadcastReceiver {
    static final String ADD = "app.pip.ADD";
    static final String UNDO = "app.pip.UNDO";
    static final String REFRESH = "app.pip.REFRESH";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (ADD.equals(action)) {
            Store.add(context, intent.getLongExtra("cents", 0), "", "");
        } else if (UNDO.equals(action)) {
            Store.remove(context, intent.getStringExtra("id"));
        } else {
            PipWidget.refresh(context);
        }
    }
}
