package app.pip;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

/**
 * Draws Pip, a coin sitting in a slot. He sinks into it as the day's money goes. The widget, the
 * app and the icon all use this one class. Coordinates are on a 200 x 200 grid scaled to fit.
 */
final class PipPainter {
    /** Everything that can change from one frame to the next. */
    static final class Pose {
        Mood mood = Mood.CHILLING;
        float level = 1f;   // 0..1, how much money is left
        float blink = 0f;   // 0..1, 1 means eyes shut
        float squash = 0f;  // -1..1, positive presses him down
    }

    private static final float CX = 100;
    private static final float SLOT = 160;     // the line he disappears behind
    private static final float RADIUS = 71;
    private static final float DEPTH = 88;     // how far he sinks when there's nothing left

    private static final int GOLD_TOP = 0xFFFFDC7C;
    private static final int GOLD_BOTTOM = 0xFFF3A32A;
    private static final int DULL_TOP = 0xFFEADBB6;
    private static final int DULL_BOTTOM = 0xFFC6AB72;
    private static final int INK = 0xFF35220E;
    private static final int METAL = 0xFF45454D;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    PipPainter() {
        fill.setStyle(Paint.Style.FILL);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
    }

    Bitmap bitmap(int px, Pose pose) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        draw(new Canvas(b), px, pose);
        return b;
    }

    void draw(Canvas c, float size, Pose p) {
        c.save();
        c.scale(size / 200f, size / 200f);
        if (p.mood == Mood.DEAD) eaten(c, p);
        else coin(c, p);
        c.restore();
    }

    private void coin(Canvas c, Pose p) {
        boolean sad = p.mood == Mood.SAD;
        int top = sad ? DULL_TOP : GOLD_TOP;
        int bottom = sad ? DULL_BOTTOM : GOLD_BOTTOM;
        float y = SLOT - RADIUS + 2 + (1 - p.level) * DEPTH + 5 * p.squash;

        solid(METAL);
        c.drawRoundRect(12, SLOT - 8, 188, SLOT + 10, 9, 9, fill);

        c.save();
        c.clipRect(0, 0, 200, SLOT + 1);
        shade(y - RADIUS, top, y + RADIUS, bottom);
        c.drawCircle(CX, y, RADIUS, fill);
        stroke(sad ? 0x38705420 : 0x45AD6608, 3);
        c.drawCircle(CX, y, RADIUS - 10, line);
        stroke(0x8CFFFFFF, 4.5f);
        path.reset();
        path.moveTo(CX - RADIUS + 18, y - 21);
        path.quadTo(CX - RADIUS + 28, y - RADIUS + 28, CX - 23, y - RADIUS + 18);
        c.drawPath(path, line);

        // He leans back while there's plenty, and straightens up as he sinks.
        float ease = p.mood == Mood.CHILLING ? Math.min(1, p.level * 1.3f) : 0;
        float eyes = Math.min(y - 8, SLOT - (sad ? 21 : p.mood == Mood.NERVOUS ? 24 : 36));
        c.rotate(-9 * ease, CX, y);
        face(c, p, eyes);
        c.restore();

        if (p.mood != Mood.CHILLING) {
            // Holding on.
            for (int s = -1; s <= 1; s += 2) {
                for (int i = -1; i <= 1; i++) {
                    float x = CX + s * (RADIUS + 3) + i * 9;
                    shade(SLOT - 15, top, SLOT + 6, bottom);
                    c.drawRoundRect(x - 5, SLOT - 14, x + 5, SLOT + 4, 5, 5, fill);
                }
            }
        }
    }

    private void face(Canvas c, Pose p, float y) {
        float open = 1 - 0.88f * p.blink;
        boolean calm = p.mood == Mood.CHILLING;
        float rx = calm ? 5.4f : 6.6f;
        float ry = (calm ? 7.2f : 8.6f) * open;
        for (int s = -1; s <= 1; s += 2) {
            float x = CX + s * 20;
            solid(INK);
            c.drawOval(x - rx, y - ry, x + rx, y + ry, fill);
            if (p.blink < 0.5f) {
                solid(0xFFFFFFFF);
                c.drawCircle(x + 2, y - 3, calm ? 1.7f : 2.2f, fill);
            }
            if (p.mood == Mood.SAD) {
                stroke(INK, 3.4f);
                c.drawLine(x - s * 6, y - 18, x + s * 8, y - 13, line);
            }
        }
        stroke(INK, 4);
        float mouth = y + 19;
        if (calm) {
            path.reset();
            path.moveTo(CX - 10, mouth);
            path.quadTo(CX, mouth + 9, CX + 10, mouth);
            c.drawPath(path, line);
        } else if (p.mood == Mood.NERVOUS) {
            c.drawLine(CX - 6, mouth + 1, CX + 6, mouth + 1, line);
        }
    }

    /** It was never a slot. */
    private void eaten(Canvas c, Pose p) {
        float chew = 3 * p.squash;
        solid(METAL);
        c.drawRoundRect(12, 62, 188, 178, 50, 50, fill);
        path.reset();
        path.addRoundRect(21, 71, 179, 169, 43, 43, Path.Direction.CW);
        solid(0xFF4B1526);
        c.drawPath(path, fill);
        c.save();
        c.clipPath(path);
        solid(0xFFE96C7A);
        c.drawOval(34, 141 - chew, 166, 220 - chew, fill);

        c.save();
        c.translate(0, -chew);
        c.rotate(-13, CX, 128);
        shade(96, GOLD_TOP, 160, GOLD_BOTTOM);
        c.drawCircle(CX, 128, 32, fill);
        stroke(0x45AD6608, 2.4f);
        c.drawCircle(CX, 128, 26, line);
        stroke(INK, 4.2f);
        for (int s = -1; s <= 1; s += 2) {
            float x = CX + s * 11;
            c.drawLine(x - 5, 119, x + 5, 129, line);
            c.drawLine(x + 5, 119, x - 5, 129, line);
        }
        c.drawLine(CX - 6, 141, CX + 6, 141, line);
        c.restore();
        c.restore();

        teeth(c, 38, 69, 162, 90, 8);
        teeth(c, 47, 153, 153, 171, 7);
    }

    private void teeth(Canvas c, float left, float top, float right, float bottom, int count) {
        solid(0xFFFFFBF0);
        c.drawRoundRect(left, top, right, bottom, 6, 6, fill);
        stroke(0x2E000000, 1.6f);
        for (int i = 1; i < count; i++) {
            float x = left + (right - left) * i / count;
            c.drawLine(x, top + 3, x, bottom - 3, line);
        }
    }

    private void solid(int color) {
        fill.setShader(null);
        fill.setColor(color);
    }

    private void shade(float top, int from, float bottom, int to) {
        fill.setColor(0xFF000000);
        fill.setShader(new LinearGradient(0, top, 0, bottom, from, to, Shader.TileMode.CLAMP));
    }

    private void stroke(int color, float width) {
        line.setColor(color);
        line.setStrokeWidth(width);
    }
}
