package dev.a13.pill;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.text.format.DateFormat;
import android.view.View;

import java.util.Date;

/**
 * Standalone LCD AOD-style clock. It cannot use Samsung's missing native AOD service,
 * so it mirrors the lock-screen clock format and follows One UI 7/8/9-inspired layouts.
 */
final class AodClockView extends View {
    static final int STYLE_ONE_UI_7 = 7;
    static final int STYLE_ONE_UI_8 = 8;
    static final int STYLE_ONE_UI_9 = 9;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chip = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean wallpaperStyle;
    private final int styleMode;
    private final Runnable refresh = new Runnable() {
        @Override public void run() { invalidate(); postDelayed(this, 5000); }
    };

    AodClockView(Context c, boolean wallpaperStyle, int styleMode) {
        super(c);
        this.wallpaperStyle = wallpaperStyle;
        this.styleMode = (styleMode == STYLE_ONE_UI_8 || styleMode == STYLE_ONE_UI_9) ? styleMode : STYLE_ONE_UI_7;
        setContentDescription("Always-on style clock and battery status.");
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(refresh);
        post(refresh);
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(refresh);
        super.onDetachedFromWindow();
    }

    private void text(Canvas c, String s, float x, float y, float size, int color, String font, int style) {
        p.setTypeface(Typeface.create(font, style));
        p.setTextSize(size);
        p.setColor(color);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(s, x, y, p);
    }

    private void leftText(Canvas c, String s, float x, float y, float size, int color, String font, int style) {
        p.setTypeface(Typeface.create(font, style));
        p.setTextSize(size);
        p.setColor(color);
        p.setTextAlign(Paint.Align.LEFT);
        c.drawText(s, x, y, p);
    }

    private int[] batteryState() {
        Intent b = getContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return new int[]{-1, 0, 0};
        return new int[]{
            b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
            b.getIntExtra(BatteryManager.EXTRA_SCALE, 0),
            b.getIntExtra(BatteryManager.EXTRA_STATUS, 0)
        };
    }

    private String batteryLabel() {
        int[] battery = batteryState();
        int level = battery[0], scale = battery[1], status = battery[2];
        if (level < 0 || scale <= 0) return "";
        int pc = Math.max(0, Math.min(100, Math.round(100f * level / scale)));
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
        return charging ? pc + "% • Charging" : pc + "%";
    }

    private String lockscreenTime(Date now) {
        // One UI 6.1+ AOD follows the lock-screen clock format. Mirror the system time formatter.
        return DateFormat.getTimeFormat(getContext()).format(now);
    }

    private void drawBackdrop(Canvas c, float w, float h) {
        c.drawColor(Color.BLACK);
        if (wallpaperStyle || styleMode == STYLE_ONE_UI_7) {
            bg.setShader(new RadialGradient(
                w * .50f, h * .28f, Math.max(w, h) * .72f,
                new int[]{Color.rgb(27, 36, 54), Color.rgb(11, 16, 24), Color.BLACK},
                null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, bg);
            bg.setShader(null);
        } else if (styleMode == STYLE_ONE_UI_8) {
            bg.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{Color.rgb(16, 20, 28), Color.rgb(9, 11, 16), Color.BLACK},
                null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, bg);
            bg.setShader(null);
        } else {
            bg.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{Color.rgb(15, 20, 30), Color.rgb(6, 8, 12)},
                null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, bg);
            bg.setShader(null);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density));
            stroke.setColor(0x18ffffff);
            c.drawRoundRect(new RectF(18, 18, w - 18, h - 18), 32, 32, stroke);
        }
    }

    private void drawChip(Canvas c, float cx, float cy, float width, float height, String left, String right) {
        RectF rect = new RectF(cx - width / 2f, cy - height / 2f, cx + width / 2f, cy + height / 2f);
        chip.setColor(0x1fffffff);
        c.drawRoundRect(rect, height / 2f, height / 2f, chip);
        leftText(c, left, rect.left + height * .45f, cy + height * .12f, height * .34f, 0xffe8edf6, "sans-serif-medium", Typeface.NORMAL);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setTextSize(height * .34f);
        p.setColor(0xffaeb8c8);
        c.drawText(right, rect.right - height * .45f, cy + height * .12f, p);
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
        if (w <= 0 || h <= 0) return;

        drawBackdrop(c, w, h);

        long minute = System.currentTimeMillis() / 60000L;
        float driftX = (((int) (minute % 5)) - 2) * 2.5f * d;
        float driftY = (((int) ((minute / 5) % 5)) - 2) * 3.5f * d;
        float x = w / 2f + driftX;
        float y = h * .39f + driftY;

        Date now = new Date();
        String time = lockscreenTime(now);
        String date = DateFormat.format("EEE, d MMM", now).toString();
        String battery = batteryLabel();

        switch (styleMode) {
            case STYLE_ONE_UI_8: {
                float clockSize = Math.min(86 * d, w * .22f);
                text(c, date.toUpperCase(), x, y - clockSize * .92f, 14.5f * d, 0xff8fa0b8, "sans-serif-medium", Typeface.NORMAL);
                text(c, time, x, y, clockSize, 0xfff4f7fd, "sans-serif", Typeface.BOLD);
                if (!battery.isEmpty()) {
                    drawChip(c, x, y + 50 * d, Math.min(210 * d, w * .62f), 34 * d, battery, "One UI 8");
                }
                break;
            }
            case STYLE_ONE_UI_9: {
                float clockSize = Math.min(92 * d, w * .24f);
                text(c, time, x, y - 2 * d, clockSize, 0xfff3f6fd, "sans-serif", Typeface.BOLD);
                drawChip(c, x, y + 42 * d, Math.min(220 * d, w * .66f), 38 * d, date, battery.isEmpty() ? "AOD" : battery);
                if (!battery.isEmpty()) {
                    text(c, "Lock-screen synced clock", x, y + 78 * d, 13 * d, 0xff8e99aa, "sans-serif-medium", Typeface.NORMAL);
                }
                break;
            }
            case STYLE_ONE_UI_7:
            default: {
                float clockSize = Math.min(80 * d, w * .205f);
                text(c, date, x, y - clockSize * .88f, 15f * d, 0xffb3bcc9, "sans-serif-medium", Typeface.NORMAL);
                text(c, time, x, y, clockSize, 0xffe8edf6, "sans-serif-light", Typeface.NORMAL);
                if (!battery.isEmpty()) {
                    drawChip(c, x, y + 44 * d, Math.min(204 * d, w * .60f), 32 * d, battery, "One UI 7");
                }
                break;
            }
        }
    }
}
