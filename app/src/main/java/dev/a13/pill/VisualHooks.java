package dev.a13.pill;
import android.graphics.drawable.*;
import android.view.View;
import android.view.Gravity;
import android.widget.SeekBar;
import de.robv.android.xposed.*;

/** Optional, guarded rendering changes: do not modify input handling, levels or warnings. */
final class VisualHooks {
    private static boolean brightnessLogged=false;
    static void install(ClassLoader cl) {
        if(Options.flag("rounded_cards",false)) try {
            Class<?> c=XposedHelpers.findClass("com.android.systemui.statusbar.notification.row.NotificationBackgroundView",cl);
            XposedBridge.hookAllMethods(c,"setCustomBackground",new XC_MethodHook(){
                @Override protected void afterHookedMethod(MethodHookParam p){try{
                    if(p.hasThrowable() || !(p.thisObject instanceof View))return;
                    View v=(View)p.thisObject;
                    if(XposedHelpers.getBooleanField(v,"mDontModifyCorners"))return;
                    Drawable d=(Drawable)XposedHelpers.getObjectField(v,"mBackground");
                    if(!(d instanceof LayerDrawable))return;
                    LayerDrawable l=(LayerDrawable)d;
                    if(l.getNumberOfLayers()==0 || !(l.getDrawable(0) instanceof GradientDrawable))return;
                    float[] radii=(float[])XposedHelpers.getObjectField(v,"mCornerRadii");
                    if(radii==null || radii.length!=8)return;
                    float[] copy=radii.clone();
                    // Preserve square/grouped corners; enlarge only already rounded corners.
                    for(int i=0;i<8;i++) if(copy[i]>0)copy[i]=Math.min(copy[i]*1.15f,28*v.getResources().getDisplayMetrics().density);
                    ((GradientDrawable)l.getDrawable(0)).setCornerRadii(copy);v.invalidate();
                }catch(Throwable t){XposedBridge.log("A13Visual: notification style skipped: "+t);}}
            });
        }catch(Throwable t){XposedBridge.log("A13Visual: unsupported notification class: "+t);}
        if(Options.flag("thick_brightness",false)) try {
            Class<?> c=XposedHelpers.findClass("com.android.systemui.settings.brightness.BrightnessSliderView",cl);
            XC_MethodHook h=new XC_MethodHook(){
                @Override protected void afterHookedMethod(MethodHookParam p){try{
                    if(p.hasThrowable() || XposedHelpers.getBooleanField(p.thisObject,"mIsSliderWarning"))return;
                    Object slider=XposedHelpers.getObjectField(p.thisObject,"mSlider");
                    if(!(slider instanceof SeekBar))return;
                    SeekBar s=(SeekBar)slider;
                    // Only resize existing drawable layers with explicit heights. Keep all colors and states.
                    Drawable d=s.getProgressDrawable();if(!(d instanceof LayerDrawable))return;
                    LayerDrawable l=(LayerDrawable)d.mutate();
                    int target=Math.round(32*s.getResources().getDisplayMetrics().density);
                    int available=s.getHeight()-s.getPaddingTop()-s.getPaddingBottom();
                    if(available<=0)return;target=Math.min(target,available);
                    for(int i=0;i<l.getNumberOfLayers();i++){
                        int id=l.getId(i),old=l.getLayerHeight(i);
                        if((id==android.R.id.background||id==android.R.id.progress||id==android.R.id.secondaryProgress)&&(old<=0||target>old)){
                            l.setLayerHeight(i,target);l.setLayerGravity(i,Gravity.CENTER_VERTICAL|Gravity.FILL_HORIZONTAL);
                        }
                    }
                    s.invalidate();
                    if(!brightnessLogged){brightnessLogged=true;XposedBridge.log("A13Visual: Samsung brightness layers visited; target="+target+"px");}
                }catch(Throwable t){XposedBridge.log("A13Visual: slider style skipped: "+t);}}
            };
            for(String n:new String[]{"onLayout","updateSliderResources","setDualSeekBarResources","setDrawableRadius"})XposedBridge.hookAllMethods(c,n,h);
        }catch(Throwable t){XposedBridge.log("A13Visual: unsupported brightness class: "+t);}
    }
}
