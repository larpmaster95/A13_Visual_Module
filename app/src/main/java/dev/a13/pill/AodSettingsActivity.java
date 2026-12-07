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
        info.setText("LCD mode: the screen stays on and uses battery. This AOD follows the system time format. Choose the clock layout, weight, size and color to match your lock screen. Manual sessions are timed; use Power, swipe system bars, or tap to leave. Charging mode uses Android Screen saver if your ROM exposes it.");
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

        addChoice(layout,prefs,"Clock layout (match your lock screen)","clock_layout",new String[]{"Single line","Stacked hours and minutes"},new int[]{0,1},0);
        addChoice(layout,prefs,"Clock weight","clock_weight",new String[]{"Light","Regular","Medium","Bold"},new int[]{300,400,500,700},500);
        addChoice(layout,prefs,"Clock size","clock_size",new String[]{"Small","Medium","Large","Extra large"},new int[]{56,68,80,94},80);
        addChoice(layout,prefs,"Clock position","clock_position",new String[]{"Upper","Middle","Lower"},new int[]{25,32,42},32);
        addChoice(layout,prefs,"Clock color","clock_color",new String[]{"White","Blue","Lavender","Warm"},new int[]{0xffe8edf6,0xffb4d4ff,0xffd1c5fa,0xffffd7b5},0xffe8edf6);
        Switch media=new Switch(this);media.setText("Show media Now Bar");media.setTextColor(Color.WHITE);media.setChecked(prefs.getBoolean("media_bar",true));media.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("media_bar",on).apply());layout.addView(media);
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
    private void addChoice(LinearLayout layout, SharedPreferences prefs,String label,String key,String[] names,int[] values,int def){
        TextView heading=new TextView(this);heading.setText(label);heading.setTextColor(Color.WHITE);heading.setPadding(0,16,0,4);layout.addView(heading);
        Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,names);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);int stored=prefs.getInt(key,def),idx=0;for(int j=0;j<values.length;j++)if(values[j]==stored)idx=j;s.setSelection(idx);s.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> p){}public void onItemSelected(android.widget.AdapterView<?> p,View v,int position,long id){prefs.edit().putInt(key,values[position]).apply();}});layout.addView(s);
    }
}
