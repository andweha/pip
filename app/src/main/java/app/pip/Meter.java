package app.pip;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** A slim bar showing how much of the budget is used. */
public class Meter extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int track;
    private float value = -1;
    private int color;
    private ValueAnimator animator;

    Meter(Context c, int track) {
        super(c);
        this.track = track;
    }

    void set(float next, int nextColor) {
        if (animator != null) animator.cancel();
        float from = Math.max(0, value);
        int fromColor = value < 0 ? nextColor : color;
        animator = ValueAnimator.ofFloat(0, 1);
        animator.setDuration(Motion.LONG);
        animator.setInterpolator(Motion.SPRING);
        animator.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            value = Math.max(0, Math.min(1, from + (next - from) * t));
            color = Palette.mix(fromColor, nextColor, Math.max(0, Math.min(1, t)));
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas c) {
        float h = getHeight();
        paint.setColor(track);
        c.drawRoundRect(0, 0, getWidth(), h, h / 2, h / 2, paint);
        if (value <= 0) return;
        paint.setColor(color);
        c.drawRoundRect(0, 0, Math.max(h, getWidth() * value), h, h / 2, h / 2, paint);
    }
}
