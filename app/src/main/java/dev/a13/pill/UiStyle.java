package dev.a13.pill;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.TextView;
final class UiStyle {
 static final int CARD=0xBB313B4C, INK=0xfff5f7fb, MUTED=0xffc0c8d6;
 static int dp(Context c,float n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
 static GradientDrawable shape(Context c,int color,float radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(c,radius));return g;}
 static TextView text(Context c,String label,float size,int color){TextView t=new TextView(c);t.setText(label);t.setTextColor(color);t.setTextSize(size);t.setGravity(Gravity.CENTER_VERTICAL);return t;}
 static GradientDrawable background(){return new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff334b70,0xff212d42,0xff151c29});}
 static TextView button(Context c,String label,Runnable action){TextView t=text(c,label,15,INK);t.setGravity(Gravity.CENTER);t.setBackground(shape(c,CARD,28));t.setPadding(dp(c,12),dp(c,8),dp(c,12),dp(c,8));t.setOnClickListener(v->action.run());return t;}
}
