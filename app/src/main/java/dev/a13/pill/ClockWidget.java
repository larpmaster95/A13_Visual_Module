package dev.a13.pill;
import android.appwidget.AppWidgetProvider;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.widget.RemoteViews;
public final class ClockWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){
        for(int id:ids)m.updateAppWidget(id,new RemoteViews(c.getPackageName(),R.layout.clock_widget));
    }
}
