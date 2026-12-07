package dev.a13.pill;

import android.service.dreams.DreamService;

/** System-managed charging screensaver. Touch dismisses it through the platform. */
public final class AodDreamService extends DreamService {
    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(false);
        int style = getSharedPreferences("a13_aod", MODE_PRIVATE).getInt("style_mode", AodClockView.STYLE_ONE_UI_7);
        boolean wallpaper = getSharedPreferences("a13_aod", MODE_PRIVATE).getBoolean("style", true);
        setContentView(new AodClockView(this, wallpaper, style));
    }
}
