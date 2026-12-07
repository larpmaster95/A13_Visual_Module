package dev.a13.pill;
import android.content.*;
import android.graphics.*;
import android.media.AudioManager;
import android.os.BatteryManager;
import android.text.format.DateFormat;
import android.view.View;
import java.util.Date;

/** Independent dim clock. No keyguard or notification access. */
final class AodClockView extends View {
 static final int STYLE_ONE_UI_7=7, STYLE_ONE_UI_8=8, STYLE_ONE_UI_9=9;
 private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final boolean gradient; private final int style;
 private final SharedPreferences prefs;
 private final AudioManager audio;
 private final Runnable tick=new Runnable(){public void run(){invalidate();postDelayed(this,2000);}};
 AodClockView(Context c,boolean gradient,int style){super(c);this.gradient=gradient;this.style=style;prefs=c.getSharedPreferences("a13_aod",Context.MODE_PRIVATE);audio=c.getSystemService(AudioManager.class);setContentDescription("Clock, date and battery");}
 @Override protected void onAttachedToWindow(){super.onAttachedToWindow();removeCallbacks(tick);post(tick);}
 @Override protected void onDetachedFromWindow(){removeCallbacks(tick);super.onDetachedFromWindow();}
 private float dp(float x){return x*getResources().getDisplayMetrics().density;}
 private void text(Canvas c,String s,float x,float baseline,float size,Typeface font,int color,float max){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setTypeface(font);p.setTextSize(size);p.setTextAlign(Paint.Align.CENTER);p.setColor(color);float actual=p.measureText(s);if(actual>max)p.setTextSize(size*max/actual);c.drawText(s,x,baseline,p);}
 private void pill(Canvas c,float x,float y,float w,float h,int color){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,h/2,h/2,p);}
 @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;c.drawColor(Color.BLACK);
 if(gradient){p.setShader(new RadialGradient(w*.48f,h*.2f,h*.75f,new int[]{0xff252d3f,0xff0d111b,Color.BLACK},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(null);}
 int layout=prefs.getInt("clock_layout",0);int weight=prefs.getInt("clock_weight",style==7?300:600);int color=prefs.getInt("clock_color",0xffe8edf6);int size=prefs.getInt("clock_size",80);int pos=prefs.getInt("clock_position",32);
 Date now=new Date();boolean twentyFour=DateFormat.is24HourFormat(getContext());String hour=DateFormat.format(twentyFour?"HH":"h",now).toString(),minute=DateFormat.format("mm",now).toString();String time=hour+":"+minute;String date=DateFormat.format("EEE, d MMM",now).toString();
 long m=System.currentTimeMillis()/60000;float x=w/2+dp((m%5)-2),y=h*(pos/100f)+dp(((m/5)%5)-2);Typeface clock=Typeface.create(Typeface.create("sans-serif",Typeface.NORMAL),weight,false);Typeface sub=Typeface.create("sans-serif-medium",Typeface.NORMAL);
 float font=Math.min(dp(size),w*.28f);float bottom=y;
 if(layout==1){text(c,hour,x,y,font,clock,color,w-dp(32));text(c,minute,x,y+font*.98f,font,clock,color,w-dp(32));bottom=y+font*.98f;}else{text(c,time,x,y,font,clock,color,w-dp(32));}
 text(c,date,x,bottom+dp(30),dp(17),sub,0xffc6cdd8,w-dp(32));
 Intent b=getContext().registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));if(b!=null){int level=b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=b.getIntExtra(BatteryManager.EXTRA_SCALE,0),status=b.getIntExtra(BatteryManager.EXTRA_STATUS,0);if(level>=0&&scale>0){int pct=Math.min(100,Math.max(0,Math.round(level*100f/scale)));boolean charge=status==BatteryManager.BATTERY_STATUS_CHARGING||status==BatteryManager.BATTERY_STATUS_FULL;float by=h-dp(36);text(c,(charge?"⚡  ":"")+pct+"%",w/2,by,dp(14),sub,0xffbbc5d5,w-dp(32));}}
 if(prefs.getBoolean("media_bar",true)&&audio!=null&&audio.isMusicActive()&&bottom+dp(90)<h-dp(108)){float cy=h-dp(102),pw=Math.min(w-dp(48),dp(250));pill(c,w/2,cy,pw,dp(46),0xff21242c);float cx=w/2-pw/2+dp(24);p.setColor(0xffa7bfe6);for(int i=0;i<5;i++){float bh=dp(5+((m+i*3)%4)*3);c.drawRoundRect(cx+dp(i*4),cy-bh/2,cx+dp(i*4+2),cy+bh/2,dp(1),dp(1),p);}text(c,"Media playing",w/2+dp(12),cy+dp(5),dp(14),sub,0xffe8edf6,pw-dp(72));}
 }
}
