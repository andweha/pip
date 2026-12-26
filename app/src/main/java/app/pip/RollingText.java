package app.pip;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** A large amount whose digits roll when it changes. Shrinks to fit its width. */
public class RollingText extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float maxSize;
    private final boolean centered;
    private String text = "";
    private String old = "";
    private float progress = 1;
    private boolean up;
    private ValueAnimator animator;

    RollingText(Context c, float sizePx, int color, boolean centered) {
        super(c);
        this.maxSize = sizePx;
        this.centered = centered;
        paint.setColor(color);
        paint.setTypeface(Ui.weight(700));
        paint.setLetterSpacing(-0.03f);
        paint.setFontFeatureSettings("tnum");
    }

    /** up says which way the digits travel: up when the amount grew. */
    void setText(String next, boolean up) {
        if (next.equals(text)) return;
        boolean first = text.isEmpty();
        old = text;
        text = next;
        this.up = up;
        setContentDescription(next);
        if (animator != null) animator.cancel();
        if (first) {
            progress = 1;
            invalidate();
            return;
        }
        animator = ValueAnimator.ofFloat(0, 1);
        animator.setDuration(Motion.LONG);
        animator.setInterpolator(Motion.SPRING);
        animator.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), Math.round(maxSize * 1.18f));
    }

    private float fit(String s) {
        paint.setTextSize(maxSize);
        float width = paint.measureText(s);
        return width <= getWidth() || width == 0 ? maxSize : maxSize * getWidth() / width;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float size = fit(text);
        if (progress < 1 && !old.isEmpty()) size = fit(old) + (size - fit(old)) * progress;
        paint.setTextSize(size);
        float baseline = getHeight() / 2f + size * 0.355f;
        float newX = start(text);
        float oldX = start(old);
        float travel = size * 0.42f * (up ? 1 : -1);
        // The old digit is gone before the new one is solid, so they never tangle.
        float leaving = Math.max(0, 1 - progress * 2.6f);
        float arriving = Math.max(0, Math.min(1, (progress - 0.3f) / 0.5f));

        // A currency sign in front stays put and only slides sideways.
        int sign = 0;
        while (sign < text.length() && sign < old.length() && text.charAt(sign) == old.charAt(sign)
                && !Character.isDigit(text.charAt(sign))) sign++;
        if (sign > 0) canvas.drawText(text.substring(0, sign), progress == 1 ? newX : oldX + (newX - oldX) * progress, baseline, paint);

        // Match the rest from the right, so cents stay cents when a digit is added.
        int longest = Math.max(text.length(), old.length()) - sign;
        for (int i = 1; i <= longest; i++) {
            int n = text.length() - i;
            int o = old.length() - i;
            if (n < sign) n = -1;
            if (o < sign) o = -1;
            String now = n >= 0 ? text.substring(n, n + 1) : "";
            String was = o >= 0 ? old.substring(o, o + 1) : "";
            float nx = n >= 0 ? newX + paint.measureText(text, 0, n) : 0;
            float ox = o >= 0 ? oldX + paint.measureText(old, 0, o) : nx;
            if (n < 0) nx = ox;
            if (now.equals(was) || progress == 1) {
                paint.setAlpha(255);
                canvas.drawText(now, progress == 1 ? nx : ox + (nx - ox) * progress, baseline, paint);
                continue;
            }
            float x = ox + (nx - ox) * progress;
            paint.setAlpha(Math.round(255 * leaving));
            canvas.drawText(was, x, baseline - travel * progress, paint);
            paint.setAlpha(Math.round(255 * arriving));
            canvas.drawText(now, x, baseline + travel * (1 - progress), paint);
        }
        paint.setAlpha(255);
    }

    private float start(String s) {
        return centered ? (getWidth() - paint.measureText(s)) / 2 : 0;
    }
}
