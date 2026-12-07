package dev.a13.pill;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

/** Foreground-only dim clock; normal Android power and keyguard behavior is preserved. */
public final class AodDisplayActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = this::finish;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams attrs = getWindow().getAttributes();
        attrs.screenBrightness = .08f;
        getWindow().setAttributes(attrs);
        int style = getIntent().getIntExtra("style_mode", AodClockView.STYLE_ONE_UI_7);
        AodClockView clock = new AodClockView(this, getIntent().getBooleanExtra("style", false), style);
        // Keep tap-to-exit behavior available, but do not show any visible exit prompt.
        clock.setOnClickListener(v -> finish());
        setContentView(clock);
        WindowInsetsController controller = getWindow().getInsetsController();
        if (controller != null) {
            controller.hide(WindowInsets.Type.systemBars());
            controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
        int minutes = Math.max(1, Math.min(15, getIntent().getIntExtra("minutes", 2)));
        handler.postDelayed(timeout, minutes * 60000L);
    }

    @Override protected void onStop() {
        super.onStop();
        finish();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(timeout);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        super.onDestroy();
    }
}
