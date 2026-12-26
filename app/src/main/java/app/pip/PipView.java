package app.pip;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.View;

/** Pip inside the app: breathes, blinks, and bounces when poked or fed a new expense. */
public class PipView extends View {
    private static final int FRAME_MS = 33;

    private final PipPainter painter = new PipPainter();
    private final PipPainter.Pose pose = new PipPainter.Pose();
    private float targetLevel = 1f;
    private boolean alive = true;
    private long bouncedAt = -10_000;

    public PipView(Context c) {
        this(c, null);
    }

    public PipView(Context c, AttributeSet attrs) {
        super(c, attrs);
    }

    void show(long spent, long budget) {
        Mood mood = Mood.of(spent, budget);
        float level = Mood.level(spent, budget);
        if (isLaidOut() && (mood != pose.mood || Math.abs(level - targetLevel) > 0.001f)) bounce();
        pose.mood = mood;
        targetLevel = level;
        if (!isLaidOut() || !alive) pose.level = level;
        invalidate();
    }

    /** Draws a single still frame. Used for the small Pips in the week row. */
    void still() {
        alive = false;
    }

    void poke() {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        bounce();
    }

    private void bounce() {
        bouncedAt = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        boolean animate = alive && ValueAnimator.areAnimatorsEnabled();
        if (animate) {
            long now = SystemClock.uptimeMillis();
            double t = now / 1000.0;
            pose.level += (targetLevel - pose.level) * 0.16f;
            pose.sway = (float) Math.sin(t * 1.7);
            // Dead Pip twitches: his eyes swap over with no warning.
            if (pose.mood == Mood.DEAD) pose.sway += 0.5f * (float) Math.sin(t * 23);
            // Nervous Pip can't keep still.
            if (pose.mood == Mood.NERVOUS) pose.sway += 0.35f * (float) Math.sin(t * 31);
            pose.look = (float) Math.max(-1, Math.min(1, Math.sin(t * 0.55) * 2.2));
            pose.blink = now % 3700 < 130 ? 1f : 0f;
            float since = (now - bouncedAt) / 1000f;
            float wobble = since < 1.2f ? (float) (Math.exp(-3.2 * since) * Math.cos(since * 19)) : 0f;
            pose.squash = 0.12f * (float) Math.sin(t * 2.3) + 1.6f * wobble;
        } else {
            pose.level = targetLevel;
        }

        float size = Math.min(getWidth(), getHeight());
        canvas.save();
        canvas.translate((getWidth() - size) / 2f, getHeight() - size);
        painter.draw(canvas, size, pose);
        canvas.restore();

        if (animate) postInvalidateDelayed(FRAME_MS);
    }
}
