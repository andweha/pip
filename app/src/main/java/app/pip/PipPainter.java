package app.pip;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * Draws Pip. The widget, the app and the icon all use this one class. Coordinates are on a
 * 200 x 200 grid that is scaled to fit. He is a receipt.
 */
final class PipPainter {
    /** Everything that can change from one frame to the next. */
    static final class Pose {
        Mood mood = Mood.CHILLING;
        float level = 1f;   // 0..1, how much money is left
        float look = 0f;    // -1..1, where the eyes point
        float sway = 0f;    // -1..1, idle movement
        float blink = 0f;   // 0..1, 1 means eyes shut
        float squash = 0f;  // -1..1, positive is flatter
    }

    private static final float CX = 100f;
    private static final float BASE = 186f;
    private static final float OUTLINE = 5.5f;

    private static final int PAPER = 0xFFFFFDF6;
    private static final int TEAR = 0xFF5DB4F0;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int ink;
    private float fade;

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
        boolean dead = p.mood == Mood.DEAD;
        ink = p.mood.ink;
        fade = p.mood == Mood.SAD ? 0.12f : dead ? 0.08f : 0f;

        c.save();
        c.scale(size / 200f, size / 200f);

        fill.setColor((ink & 0x00FFFFFF) | (34 << 24));
        float shadow = dead ? 86 : 70;
        c.drawOval(CX - shadow, BASE - 8, CX + shadow, BASE + 8, fill);

