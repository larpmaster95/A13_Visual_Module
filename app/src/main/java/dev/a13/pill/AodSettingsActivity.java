package dev.a13.pill;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import android.content.SharedPreferences;

/** Explicit user control; never launches on screen-off or unlocks the device. */
public final class AodSettingsActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        ScrollView scroll = new ScrollView(this);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(pad, pad, pad, pad);
        layout.setBackgroundColor(0xff10151d);
        scroll.setBackgroundColor(0xff10151d);
        scroll.addView(layout);

        final SharedPreferences prefs = getSharedPreferences("a13_aod", MODE_PRIVATE);

        TextView title = new TextView(this);
        title.setText("A13 Visual Extras\nAlways-on style display");
        title.setTextSize(25);
        title.setTextColor(Color.WHITE);
        layout.addView(title);

        TextView info = new TextView(this);
        info.setText("LCD mode: the screen stays on and uses battery. This AOD mirrors the same time format used by the lock screen, removes the on-screen exit hint, and adds One UI 7/8/9-inspired layouts. Manual sessions are timed; use Power, swipe system bars, or tap to leave. Charging mode uses Android Screen saver if your ROM exposes it.");
        info.setTextSize(16);
        info.setTextColor(0xffc3cbd8);
        info.setPadding(0, pad, 0, pad);
        layout.addView(info);

        Switch wallpaper = new Switch(this);
        wallpaper.setText("Wallpaper-style dark gradient background");
        wallpaper.setTextColor(Color.WHITE);
        wallpaper.setChecked(prefs.getBoolean("style", true));
        wallpaper.setOnCheckedChangeListener((v, on) -> prefs.edit().putBoolean("style", on).apply());
        layout.addView(wallpaper);

        TextView label = new TextView(this);
        label.setText("AOD visual preset");
        label.setTextSize(16);
        label.setTextColor(0xffe8edf6);
        label.setPadding(0, pad, 0, Math.round(8 * getResources().getDisplayMetrics().density));
        layout.addView(label);

        Spinner spinner = new Spinner(this);
        String[] options = {"One UI 7 reference", "One UI 8 reference", "One UI 9 reference"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, options);
        spinner.setAdapter(adapter);
        int saved = prefs.getInt("style_mode", AodClockView.STYLE_ONE_UI_7);
        spinner.setSelection(saved == AodClockView.STYLE_ONE_UI_8 ? 1 : saved == AodClockView.STYLE_ONE_UI_9 ? 2 : 0);
        layout.addView(spinner);

        View divider = new View(this);
        divider.setBackgroundColor(0x22ffffff);
        divider.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Math.round(getResources().getDisplayMetrics().density)));
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) divider.getLayoutParams();
        lp.topMargin = pad; lp.bottomMargin = pad;
        divider.setLayoutParams(lp);
        layout.addView(divider);

        for (int minutes : new int[]{2, 5, 15}) {
            Button button = new Button(this);
            button.setText("Start for " + minutes + " minutes");
            button.setOnClickListener(v -> {
                int styleMode = spinner.getSelectedItemPosition() == 1 ? AodClockView.STYLE_ONE_UI_8 : spinner.getSelectedItemPosition() == 2 ? AodClockView.STYLE_ONE_UI_9 : AodClockView.STYLE_ONE_UI_7;
                prefs.edit().putInt("style_mode", styleMode).putBoolean("style", wallpaper.isChecked()).apply();
                startActivity(new Intent(this, AodDisplayActivity.class)
                    .putExtra("minutes", minutes)
                    .putExtra("style", wallpaper.isChecked())
                    .putExtra("style_mode", styleMode));
            });
            layout.addView(button);
        }

        Button dream = new Button(this);
        dream.setText("Charging screen saver settings");
        dream.setOnClickListener(v -> {
            int styleMode = spinner.getSelectedItemPosition() == 1 ? AodClockView.STYLE_ONE_UI_8 : spinner.getSelectedItemPosition() == 2 ? AodClockView.STYLE_ONE_UI_9 : AodClockView.STYLE_ONE_UI_7;
            prefs.edit().putInt("style_mode", styleMode).putBoolean("style", wallpaper.isChecked()).apply();
            try {
                startActivity(new Intent(Settings.ACTION_DREAM_SETTINGS));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, "Screen saver settings are unavailable on this ROM.", Toast.LENGTH_LONG).show();
            }
        });
        layout.addView(dream);

        setContentView(scroll);
    }
}
