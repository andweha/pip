package app.pip;

import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntConsumer;

/** A row of choices with a thumb that slides to the chosen one. */
public class Segmented extends FrameLayout {
    private final View thumb;
    private final LinearLayout row;
    private final Ui ui;
    private int chosen;

    Segmented(Ui ui, String[] options, int chosen, IntConsumer onChoose) {
        super(ui.c);
        this.ui = ui;
        this.chosen = chosen;
        setBackground(ui.round(ui.p.fill, 12));

        thumb = new View(ui.c);
        thumb.setBackground(ui.round(ui.p.dark ? 0xFF5B5B61 : 0xFFFFFFFF, 10));
        thumb.setElevation(ui.p.dark ? 0 : ui.dp(1.5f));
        addView(thumb, new LayoutParams(-1, -1));

        row = ui.row();
        row.setElevation(ui.dp(2));
        for (int i = 0; i < options.length; i++) {
            int index = i;
            TextView t = ui.text(options[i], 15, ui.p.label, 500);
            t.setGravity(Gravity.CENTER);
            t.setMaxLines(1);
            t.setSelected(i == chosen);
            t.setOnClickListener(v -> {
                if (this.chosen == index) return;
                row.getChildAt(this.chosen).setSelected(false);
                t.setSelected(true);
                this.chosen = index;
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                thumb.animate().translationX(cell() * index).setDuration(Motion.LONG)
                        .setInterpolator(Motion.SPRING).start();
                onChoose.accept(index);
            });
            row.addView(t, new LinearLayout.LayoutParams(0, ui.dp(44), 1));
        }
        addView(row, new LayoutParams(-1, -2));
    }

    private int cell() {
        return getWidth() / row.getChildCount();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        int pad = ui.dp(3);
        thumb.layout(pad, pad, cell() - pad, b - t - pad);
        if (changed) thumb.setTranslationX(cell() * chosen);
    }
}