        c.save();
        c.translate(CX, BASE);
        c.rotate(p.mood == Mood.CHILLING ? 2.2f * p.sway : dead ? 1.5f * p.sway : 0);
        c.scale(1 + 0.05f * p.squash, 1 - 0.06f * p.squash);
        c.translate(-CX, -BASE);
        if (dead) endlessReceipt(c, p);
        else receipt(c, p);
        c.restore();
        c.restore();
    }

    // The receipt

    /** Short and chubby in the morning. Every purchase prints him a little longer. */
    private void receipt(Canvas c, Pose p) {
        float spent = 1 - p.level;
        boolean sad = p.mood == Mood.SAD;
        float w = 63 - 14 * spent;
        float top = 60 - 44 * spent;
        float bottom = 170;

        legs(c, 20, 166);
        arms(c, p, w, top + 62);
        if (sad) {
            // So long that the end has rolled away across the floor.
            path.reset();
            path.moveTo(CX + 20, 172);
            path.cubicTo(CX + 60, 178, CX + 92, 180, CX + 88, 158);
            path.cubicTo(CX + 84, 142, CX + 62, 148, CX + 66, 162);
            limb(c, 15, PAPER);
        }

        path.reset();
        path.moveTo(CX - w, top + 4);
        zigzag(CX - w, CX + w, top + 4, -8);
        path.lineTo(CX + w, bottom - 4);
        zigzag(CX + w, CX - w, bottom - 4, 8);
        path.close();
        fill.setColor(tone(PAPER));
        c.drawPath(path, fill);
        c.save();
        c.clipPath(path);
        fill.setColor(tone(0xFFE8E2D4));
        c.drawRect(CX + w - 9, top - 8, CX + w, bottom + 8, fill);
        c.restore();
        outline(c);

        // One printed line for each bit spent, then a barcode.
        line.setColor((ink & 0x00FFFFFF) | (120 << 24));
        line.setStrokeWidth(4f);
        for (float y = top + 95; y < bottom - 32; y += 11) {
            c.drawLine(CX - w + 13, y, CX + 4, y, line);
            c.drawLine(CX + w - 29, y, CX + w - 17, y, line);
        }
        fill.setColor(ink);
        float[] bars = {3, 1.6f, 4, 1.6f, 2.4f, 4.6f, 1.6f, 3, 1.6f, 4, 2.4f, 1.6f, 3.4f};
        float x = CX - 32;
        for (float bar : bars) {
            c.drawRect(x, bottom - 25, x + bar, bottom - 11, fill);
            x += bar + 2.4f;
        }
        if (p.mood == Mood.CHILLING) blush(c, top + 49, 40);
        face(c, p, top + 33, 23, top + 57);
    }

    /** Nobody can stop the printer. */
    private void endlessReceipt(Canvas c, Pose p) {
        path.reset();
        path.moveTo(CX - 20, 138);
        path.cubicTo(CX + 112, 136, CX + 112, 159, CX + 20, 158);
        path.cubicTo(CX - 112, 157, CX - 112, 180, CX - 20, 179);
        path.lineTo(CX + 82, 179);
        limb(c, 21, PAPER);

        float w = 48;
        path.reset();
        path.moveTo(CX - w + bend(14, p), 14);
        zigzag(CX - w + bend(14, p), CX + w + bend(14, p), 14, -8);
        for (float y = 14; y <= 150; y += 4) path.lineTo(CX + w + bend(y, p), y);
        for (float y = 150; y >= 14; y -= 4) path.lineTo(CX - w + bend(y, p), y);
        path.close();
        fill.setColor(tone(PAPER));
        c.drawPath(path, fill);
        outline(c);

        fill.setColor(ink);
        fill.setTextSize(13);
        fill.setFakeBoldText(true);
        for (int i = 0; i < 3; i++) {
            float y = 116 + i * 15;
            c.drawText(i == 2 ? "SEND HELP" : "HELP  HELP", CX - 38 + bend(y, p), y, fill);
        }
        c.save();
        c.translate(bend(50, p), 0);
        cursedFace(c, p, 40, 23, 66, 31);
        c.restore();
    }

    private float bend(float y, Pose p) {
        return (11 + 3 * p.sway) * (float) Math.sin((y - 10) / 19);
    }

    private void zigzag(float from, float to, float y, float depth) {
        int teeth = 7;
        float step = (to - from) / teeth;
        for (int i = 0; i < teeth; i++) {
            path.lineTo(from + step * (i + 0.5f), y + depth);
            path.lineTo(from + step * (i + 1), y);
        }
    }

    // Limbs

    private void legs(Canvas c, float apart, float y) {
        line.setColor(ink);
        line.setStrokeWidth(8f);
        for (int s = -1; s <= 1; s += 2) {
            c.drawLine(CX + s * apart, y, CX + s * apart, BASE - 3, line);
            c.drawLine(CX + s * apart, BASE - 3, CX + s * (apart + 9), BASE - 3, line);
        }
    }

    private void arms(Canvas c, Pose p, float w, float y) {
        for (int s = -1; s <= 1; s += 2) {
            float x = CX + s * (w - 1);
            path.reset();
            path.moveTo(x, y);
            if (p.mood == Mood.CHILLING) {
                // One hand on the hip, the other giving a lazy wave.
                if (s < 0) {
                    path.quadTo(x - 24, y + 10, x - 4, y + 26);
                } else {
                    path.quadTo(x + 22, y + 4, x + 22 + 3 * p.sway, y - 24);
                }
            } else if (p.mood == Mood.NERVOUS) {
                path.cubicTo(x + s * 26, y + 8, x + s * 26, y - 22, x + s * 4, y - 20 + 2 * p.sway);
            } else {
                path.quadTo(x + s * 15, y + 12, x + s * 11, y + 36);
            }
            line.setColor(ink);
            line.setStrokeWidth(8f);
            c.drawPath(path, line);
        }
    }

    private void blush(Canvas c, float y, float out) {
        fill.setColor(0xB8FF9DB0);
        for (int s = -1; s <= 1; s += 2) c.drawOval(CX + s * out - 9, y - 5, CX + s * out + 9, y + 5, fill);
    }

    // Faces

    /** Eyes at height y, gap to either side of the middle. The mouth starts at height my. */
    private void face(Canvas c, Pose p, float y, float gap, float my) {
        switch (p.mood) {
            case CHILLING:
                sunglasses(c, y, gap);
                line.setColor(ink);
                line.setStrokeWidth(4.5f);
                path.reset();
                path.moveTo(CX - 13, my + 2);
                path.quadTo(CX + 2, my + 13, CX + 17, my - 3);
                c.drawPath(path, line);
                break;

            case NERVOUS:
                for (int s = -1; s <= 1; s += 2) {
                    float x = CX + s * gap;
                    float ry = Math.max(1.5f, 14f * (1 - p.blink));
                    oval(c, x, y, 13, ry, 0xFFFFFFFF);
                    fill.setColor(ink);
                    c.drawCircle(x + 5 * p.look, y + 1, Math.min(5f, ry), fill);
                    brow(c, x, y - 23, s, 4);
                }
                line.setStrokeWidth(4.5f);
                path.reset();
                path.moveTo(CX - 13, my + 5);
                path.quadTo(CX - 8, my - 1, CX - 4, my + 5);
                path.quadTo(CX, my + 11, CX + 4, my + 5);
                path.quadTo(CX + 8, my - 1, CX + 13, my + 5);
                c.drawPath(path, line);
                drop(c, CX - gap - 31, y - 25 + 3 * p.sway, 1f);
                drop(c, CX + gap + 29, y - 12 - 3 * p.sway, 0.75f);
                break;

            case SAD:
                for (int s = -1; s <= 1; s += 2) {
                    float x = CX + s * gap;
                    // A stream of tears from each eye.
                    line.setColor(TEAR);
                    line.setStrokeWidth(8f);
                    c.drawLine(x + s * 3, y + 9, x + s * 5, y + 35 + 3 * p.sway, line);
                    fill.setColor(ink);
                    c.drawOval(x - 12, y - 13 * (1 - 0.85f * p.blink), x + 12, y + 13, fill);
                    if (p.blink < 0.5f) {
                        fill.setColor(0xFFFFFFFF);
                        c.drawCircle(x + 3.5f, y - 5, 4.6f, fill);
                        c.drawCircle(x - 4.5f, y + 4, 2.6f, fill);
                    }
                    brow(c, x, y - 22, s, 7);
                }
                line.setStrokeWidth(5f);
                path.reset();
                path.moveTo(CX - 11, my + 10);
                path.quadTo(CX, my - 4, CX + 11, my + 10);
                c.drawPath(path, line);
                break;

            default:
                cursedFace(c, p, y, gap, my, gap + 6);
                break;
        }
    }

    /** One eye has gone. The other has seen everything. The teeth are human. */
    private void cursedFace(Canvas c, Pose p, float y, float gap, float my, float mouth) {
        path.reset();
        path.moveTo(CX + mouth * 0.35f, my + 14);
        path.cubicTo(CX + mouth * 0.4f, my + 30, CX + mouth * 0.75f, my + 34 + 3 * p.sway,
                CX + mouth * 0.7f, my + 22);
        limb(c, 13, 0xFFFF7A8E);
        teeth(c, CX - mouth, my, CX + mouth, my + 21, 7);
        line.setColor(ink);
        line.setStrokeWidth(3f);
        c.drawLine(CX - mouth + 3, my + 12, CX + mouth - 3, my + 12, line);
        cursedEyes(c, p, y, gap);
    }

    private void cursedEyes(Canvas c, Pose p, float y, float gap) {
        // The eyes swap jobs as he twitches.
        int staring = p.look > 0.5f ? -1 : 1;
        float x = CX - staring * gap;
        line.setColor(ink);
        line.setStrokeWidth(6.5f);
        c.drawLine(x - 9, y - 9, x + 9, y + 9, line);
        c.drawLine(x + 9, y - 9, x - 9, y + 9, line);

        x = CX + staring * gap;
        oval(c, x, y - 2, 19, 20, 0xFFFFFFFF);
        line.setColor(0xFFE5484D);
        line.setStrokeWidth(2f);
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(i * 60 + 20);
            float dx = (float) Math.cos(a);
            float dy = (float) Math.sin(a);
            c.drawLine(x + dx * 15, y - 2 + dy * 16, x + dx * 9 - dy * 2, y - 2 + dy * 9 + dx * 2, line);
        }
        fill.setColor(ink);
        c.drawCircle(x + 2 * p.sway, y - 2, 3.4f, fill);
    }

    /** A row of far too realistic teeth, with gums. */
    private void teeth(Canvas c, float l, float t, float r, float b, int count) {
        path.reset();
        path.addRoundRect(l, t, r, b, 8, 8, Path.Direction.CW);
        fill.setColor(0xFFFFFBEA);
        c.drawPath(path, fill);
        c.save();
        c.clipPath(path);
        fill.setColor(0xFFE8788C);
        c.drawRect(l, t, r, t + 5, fill);
        line.setColor(ink);
        line.setStrokeWidth(2.2f);
        for (int i = 1; i < count; i++) {
            float x = l + (r - l) * i / count;
            c.drawLine(x, t, x, b, line);
        }
        c.restore();
        line.setColor(ink);
        line.setStrokeWidth(4.5f);
        c.drawPath(path, line);
    }

    private void sunglasses(Canvas c, float y, float gap) {
        int frame = 0xFF1D1B2B;
        line.setColor(frame);
        line.setStrokeWidth(5f);
        c.drawLine(CX - gap - 18, y - 9, CX + gap + 18, y - 9, line);
        for (int s = -1; s <= 1; s += 2) {
            float x = CX + s * gap;
            path.reset();
            path.moveTo(x - 18, y - 10);
            path.lineTo(x + 18, y - 10);
            path.cubicTo(x + 19, y + 9, x + 11, y + 14, x, y + 14);
            path.cubicTo(x - 11, y + 14, x - 19, y + 9, x - 18, y - 10);
            path.close();
            fill.setColor(frame);
            c.drawPath(path, fill);
            line.setColor(frame);
            line.setStrokeWidth(4f);
            c.drawPath(path, line);
            line.setColor(0x8CFFFFFF);
            line.setStrokeWidth(4f);
            c.drawLine(x - 9, y + 4, x - 1, y - 5, line);
        }
    }

    /** Brows that rise toward the middle. */
    private void brow(Canvas c, float x, float y, int side, float tilt) {
        line.setColor(ink);
        line.setStrokeWidth(5f);
        c.drawLine(x - side * 8, y - tilt / 2, x + side * 8, y + tilt / 2 + 1, line);
    }

    // Props

    private void drop(Canvas c, float x, float y, float scale) {
        c.save();
        c.translate(x, y);
        c.scale(scale, scale);
        path.reset();
        path.moveTo(0, -13);
        path.cubicTo(5, -4, 9, 0, 9, 5);
        path.cubicTo(9, 16, -9, 16, -9, 5);
        path.cubicTo(-9, 0, -5, -4, 0, -13);
        path.close();
        fill.setColor(TEAR);
        c.drawPath(path, fill);
        line.setColor(ink);
        line.setStrokeWidth(4f);
        c.drawPath(path, line);
        c.restore();
    }

    // Shapes with an outline

    private void outline(Canvas c) {
        line.setColor(ink);
        line.setStrokeWidth(OUTLINE);
        c.drawPath(path, line);
    }

    private void oval(Canvas c, float x, float y, float rx, float ry, int color) {
        fill.setColor(tone(color));
        c.drawOval(x - rx, y - ry, x + rx, y + ry, fill);
        line.setColor(ink);
        line.setStrokeWidth(OUTLINE);
        c.drawOval(x - rx, y - ry, x + rx, y + ry, line);
    }

    /** Draws the current path as an outlined arm, leg or strap. */
    private void limb(Canvas c, float width, int color) {
        line.setColor(ink);
        line.setStrokeWidth(width + OUTLINE);
        c.drawPath(path, line);
        line.setColor(tone(color));
        line.setStrokeWidth(width - OUTLINE);
        c.drawPath(path, line);
    }

    /** Drains the color out of Pip as things get worse. */
    private int tone(int color) {
        if (fade == 0) return color;
        int grey = 0xBDB8C6;
        int out = color & 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = (color >> shift) & 0xFF;
            int to = (grey >> shift) & 0xFF;
            out |= Math.round(from + (to - from) * fade) << shift;
        }
        return out;
    }
}
