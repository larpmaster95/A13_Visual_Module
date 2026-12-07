package dev.a13.pill;

import android.graphics.drawable.*;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.ImageView;
import android.graphics.Typeface;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import de.robv.android.xposed.*;

/** Restyle stock controls, retaining Samsung's event handlers, policy states and layout. */
final class QuickPanelHook {
    private static final Set<Drawable> styled=Collections.newSetFromMap(new WeakHashMap<Drawable,Boolean>());
    private static boolean logged=false, tileLogged=false;
    static void install(ClassLoader cl){
        if(!Options.flag("quick_panel",true))return;
        hook(cl,"com.android.systemui.qs.tileimpl.QSTileViewImpl",new String[]{"handleStateChanged","onConfigurationChanged","onLayout"},true);
        hook(cl,"com.android.systemui.qs.tileimpl.SecQSTileBaseView",new String[]{"handleStateChanged","updateBackgroundColors","updateRippleSize","onLayout","onConfigurationChanged"},true);
        hook(cl,"com.android.systemui.qs.tileimpl.SecQSTileView",new String[]{"handleStateChanged","onConfigurationChanged","updateLayout"},true);
        hook(cl,"com.android.systemui.qs.SecQSPanel",new String[]{"onFinishInflate","onConfigurationChanged","updateDetailColor"},false);
        hook(cl,"com.android.systemui.qs.SecQuickQSPanel",new String[]{"onFinishInflate","onConfigurationChanged","updateDetailColor"},false);
    }
    private static void hook(ClassLoader cl,String name,String[] methods,boolean tile){try{
        Class<?> c=XposedHelpers.findClassIfExists(name,cl);if(c==null||!View.class.isAssignableFrom(c))return;
        XC_MethodHook cb=new XC_MethodHook(){@Override protected void afterHookedMethod(MethodHookParam p){try{
            if(p.hasThrowable())return;View v=(View)p.thisObject;
            if(tile){styleTile(v);}else if(v instanceof ViewGroup){styleCards((ViewGroup)v,0);}
        }catch(Throwable t){if(!logged){logged=true;XposedBridge.log("A13QuickPanel: style skipped: "+t);}}}};
        int count=0;for(String m:methods)count+=XposedBridge.hookAllMethods(c,m,cb).size();
        XposedBridge.log("A13QuickPanel: "+name+" hooks="+count);
    }catch(Throwable t){XposedBridge.log("A13QuickPanel: class skipped: "+name);}}
    private static float dp(View v,float n){return n*v.getResources().getDisplayMetrics().density;}
    private static Object field(Object v,String n){try{return XposedHelpers.getObjectField(v,n);}catch(Throwable t){return null;}}
    private static void styleTile(View v){
        round(v.getBackground(),dp(v,22),0);
        for(String name:new String[]{"colorBackgroundDrawable","ripple"}){Object d=field(v,name);if(d instanceof Drawable)round((Drawable)d,dp(v,22),0);}
        Object bg=field(v,"mBg");
        if(bg instanceof ImageView){
            ImageView image=(ImageView)bg;
            float size=Math.min(image.getWidth(),image.getHeight());
            if(size>0){
                float radius=size*0.30f;
                boolean changed=tileShape(image.getDrawable(),radius,0)|tileShape(image.getBackground(),radius,0);
                if(changed&&!tileLogged){tileLogged=true;XposedBridge.log("A13QuickPanel: Samsung mBg shape applied");}
            }
        }
        Object label=field(v,"mLabel");if(label==null)label=field(v,"label");if(label instanceof TextView){TextView tv=(TextView)label;Typeface original=tv.getTypeface();
            if(original!=null&&!original.isBold()&&original.getWeight()!=500){
                Typeface medium=Typeface.create(original,500,original.isItalic());if(!medium.equals(original))tv.setTypeface(medium);
            }}
    }
    // Only the Samsung icon background, never the icon or touch target itself.
    private static boolean tileShape(Drawable d,float radius,int depth){
        if(d==null||depth>6)return false;
        if(d instanceof GradientDrawable){GradientDrawable g=(GradientDrawable)d;
            if(g.getShape()!=GradientDrawable.OVAL&&g.getShape()!=GradientDrawable.RECTANGLE)return false;
            if(g.getShape()==GradientDrawable.RECTANGLE&&g.getCornerRadii()==null&&Math.abs(g.getCornerRadius()-radius)<0.5f)return false;
            g.mutate();g.setShape(GradientDrawable.RECTANGLE);g.setCornerRadius(radius);return true;
        }
        boolean changed=false;
        if(d instanceof LayerDrawable){LayerDrawable l=(LayerDrawable)d;for(int i=0;i<l.getNumberOfLayers();i++)if(!(l instanceof RippleDrawable)||l.getId(i)!=android.R.id.mask)changed|=tileShape(l.getDrawable(i),radius,depth+1);}
        else if(d instanceof DrawableWrapper)changed=tileShape(((DrawableWrapper)d).getDrawable(),radius,depth+1);
        else if(d instanceof StateListDrawable){StateListDrawable l=(StateListDrawable)d;for(int i=0;i<l.getStateCount();i++)changed|=tileShape(l.getStateDrawable(i),radius,depth+1);}
        return changed;
    }
    private static void styleCards(ViewGroup group,int depth){
        if(depth>4)return;
        for(int i=0;i<group.getChildCount();i++){
            View v=group.getChildAt(i);String name="";
            if(v.getId()!=View.NO_ID)try{name=v.getResources().getResourceEntryName(v.getId());}catch(Exception ignored){}
            // Limit modifications to explicit QS card/control IDs. Never traverse external content.
            if(name.equals("brightness_bar")||name.equals("qs_brightness_container")||name.equals("media_output")||name.equals("device_control")||name.equals("device_controls")||name.equals("qs_media_player")||name.equals("multi_sim_bar"))round(v.getBackground(),dp(v,26),0);
            if(v instanceof ViewGroup)styleCards((ViewGroup)v,depth+1);
        }
    }
    private static void round(Drawable d,float radius,int depth){
        if(d==null||depth>6)return;
        if(d instanceof GradientDrawable){
            GradientDrawable g=(GradientDrawable)d;if(g.getShape()!=GradientDrawable.RECTANGLE||g.getCornerRadii()!=null)return;
            if(styled.add(d)){g.mutate();g.setCornerRadius(radius);} // preserve fill, tint, stroke and state
        }else if(d instanceof LayerDrawable){LayerDrawable l=(LayerDrawable)d;for(int i=0;i<l.getNumberOfLayers();i++)round(l.getDrawable(i),radius,depth+1);}
        else if(d instanceof InsetDrawable)round(((InsetDrawable)d).getDrawable(),radius,depth+1);
        else if(d instanceof StateListDrawable){StateListDrawable s=(StateListDrawable)d;for(int i=0;i<s.getStateCount();i++)round(s.getStateDrawable(i),radius,depth+1);}
    }
}
