package app.pip;

import android.animation.TimeInterpolator;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;

/** The app's movement: one spring and one glide, used everywhere so it all feels related. */
final class Motion {
    /** Leaves quickly and settles for a long time. For things that travel. */
    static final TimeInterpolator GLIDE = new PathInterpolator(0.32f, 0.72f, 0f, 1f);

    /** Arrives with the slightest overshoot. For things that change size or value. */
    static final TimeInterpolator SPRING = t -> {
        if (t >= 1) return 1;
        double damping = 0.82;
        double speed = 11;
        double swing = speed * Math.sqrt(1 - damping * damping);
        return (float) (1 - Math.exp(-damping * speed * t)
                * (Math.cos(swing * t) + damping * speed / swing * Math.sin(swing * t)));
    };

    static final int SHORT = 220;
    static final int LONG = 560;

    private Motion() {}

    /** Sinks a little under the finger and springs back. */
    static void press(View v) {
        v.setOnTouchListener((view, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(120).setInterpolator(GLIDE).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    view.animate().scaleX(1).scaleY(1).setDuration(LONG).setInterpolator(SPRING).start();
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    /** Fades up into place. */
    static void appear(View v, int order) {
        v.setAlpha(0);
        v.setTranslationY(18 * v.getResources().getDisplayMetrics().density);
        v.animate().alpha(1).translationY(0).setStartDelay(35L * order).setDuration(LONG).setInterpolator(GLIDE).start();
    }
}
