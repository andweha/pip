package app.pip;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.View;

/** Pip inside the app. He breathes slowly and blinks now and then, and that's all. */
public class PipView extends View {
    private static final int BREATH_MS = 5200;
    private static final int BLINK_EVERY_MS = 5600;
    private static final int BLINK_MS = 200;
    private static final int FADE_MS = 360;
    private static final int SETTLE_MS = 700;

    private final PipPainter painter = new PipPainter();
    private final PipPainter.Pose pose = new PipPainter.Pose();
    private final PipPainter.Pose before = new PipPainter.Pose();
    private float target = 1f;
    private boolean shown;
    private long fadedAt = -10_000;
    private long settledAt = -10_000;

    public PipView(Context c) {
        super(c);
    }

    void show(long spent, long budget) {
        Mood mood = Mood.of(spent, budget);
        target = Mood.level(spent, budget);
        if (!shown) {
            pose.level = target;
        } else if (mood != pose.mood) {
            before.mood = pose.mood;
            before.level = pose.level;
            fadedAt = SystemClock.uptimeMillis();
        }
        pose.mood = mood;
        shown = true;
        invalidate();
    }

    void poke() {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        settledAt = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        boolean animate = ValueAnimator.areAnimatorsEnabled();
        long now = SystemClock.uptimeMillis();
        float fade = 1;
        pose.squash = 0;
        pose.blink = 0;
        if (animate) {
            pose.level += (target - pose.level) * 0.12f;
            pose.squash = 0.14f * (float) Math.sin(now * 2 * Math.PI / BREATH_MS);
            long blink = now % BLINK_EVERY_MS;
            if (blink < BLINK_MS) pose.blink = (float) Math.sin(Math.PI * blink / BLINK_MS);
            float settle = (now - settledAt) / (float) SETTLE_MS;
            if (settle < 1) pose.squash += 0.7f * (float) (Math.sin(Math.PI * 2 * settle) * Math.pow(1 - settle, 2));
            fade = Math.min(1, (now - fadedAt) / (float) FADE_MS);
        } else {
            pose.level = target;
        }

        float size = Math.min(getWidth(), getHeight());
        canvas.save();
        canvas.translate((getWidth() - size) / 2f, getHeight() - size);
        if (fade < 1) {
            // One mood dissolves into the next.
            before.squash = pose.squash;
            canvas.saveLayerAlpha(0, 0, size, size, Math.round(255 * (1 - fade)));
            painter.draw(canvas, size, before);
            canvas.restore();
            canvas.saveLayerAlpha(0, 0, size, size, Math.round(255 * fade));
            painter.draw(canvas, size, pose);
            canvas.restore();
        } else {
            painter.draw(canvas, size, pose);
        }
        canvas.restore();

        if (animate) postInvalidateOnAnimation();
    }
}
