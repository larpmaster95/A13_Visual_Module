package dev.a13.pill;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.*;
import de.robv.android.xposed.*;

/** More opinionated Samsung QS styling aimed at a newer One UI look without changing control logic. */
final class QuickPanelHook {
    private static final Set<Drawable> styled = Collections.newSetFromMap(new WeakHashMap<Drawable, Boolean>());
    private static boolean logged = false, tileLogged = false;
    static void install(ClassLoader cl) {
        if (!Options.flag("quick_panel", true)) return;
        NativePanelLayout.install(cl);
        hook(cl, "com.android.systemui.qs.tileimpl.QSTileViewImpl", new String[]{"handleStateChanged", "onConfigurationChanged", "updateLayout"}, true);
        hook(cl, "com.android.systemui.qs.tileimpl.SecQSTileView", new String[]{"handleStateChanged", "onConfigurationChanged", "updateLayout"}, true);
        hook(cl, "com.android.systemui.qs.tileimpl.SecQSTileBaseView", new String[]{"handleStateChanged", "onConfigurationChanged", "onLayout", "updateBackgroundColors", "onPanelModeChanged"}, true);
        hook(cl, "com.android.systemui.qs.SecQSPanel", new String[]{"onFinishInflate", "onConfigurationChanged", "updateDetailColor"}, false);
        hook(cl, "com.android.systemui.qs.SecQuickQSPanel", new String[]{"onFinishInflate", "onConfigurationChanged", "updateDetailColor"}, false);
    }
    private static void hook(ClassLoader cl, String name, String[] methods, boolean tile) { try {
        Class<?> c = XposedHelpers.findClassIfExists(name, cl); if (c == null || !View.class.isAssignableFrom(c)) return;
        XC_MethodHook cb = new XC_MethodHook() { @Override protected void afterHookedMethod(MethodHookParam p) { try {
            if (p.hasThrowable()) return; View v = (View) p.thisObject;
            if (tile) styleTile(v); else if (v instanceof ViewGroup) styleCards((ViewGroup) v, 0);
        } catch (Throwable t) { if (!logged) { logged = true; XposedBridge.log("A13QuickPanel: style skipped: " + t); } } } };
        int count = 0; for (String m : methods) count += XposedBridge.hookAllMethods(c, m, cb).size();
        XposedBridge.log("A13QuickPanel: " + name + " hooks=" + count);
    } catch (Throwable t) { XposedBridge.log("A13QuickPanel: class skipped: " + name); } }
    private static float dp(View v, float n) { return n * v.getResources().getDisplayMetrics().density; }
    private static Object field(Object v, String n) { try { return XposedHelpers.getObjectField(v, n); } catch (Throwable t) { return null; } }
    private static void styleTile(View v) {
        round(v.getBackground(), dp(v, 28), 0);
        for (String name : new String[]{"colorBackgroundDrawable", "ripple", "mTileBackground", "mIconFrame"}) {
            Object d = field(v, name); if (d instanceof Drawable) round((Drawable) d, dp(v, 28), 0);
        }
        Object bg = field(v, "mBg");
        if (bg instanceof ImageView) {
            ImageView image = (ImageView) bg;
            float size = Math.min(image.getWidth(), image.getHeight());
            float radius = size > 0 ? size * 0.50f : dp(v, 22);
            boolean changed = tileShape(image.getDrawable(), radius, 0) | tileShape(image.getBackground(), radius, 0);
            if (changed && !tileLogged) { tileLogged = true; XposedBridge.log("A13QuickPanel: Samsung mBg shape applied"); }
        }
        for (String labelField : new String[]{"mLabel", "label", "mSecondLine", "secondaryLabel"}) {
            Object label = field(v, labelField);
            if (label instanceof TextView) {
                TextView tv = (TextView) label;
                Typeface original = tv.getTypeface();
                if (original != null && original.getWeight()!=600) tv.setTypeface(Typeface.create(original, 600, original.isItalic()));
                if ("mSecondLine".equals(labelField) || "secondaryLabel".equals(labelField)) tv.setAlpha(0.78f);
                tv.setLetterSpacing(0.01f);
            }
        }
        // Preserve measured padding and touch targets.
    }
    private static boolean tileShape(Drawable d, float radius, int depth) {
        if (d == null || depth > 6) return false;
        if (d instanceof GradientDrawable) {
            GradientDrawable g = (GradientDrawable) d;
            if (g.getShape() != GradientDrawable.OVAL && g.getShape() != GradientDrawable.RECTANGLE) return false;
            if(g.getShape()==GradientDrawable.RECTANGLE && g.getCornerRadii()==null && Math.abs(g.getCornerRadius()-radius)<.5f)return false;
            g.mutate(); g.setShape(GradientDrawable.RECTANGLE); g.setCornerRadius(radius); return true;
        }
        boolean changed = false;
        if (d instanceof LayerDrawable) { LayerDrawable l = (LayerDrawable) d; for (int i = 0; i < l.getNumberOfLayers(); i++) if (!(l instanceof RippleDrawable) || l.getId(i) != android.R.id.mask) changed |= tileShape(l.getDrawable(i), radius, depth + 1); }
        else if (d instanceof DrawableWrapper) changed = tileShape(((DrawableWrapper) d).getDrawable(), radius, depth + 1);
        else if (d instanceof StateListDrawable) { StateListDrawable l = (StateListDrawable) d; for (int i = 0; i < l.getStateCount(); i++) changed |= tileShape(l.getStateDrawable(i), radius, depth + 1); }
        return changed;
    }
    private static void styleCards(ViewGroup group, int depth) {
        if (depth > 5) return;
        for (int i = 0; i < group.getChildCount(); i++) {
            View v = group.getChildAt(i);
            String name = "";
            if (v.getId() != View.NO_ID) try { name = v.getResources().getResourceEntryName(v.getId()); } catch (Exception ignored) {}
            String cls = v.getClass().getName();
            boolean target = name.equals("brightness_bar") || name.equals("qs_brightness_container") || name.equals("media_output") || name.equals("device_control") || name.equals("device_controls") || name.equals("qs_media_player") || name.equals("multi_sim_bar");
            if (target) round(v.getBackground(), dp(v, 30), 0);
            if (v instanceof ViewGroup) styleCards((ViewGroup) v, depth + 1);
        }
    }
    private static void round(Drawable d, float radius, int depth) {
        if (d == null || depth > 6) return;
        if (d instanceof GradientDrawable) {
            GradientDrawable g = (GradientDrawable) d; if (g.getShape() != GradientDrawable.RECTANGLE) return;
            if (styled.add(d)) { g.mutate(); g.setCornerRadius(radius); }
        } else if (d instanceof LayerDrawable) {
            LayerDrawable l = (LayerDrawable) d; for (int i = 0; i < l.getNumberOfLayers(); i++) round(l.getDrawable(i), radius, depth + 1);
        } else if (d instanceof InsetDrawable) round(((InsetDrawable) d).getDrawable(), radius, depth + 1);
        else if (d instanceof StateListDrawable) { StateListDrawable s = (StateListDrawable) d; for (int i = 0; i < s.getStateCount(); i++) round(s.getStateDrawable(i), radius, depth + 1); }
    }
}
