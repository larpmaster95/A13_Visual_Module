package dev.a13.pill;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import de.robv.android.xposed.*;

/** Reorder existing expanded QS bar slots in place. Never replace tile controllers or keyguard. */
final class NativePanelLayout {
    private static final String KEY = "a13.native.panel";
    private static boolean failureLogged;
    static void install(ClassLoader cl) {
        if (!Options.flag("native_layout", true)) return;
        try {
            Class<?> base = XposedHelpers.findClass("com.android.systemui.qs.SecQSPanelControllerBase", cl);
            Class<?> full = XposedHelpers.findClass("com.android.systemui.qs.SecQSPanelController", cl);
            XC_MethodHook cb = new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (p.hasThrowable() || !full.isInstance(p.thisObject)) return;
                    Object ctl = p.thisObject;
                    Object v = field(ctl, "mView");
                    if (!(v instanceof LinearLayout)) return;
                    LinearLayout panel = (LinearLayout)v;
                    panel.post(() -> update(ctl,panel));
                }
            };
            int count=0;
            for (String m : new String[]{"addBarItems","updatePanelContents","onViewAttached","setExpanded","updateResources","updatePaddingAndMargins"})
                count+=XposedBridge.hookAllMethods(base,m,cb).size();
            for (String m : new String[]{"onViewAttached","updatePanelContents","updatePaddingAndMargins","setGridContentVisibility","onConfigurationChanged"})
                count+=XposedBridge.hookAllMethods(full,m,cb).size();
            XposedBridge.log("A13NativePanel: registered "+count+" native layout hooks");
        } catch(Throwable t){ report(t); }
    }
    private static Object field(Object o,String n) {
        if(o==null)return null;
        try { return XposedHelpers.getObjectField(o,n); } catch(Throwable t){return null;}
    }
    private static void report(Throwable t){if(!failureLogged){failureLogged=true; XposedBridge.log("A13NativePanel: stock fallback: "+t);}}
    private static int dp(View v,float x){return Math.round(x*v.getResources().getDisplayMetrics().density);}
    private static boolean unlocked(View v){KeyguardManager k=v.getContext().getSystemService(KeyguardManager.class);return k!=null&&!k.isKeyguardLocked();}
    private static int rank(String n){
        switch(n){
            case "TopLargeTileBar": return 10;
            case "PagedTileLayoutBar": return 20;
            case "BrightnessBar": case "BrightnessMediaDevicesBar": return 30;
            case "QSMediaPlayerBar": return 50;
            case "BottomLargeTileBar": return 60;
            case "MediaDevicesBar": return 70;
            default: return -1;
        }
    }
    private static View slot(LinearLayout panel,View child){
        View v=child;
        while(v.getParent() instanceof View && v.getParent()!=panel)v=(View)v.getParent();
        return v.getParent()==panel?v:null;
    }
    private static ArrayList<View> children(LinearLayout p){ArrayList<View> out=new ArrayList<>();for(int i=0;i<p.getChildCount();i++)out.add(p.getChildAt(i));return out;}
    private static boolean same(ArrayList<View> a,ArrayList<View>b){return a.equals(b);}
    private static void order(LinearLayout panel,ArrayList<View> want){
        if(same(children(panel),want))return;
        // LinearLayout lays out children by index. No remove/reparent of the stock bars.
        for(View v:want)if(v.getParent()==panel)panel.bringChildToFront(v);
        panel.requestLayout();panel.invalidate();
    }
    private static GradientDrawable shape(View v,int color,float radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(v,radius));return d;}
    private static boolean dark(View v){return (v.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;}
    private static final class State {
        LinearLayout volume; SeekBar slider; View grid; GradientDrawable gridBg;
        ArrayList<View> original; boolean busy, logged;
    }
    private static void update(Object ctl,LinearLayout panel){
        State s=(State)XposedHelpers.getAdditionalInstanceField(panel,KEY);
        if(s==null){s=new State();XposedHelpers.setAdditionalInstanceField(panel,KEY,s);}
        if(s.busy)return;s.busy=true;
        try {
            if(!panel.isAttachedToWindow()||panel.getOrientation()!=LinearLayout.VERTICAL || !unlocked(panel)
                ||panel.getResources().getConfiguration().orientation!=Configuration.ORIENTATION_PORTRAIT
                ||!Boolean.TRUE.equals(field(ctl,"mExpanded"))||Boolean.FALSE.equals(field(ctl,"mGridContentVisible"))){restore(panel,s);return;}
            Object host=field(ctl,"mQsPanelHost"), controller=field(host,"mBarController");
            Object items=field(controller,"mExpandedBarItems");if(!(items instanceof List)){restore(panel,s);return;}
            IdentityHashMap<View,Integer> ranks=new IdentityHashMap<>();
            View grid=null,bright=null,top=null;
            for(Object item:(List<?>)items){
                int r=rank(item.getClass().getSimpleName());Object root=field(item,"mBarRootView");
                if(r<0||!(root instanceof View))continue;
                View direct=slot(panel,(View)root);if(direct==null)continue;
                Integer old=ranks.get(direct);if(old==null||r<old)ranks.put(direct,r);
                if(r==10)top=direct;else if(r==20)grid=direct;else if(r==30)bright=direct;
            }
            if(grid==null||bright==null||grid==bright||ranks.size()<3){restore(panel,s);return;}
            ArrayList<View> current=children(panel);current.remove(s.volume);
            if(s.original==null||s.original.size()!=current.size()||!s.original.containsAll(current))s.original=new ArrayList<>(current);
            ArrayList<View> sorted=new ArrayList<>();for(View v:current)if(ranks.containsKey(v))sorted.add(v);
            sorted.sort((a,b)->Integer.compare(ranks.get(a),ranks.get(b)));
            ArrayList<View> want=new ArrayList<>(current);int next=0;
            for(int i=0;i<want.size();i++)if(ranks.containsKey(want.get(i)))want.set(i,sorted.get(next++));
            // Keep unrecognized/enterprise/security/footer slots at their original positions.
            if(s.grid!=grid){clearGrid(s);s.grid=grid;}
            if(grid.getBackground()==null){s.gridBg=shape(grid,dark(panel)?0x332c3038:0x22ffffff,28);grid.setBackground(s.gridBg);}
            else if(grid.getBackground()==s.gridBg)s.gridBg.setColor(dark(panel)?0x332c3038:0x22ffffff);
            if(s.volume==null)createVolume(panel,s);
            if(s.volume!=null){
                if(s.volume.getParent()==null)panel.addView(s.volume);
                if(s.volume.getParent()==panel){want.add(want.indexOf(bright)+1,s.volume);refreshVolume(panel,s);}
            }
            order(panel,want);
            if(!s.logged){s.logged=true;XposedBridge.log("A13NativePanel: native reflow applied; top="+(top!=null)+", grid=true, brightness=true, bars="+ranks.size()+", volume="+(s.volume!=null));}
        }catch(Throwable t){restore(panel,s);report(t);}finally{s.busy=false;}
    }
    private static void clearGrid(State s){if(s.grid!=null&&s.grid.getBackground()==s.gridBg&&s.gridBg!=null)s.grid.setBackground(null);s.grid=null;s.gridBg=null;}
    private static void restore(LinearLayout p,State s){
        try {
            if(s.volume!=null&&s.volume.getParent()==p)p.removeView(s.volume);
            clearGrid(s);
            if(s.original!=null){ArrayList<View> now=children(p);if(now.size()==s.original.size()&&now.containsAll(s.original))order(p,s.original);s.original=null;}
        }catch(Throwable ignored){}
    }
    private static void createVolume(LinearLayout p,State s){
        Context c=p.getContext();AudioManager a=c.getSystemService(AudioManager.class);if(a==null)return;
        LinearLayout box=new LinearLayout(c);box.setOrientation(LinearLayout.HORIZONTAL);box.setGravity(Gravity.CENTER_VERTICAL);box.setPadding(dp(p,16),0,dp(p,16),0);
        box.setBackground(shape(p,dark(p)?0xff30343c:0xffe3e5e9,27));
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(p,54));bp.setMargins(dp(p,8),dp(p,4),dp(p,8),dp(p,8));box.setLayoutParams(bp);
        TextView label=new TextView(c);label.setText("Volume");label.setTextSize(13);label.setTextColor(dark(p)?Color.WHITE:0xff24272d);box.addView(label,new LinearLayout.LayoutParams(dp(p,62),-2));
        SeekBar slider=new SeekBar(c);slider.setContentDescription("Media volume");slider.setMax(a.getStreamMaxVolume(AudioManager.STREAM_MUSIC));slider.setProgress(a.getStreamVolume(AudioManager.STREAM_MUSIC));
        int fill=dark(p)?0xffdce5ff:0xff405d92;
        GradientDrawable track=shape(p,dark(p)?0xff505661:0xffbfc6d0,18);
        ClipDrawable progress=new ClipDrawable(shape(p,fill,18),Gravity.START,ClipDrawable.HORIZONTAL);
        LayerDrawable layers=new LayerDrawable(new Drawable[]{track,progress});
        layers.setId(0,android.R.id.background);layers.setId(1,android.R.id.progress);
        for(int i=0;i<2;i++){layers.setLayerHeight(i,dp(p,32));layers.setLayerGravity(i,Gravity.CENTER_VERTICAL|Gravity.FILL_HORIZONTAL);}
        slider.setProgressDrawable(layers);slider.setThumbTintList(ColorStateList.valueOf(fill));slider.setSplitTrack(false);
        box.addView(slider,new LinearLayout.LayoutParams(0,-1,1));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar v){}
            public void onStopTrackingTouch(SeekBar v){try{v.setProgress(a.getStreamVolume(AudioManager.STREAM_MUSIC));}catch(Exception ignored){}}
            public void onProgressChanged(SeekBar v,int n,boolean user){if(user&&unlocked(p))try{a.setStreamVolume(AudioManager.STREAM_MUSIC,n,0);}catch(Exception ignored){}}
        });s.volume=box;s.slider=slider;
    }
    private static void refreshVolume(LinearLayout p,State s){AudioManager a=p.getContext().getSystemService(AudioManager.class);if(a!=null&&!s.slider.isPressed())s.slider.setProgress(a.getStreamVolume(AudioManager.STREAM_MUSIC));}
}
