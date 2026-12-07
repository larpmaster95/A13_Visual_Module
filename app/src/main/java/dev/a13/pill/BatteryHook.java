package dev.a13.pill;

import android.os.Build;
import android.os.PowerManager;
import android.content.*;
import java.util.WeakHashMap;
import java.util.ArrayList;
import android.os.Looper;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** SystemUI-only prototype. Preserve original battery logic and use its reported state. */
public final class BatteryHook implements IXposedHookLoadPackage {
    private static final String TAG = "A13BatteryPill: ";
    private static final ThreadLocal<Boolean> BUSY = new ThreadLocal<>();
    private static boolean loggedError = false;
    private static final WeakHashMap<View,Boolean> views=new WeakHashMap<>();
    private static boolean receiverRegistered=false;
    private static void observePower(View view) {
        views.put(view, Boolean.TRUE);
        if (receiverRegistered) return;
        Context context=view.getContext().getApplicationContext();
        if(context==null) context=view.getContext();
        context.registerReceiver(new BroadcastReceiver(){
            @Override public void onReceive(Context c,Intent i){
                for(View v:new ArrayList<>(views.keySet())) if(v!=null && v.isAttachedToWindow()) update(v);
            }
        },new IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),Context.RECEIVER_NOT_EXPORTED);
        receiverRegistered=true;
    }
    private static boolean saving(View v){
        PowerManager p=v.getContext().getSystemService(PowerManager.class);
        return p!=null && p.isPowerSaveMode();
    }
    private static Object field(Object o, String n) {
        try { return XposedHelpers.getObjectField(o,n); } catch (Throwable ignored) { return null; }
    }
    private static void logError(Throwable t) {
        if (!loggedError) { loggedError = true; XposedBridge.log(TAG + t); }
    }
    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        if (!"com.android.systemui".equals(p.packageName) || !p.packageName.equals(p.processName)) return;
        if (Build.VERSION.SDK_INT != 34 || !Build.FINGERPRINT.contains("A146PXXS8DXG1")) return;
        VisualHooks.install(p.classLoader);
        NowBarHook.install(p.classLoader);
        QuickPanelHook.install(p.classLoader);
        if (!Options.flag("battery",true)) return;
        try {
            Class<?> cls = XposedHelpers.findClassIfExists("com.android.systemui.battery.BatteryMeterView",p.classLoader);
            if (cls == null) { XposedBridge.log(TAG + "unsupported class; stock icon retained"); return; }
            XposedHelpers.findField(cls,"mBatteryIconView");
            XposedHelpers.findField(cls,"mBatteryPercentView");
            XposedHelpers.findField(cls,"mLevel");
            XposedHelpers.findField(cls,"mTextColor");
            XposedHelpers.findField(cls,"mCharging");
            if (!ViewGroup.class.isAssignableFrom(cls)) return;
            XC_MethodHook hook = new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (!p.hasThrowable()) update((View)p.thisObject);
                }
            };
            // Hook only methods declared by the battery view; never intercept all View drawing.
            int hooks = 0;
            for (String name : new String[]{"updateColors","scaleBatteryMeterViews","updateShowPercent","updatePercentText","updateContentDescription","onDarkChanged","setPercentTextAtCurrentLevel","onBatteryLevelChanged","onPowerSaveChanged"})
                hooks += XposedBridge.hookAllMethods(cls,name,hook).size();
            XposedBridge.hookAllConstructors(cls,hook);
            XposedBridge.log(TAG + "registered " + hooks + " battery update hooks");
        } catch (Throwable t) { logError(t); }
    }
    private static void update(View view) {
        if (Looper.myLooper()!=Looper.getMainLooper()) { view.post(() -> update(view)); return; }
        if (Boolean.TRUE.equals(BUSY.get())) return;
        BUSY.set(true);
        try {
            Object im=field(view,"mBatteryIconView"), lv=field(view,"mLevel"), co=field(view,"mTextColor"), ch=field(view,"mCharging");
            if (!(im instanceof ImageView) || !(lv instanceof Integer) || !(co instanceof Integer) || !(ch instanceof Boolean)) return;
            ImageView icon=(ImageView)im;
            ViewGroup.LayoutParams lp=icon.getLayoutParams();
            if (lp==null || icon.getDrawable()==null) return;
            observePower(view);
            int level=(Integer)lv, color=(Integer)co;
            Drawable old=icon.getDrawable();
            Pill pill=old instanceof Pill ? (Pill)old : null;
            View percent=field(view,"mBatteryPercentView") instanceof View ? (View)field(view,"mBatteryPercentView") : null;
            if (Boolean.TRUE.equals(field(view,"mBatteryStateUnknown")) || level<0 || level>100) {
                if (pill!=null) {
                    icon.setImageDrawable(pill.original); lp.width=pill.oldWidth; lp.height=pill.oldHeight; icon.setLayoutParams(lp);
                    if (percent!=null && percent==pill.hidden) percent.setVisibility(pill.oldVisibility);
                }
                return;
            }
            if (pill==null) {
                pill=new Pill(old,lp.width,lp.height);
                icon.setImageDrawable(pill);
            }
            if (percent!=null && percent!=pill.hidden) { pill.hidden=percent; pill.oldVisibility=percent.getVisibility(); }
            if (percent!=null && percent.getVisibility()!=View.GONE) percent.setVisibility(View.GONE);
            float density=view.getResources().getDisplayMetrics().density;
            int h=Math.round((Options.flag("large_pill",false)?16:14)*density), w=Math.round((Options.flag("large_pill",false)?36:32)*density);
            if (lp.width!=w || lp.height!=h) { lp.width=w; lp.height=h; icon.setLayoutParams(lp); }
            pill.set(level,color==0?Color.WHITE:color,(Boolean)ch,saving(view));
            icon.invalidate();
        } catch (Throwable t) { logError(t); } finally { BUSY.remove(); }
    }
    private static final class Pill extends Drawable {
        final Drawable original; final int oldWidth,oldHeight;
        View hidden; int oldVisibility;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF rect=new RectF(); final Path shape=new Path(); final Path bolt=new Path();
        int level=0, color=Color.WHITE, alpha=255; boolean charging, powerSaving;
        Pill(Drawable original,int w,int h){this.original=original;oldWidth=w;oldHeight=h;}
        void set(int l,int c,boolean b,boolean p){level=l;color=c;charging=b;powerSaving=p;invalidateSelf();}
        @Override public void draw(Canvas c){
            Rect bounds=getBounds(); if(bounds.isEmpty())return;
            int save=c.save(); c.translate(bounds.left,bounds.top); c.scale(bounds.width()/32f,bounds.height()/14f);
            rect.set(.5f,.5f,31.5f,13.5f); shape.reset(); shape.addRoundRect(rect,6.5f,6.5f,Path.Direction.CW);
            c.clipPath(shape);
            paint.setColor(color); paint.setAlpha(Math.round(alpha*.30f)); c.drawRect(rect,paint);
            int fill=level<=10 && !charging ? 0xffe74b4b : color;
            float edge=.5f+31f*level/100f;
            paint.setColor(fill); paint.setAlpha(alpha); c.drawRect(.5f,.5f,edge,13.5f,paint);
            paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD)); paint.setTextSize(charging||powerSaving?9f:10f); paint.setTextAlign(Paint.Align.CENTER);
            float center=charging||powerSaving?19f:16f, baseline=7f-(paint.ascent()+paint.descent())/2;
            String label=Integer.toString(level);
            int textSave=c.save(); c.clipRect(edge,0,32,14); drawLabel(c,label,center,baseline,color); c.restoreToCount(textSave);
            int contrast=(Color.red(fill)*299+Color.green(fill)*587+Color.blue(fill)*114)>128000?Color.BLACK:Color.WHITE;
            textSave=c.save(); c.clipRect(0,0,edge,14); drawLabel(c,label,center,baseline,contrast); c.restoreToCount(textSave);
            c.restoreToCount(save);
        }
        void drawLabel(Canvas c,String s,float x,float y,int ink){
            paint.setColor(ink);paint.setAlpha(alpha);c.drawText(s,x,y,paint);
            if(charging){bolt.reset();bolt.moveTo(7,2);bolt.lineTo(3.8f,7.5f);bolt.lineTo(6.1f,7.5f);bolt.lineTo(5.2f,12);bolt.lineTo(9.2f,5.8f);bolt.lineTo(6.8f,5.8f);bolt.close();c.drawPath(bolt,paint);}
            else if(powerSaving){
                bolt.reset(); bolt.moveTo(3.1f,10.6f); bolt.cubicTo(1.4f,5.4f,5.2f,2.4f,10.4f,2.5f);
                bolt.cubicTo(10.2f,7.8f,7.9f,11.2f,3.1f,10.6f); bolt.close(); c.drawPath(bolt,paint);
                paint.setColor(ink==Color.BLACK?Color.WHITE:Color.BLACK); paint.setStrokeWidth(.8f); c.drawLine(3.6f,9.6f,8.2f,4.5f,paint);
            }
        }
        @Override public void setAlpha(int a){alpha=a;invalidateSelf();}
        @Override public void setColorFilter(ColorFilter f){ /* Samsung tint is received from mTextColor. */ }
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        @Override public int getIntrinsicWidth(){return -1;}
        @Override public int getIntrinsicHeight(){return -1;}
    }
}
