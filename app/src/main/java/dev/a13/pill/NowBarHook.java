package dev.a13.pill;

import android.app.KeyguardManager;
import android.content.*;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;
import de.robv.android.xposed.*;

/** Original compact media surface in the existing keyguard hierarchy. No lock bypass. */
final class NowBarHook {
    private static final String KEY="a13.nowbar";
    static void install(ClassLoader cl) {
        if (!Options.flag("now_bar",true)) return;
        try {
            Class<?> c=XposedHelpers.findClass("com.android.systemui.statusbar.phone.KeyguardBottomAreaView",cl);
            if (!FrameLayout.class.isAssignableFrom(c)) return;
            XposedBridge.hookAllMethods(c,"onFinishInflate",new XC_MethodHook(){
                @Override protected void afterHookedMethod(MethodHookParam p){
                    if(p.hasThrowable())return;
                    FrameLayout host=(FrameLayout)p.thisObject;
                    host.post(() -> setup(host));
                }
            });
            XposedBridge.log("A13NowBar: keyguard hook registered");
        } catch(Throwable t){XposedBridge.log("A13NowBar: unsupported host: "+t);}
    }
    private static void setup(FrameLayout host){
        try {
            if(XposedHelpers.getAdditionalInstanceField(host,KEY)!=null)return;
            Controller c=new Controller(host);
            XposedHelpers.setAdditionalInstanceField(host,KEY,c);
            host.addOnAttachStateChangeListener(c);
            if(host.isAttachedToWindow())c.onViewAttachedToWindow(host);
        }catch(Throwable t){XposedBridge.log("A13NowBar: setup skipped: "+t);}
    }
    private static final class Controller implements View.OnAttachStateChangeListener {
        final FrameLayout host; final Context context; final LinearLayout bar;
        final TextView label,action; final KeyguardManager keyguard; final PowerManager power;
        final MediaSessionManager sessions;
        boolean registered=false, failed=false, added=false, visibleLogged=false, blockedLogged=false; MediaController selected;
        final Runnable tick=this::refresh;
        final BroadcastReceiver receiver=new BroadcastReceiver(){
            @Override public void onReceive(Context c, Intent i){
                if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())||Intent.ACTION_USER_PRESENT.equals(i.getAction()))stop();
                else schedule(0);
            }
        };
        Controller(FrameLayout h){
            host=h;context=h.getContext();keyguard=context.getSystemService(KeyguardManager.class);
            power=context.getSystemService(PowerManager.class);sessions=context.getSystemService(MediaSessionManager.class);
            bar=new LinearLayout(context);bar.setOrientation(LinearLayout.HORIZONTAL);bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setPadding(dp(16),0,dp(16),0);bar.setVisibility(View.INVISIBLE);
            GradientDrawable bg=new GradientDrawable();bg.setColor(0xed202124);bg.setCornerRadius(dp(28));bar.setBackground(bg);bar.setClickable(false);bar.setFocusable(false);
            label=new TextView(context);label.setTextColor(Color.WHITE);label.setTextSize(13);label.setSingleLine(true);
            label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));label.setText("Media playing");
            bar.addView(label,new LinearLayout.LayoutParams(0,-1,1));label.setGravity(Gravity.CENTER);
            action=new TextView(context);action.setTextColor(Color.WHITE);action.setTextSize(20);action.setGravity(Gravity.CENTER);
            action.setMinWidth(dp(48));action.setContentDescription("Media control");
            bar.addView(action,new LinearLayout.LayoutParams(dp(48),-1));action.setOnClickListener(v -> toggle());
            action.setVisibility(View.GONE);
        }
        int dp(float n){return Math.round(n*host.getResources().getDisplayMetrics().density);}
        void schedule(long ms){host.removeCallbacks(tick);if(!failed&&host.isAttachedToWindow())host.postDelayed(tick,ms);}
        void stop(){host.removeCallbacks(tick);selected=null;bar.setVisibility(View.INVISIBLE);}
        boolean allowed(){
            View root=host.getRootView();
            if(root.getClass().getName().equals("com.android.systemui.shade.NotificationShadeWindowView") && XposedHelpers.getBooleanField(root,"mBouncerShowing"))return false;
            // Fail closed for other users, hidden notifications, screen-off and non-keyguard surfaces.
            return keyguard!=null&&power!=null&&sessions!=null&&power.isInteractive()&&keyguard.isKeyguardLocked()
                && ((Integer)XposedHelpers.callStaticMethod(android.app.ActivityManager.class,"getCurrentUser"))==0
                && Settings.Secure.getInt(context.getContentResolver(),"lock_screen_show_notifications",0)==1;
        }
        boolean canControl(){return allowed()&&!keyguard.isDeviceLocked();}
        void toggle(){try{
            if(!canControl()||selected==null)return;
            PlaybackState s=selected.getPlaybackState();if(s==null)return;
            boolean playing=s.getState()==PlaybackState.STATE_PLAYING;
            long mask=playing?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY;
            if((s.getActions()&(mask|PlaybackState.ACTION_PLAY_PAUSE))==0)return;
            if(playing)selected.getTransportControls().pause();else selected.getTransportControls().play();
            schedule(250);
        }catch(Throwable t){fail(t);}}
        void fail(Throwable t){failed=true;stop();XposedBridge.log("A13NowBar: disabled for this view: "+t);}
        // Samsung's bottom area is match_parent, including transparent full-screen containers.
        // Inspect occupied descendants instead of treating each container as an obstruction.
        boolean occupied(View v,Rect candidate,int depth){
            if(v==bar||!v.isShown()||v.getAlpha()<0.05f)return false;
            Rect actual=new Rect();if(!screenRect(v,actual)||!Rect.intersects(candidate,actual))return false;
            if(v.isClickable()||v.isLongClickable()||v.isFocusable())return true;
            if(v instanceof TextView)return ((TextView)v).getText().length()>0;
            if(v instanceof ImageView)return ((ImageView)v).getDrawable()!=null;
            if(v instanceof ViewGroup){if(depth>=16)return true;ViewGroup group=(ViewGroup)v;
                for(int i=0;i<group.getChildCount();i++)if(occupied(group.getChildAt(i),candidate,depth+1))return true;
            }
            return false;
        }
        boolean screenRect(View v,Rect out){
            if(!v.getGlobalVisibleRect(out))return false;
            int[] offset=new int[2];v.getRootView().getLocationOnScreen(offset);out.offset(offset[0],offset[1]);return true;
        }
        boolean place(){
            if(host.getWidth()<dp(260)||host.getHeight()<dp(144)||!host.isShown())return false;
            if(!added){FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(232),dp(48),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
                lp.bottomMargin=dp(96);host.addView(bar,lp);added=true;return false;}
            Rect bounds=new Rect();if(!screenRect(host,bounds))return false;
            int[] loc=new int[2];host.getLocationOnScreen(loc);
            int left=loc[0]+host.getPaddingLeft()+(host.getWidth()-host.getPaddingLeft()-host.getPaddingRight()-dp(232))/2;
            for(int margin:new int[]{88,112,136,160,184,208}){
                int bottom=loc[1]+host.getHeight()-host.getPaddingBottom()-dp(margin);Rect candidate=new Rect(left,bottom-dp(48),left+dp(232),bottom);
                if(!bounds.contains(candidate))continue;
                boolean collision=false;
                for(int i=0;i<host.getChildCount();i++)if(occupied(host.getChildAt(i),candidate,0)){collision=true;break;}
                if(collision)continue;
                FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)bar.getLayoutParams();
                if(lp.bottomMargin!=dp(margin)){lp.bottomMargin=dp(margin);bar.setLayoutParams(lp);return false;}
                Rect current=new Rect();int[] barLoc=new int[2];bar.getLocationOnScreen(barLoc);
                current.set(barLoc[0],barLoc[1],barLoc[0]+bar.getWidth(),barLoc[1]+bar.getHeight());
                if(!bounds.contains(current)||current.width()!=dp(232)||current.height()!=dp(48))return false;
                for(int i=0;i<host.getChildCount();i++)if(occupied(host.getChildAt(i),current,0))return false;
                if(!visibleLogged){visibleLogged=true;XposedBridge.log("A13NowBar: media placement ready; margin="+margin);}
                return true;
            }
            if(!blockedLogged){blockedLogged=true;XposedBridge.log("A13NowBar: no unobstructed bottom-area slot");}
            return false;
        }
        void refresh(){try{
            if(!host.isAttachedToWindow()){stop();return;}
            if(!allowed()){bar.setVisibility(View.INVISIBLE);selected=null;if(power!=null&&power.isInteractive()&&keyguard!=null&&keyguard.isKeyguardLocked())schedule(1500);return;}
            List<MediaController> list=sessions.getActiveSessions(null);selected=null;PlaybackState chosen=null;
            // Only active playback. Do not display track titles, app identities or artwork on keyguard.
            for(MediaController controller:list){PlaybackState s=controller.getPlaybackState();if(s==null)continue;
                if(s.getState()==PlaybackState.STATE_PLAYING||s.getState()==PlaybackState.STATE_PAUSED){
                    if(selected==null||s.getState()==PlaybackState.STATE_PLAYING){selected=controller;chosen=s;}
                    if(s.getState()==PlaybackState.STATE_PLAYING)break;
                }}
            if(chosen!=null&&place()){
                boolean playing=chosen.getState()==PlaybackState.STATE_PLAYING;
                label.setText(playing?"Media playing":"Media paused");
                long mask=playing?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY;
                boolean show=false; // passive media status; never intercept lockscreen touches
                action.setVisibility(show?View.VISIBLE:View.GONE);action.setText(playing?"Ⅱ":"▶");
                action.setContentDescription(playing?"Pause media":"Play media");bar.setVisibility(View.VISIBLE);
            }else bar.setVisibility(View.INVISIBLE);
            schedule(1500);
        }catch(Throwable t){fail(t);}}
        @Override public void onViewAttachedToWindow(View v){try{
            if(!registered){IntentFilter f=new IntentFilter();f.addAction(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_SCREEN_OFF);f.addAction(Intent.ACTION_USER_PRESENT);
                context.registerReceiver(receiver,f,Context.RECEIVER_NOT_EXPORTED);registered=true;}
            schedule(0);
        }catch(Throwable t){fail(t);}}
        @Override public void onViewDetachedFromWindow(View v){stop();if(registered){try{context.unregisterReceiver(receiver);}catch(Exception ignored){}registered=false;}}
    }
}
