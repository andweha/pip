package app.pip;

import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** Sets how the widget looks, with the real widget shown above the controls. */
public class WidgetActivity extends Screen {
    private static final int[] LAYOUTS = {R.layout.widget_strip, R.layout.widget_small, R.layout.widget_wide, R.layout.widget_large};
    private static final int[] WIDTHS = {316, 164, 316, 316};
    private static final int[] HEIGHTS = {76, 176, 164, 300};

    private FrameLayout stage;
    private TextView percent;
    private int size = 2;

    @Override
    protected void build(Bundle state) {
        // Launchers open this page from the widget's own edit button and expect an answer.
        int id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));

        title(getString(R.string.widget));
        stage = new FrameLayout(this);
        GradientDrawable wallpaper = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0xFF7E93A8, 0xFFB9A9A0, 0xFF5E6B7C});
        wallpaper.setCornerRadius(ui.dp(Ui.CARD_RADIUS));
        stage.setBackground(wallpaper);
        content.addView(stage, new LinearLayout.LayoutParams(-1, ui.dp(332)));

        String[] sizes = {getString(R.string.size_strip), getString(R.string.size_small),
                getString(R.string.size_wide), getString(R.string.size_large)};
        content.addView(new Segmented(ui, sizes, size, choice -> {
            size = choice;
            preview(true);
        }), wide(ui.dp(14)));
        content.addView(ui.note(getString(R.string.resize_note)));

        content.addView(ui.heading(getString(R.string.appearance)));
        String[] looks = {getString(R.string.automatic), getString(R.string.light), getString(R.string.dark)};
        content.addView(new Segmented(ui, looks, Store.widgetAppearance(this), choice -> {
            Store.setWidgetAppearance(this, choice);
            preview(false);
        }));

        LinearLayout heading = ui.row();
        heading.addView(ui.heading(getString(R.string.transparency)), new LinearLayout.LayoutParams(0, -2, 1));
        percent = ui.text("", 17, p.secondary, 500);
        percent.setPadding(0, ui.dp(20), ui.dp(4), 0);
        heading.addView(percent);
        content.addView(heading);
        LinearLayout card = ui.card();
        card.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8));
        SeekBar bar = new SeekBar(this);
        bar.setMax(100);
        bar.setProgress(Store.transparency(this));
        bar.setContentDescription(getString(R.string.transparency));
        bar.setProgressTintList(ColorStateList.valueOf(p.label));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(p.secondary));
        bar.setThumbTintList(ColorStateList.valueOf(p.label));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar b, int value, boolean fromUser) {
                percent.setText(getString(R.string.percent, value));
                View bg = stage.findViewById(R.id.bg);
                if (bg instanceof android.widget.ImageView) {
                    ((android.widget.ImageView) bg).setImageAlpha(PipWidget.backgroundAlpha(value));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar b) { }

            @Override
            public void onStopTrackingTouch(SeekBar b) {
                // The home screen is updated once, when the finger lifts.
                Store.setTransparency(WidgetActivity.this, b.getProgress());
            }
        });
        card.addView(bar, new LinearLayout.LayoutParams(-1, ui.dp(44)));
        content.addView(card);
        content.addView(ui.note(getString(R.string.transparency_note)));

        percent.setText(getString(R.string.percent, Store.transparency(this)));
        preview(false);
    }

    @Override
    protected void onPause() {
        super.onPause();
        // A widget that was just placed gets its first picture here.
        PipWidget.refresh(this);
    }

    private void preview(boolean resized) {
        stage.removeAllViews();
        FrameLayout holder = new FrameLayout(this);
        View widget = PipWidget.build(this, LAYOUTS[size]).apply(getApplicationContext(), holder);
        holder.addView(widget, new FrameLayout.LayoutParams(-1, -1));
        // It's a picture here: taps shouldn't add spending.
        View cover = new View(this);
        cover.setClickable(true);
        cover.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        holder.addView(cover, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ui.dp(WIDTHS[size]), ui.dp(HEIGHTS[size]), Gravity.CENTER);
        stage.addView(holder, lp);
        if (resized) {
            holder.setScaleX(0.9f);
            holder.setScaleY(0.9f);
            holder.setAlpha(0);
            holder.animate().scaleX(1).scaleY(1).alpha(1).setDuration(Motion.LONG).setInterpolator(Motion.SPRING).start();
        }
    }
}
