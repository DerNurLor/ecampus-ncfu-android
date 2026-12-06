package ru.ncfu.campus;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.*;
import ru.ncfu.campus.core.*;

/** Cache-only home widget; opening it delegates refresh and session handling to the app. */
public final class ScheduleWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context context,AppWidgetManager manager,int[] ids){for(int id:ids)update(context,manager,id);}
    @Override public void onReceive(Context context,Intent intent){super.onReceive(context,intent);if(Intent.ACTION_LOCALE_CHANGED.equals(intent.getAction())||Intent.ACTION_TIME_CHANGED.equals(intent.getAction()))updateAll(context);}

    static void updateAll(Context context){AppWidgetManager manager=AppWidgetManager.getInstance(context);ComponentName component=new ComponentName(context,ScheduleWidget.class);for(int id:manager.getAppWidgetIds(component))update(context,manager,id);}
    static void storeWeek(Context context,ScheduleWeek week,boolean cached){Calendar now=Calendar.getInstance(TimeZone.getTimeZone("Europe/Moscow"));SimpleDateFormat date=new SimpleDateFormat("yyyy-MM-dd",Locale.US),clock=new SimpleDateFormat("HH:mm",Locale.US);date.setTimeZone(TimeZone.getTimeZone("Europe/Moscow"));clock.setTimeZone(TimeZone.getTimeZone("Europe/Moscow"));ScheduleDay current=null;for(ScheduleDay day:week.days())if(date.format(now.getTime()).equals(day.date())){current=day;break;}if(current==null)return;List<ScheduleLesson> lessons=current.lessons();ScheduleLesson next=null;String time=clock.format(now.getTime());for(ScheduleLesson lesson:lessons)if(lesson.start()!=null&&lesson.start().compareTo(time)>=0){next=lesson;break;}String title=lessons.isEmpty()?"Сегодня занятий нет":"Сегодня · "+lessons.size()+" занятий";String detail=next==null?(lessons.isEmpty()?"Свободный день":"Занятия на сегодня завершены"):next.start()+" · "+next.subject();String room=next==null?"":(next.room().isEmpty()?"":"ауд. "+next.room());SessionCache cache=new SessionCache(context);cache.saveWidget(title,detail,room,cached?cache.widgetUpdated():System.currentTimeMillis());updateAll(context);}
    private static void update(Context context,AppWidgetManager manager,int id){
        SessionCache cache=new SessionCache(context);RemoteViews views=new RemoteViews(context.getPackageName(),R.layout.schedule_widget);
        String title=cache.widgetTitle(),detail=cache.widgetDetail(),room=cache.widgetRoom();long updated=cache.widgetUpdated();
        views.setTextViewText(R.id.widget_title,title.isEmpty()?"Расписание ещё не загружено":title);
        views.setTextViewText(R.id.widget_detail,detail.isEmpty()?"Откройте приложение для обновления":detail);
        views.setTextViewText(R.id.widget_room,room);
        String stamp=updated==0?"Нет данных":"Обновлено "+new SimpleDateFormat("d MMM, HH:mm",new Locale("ru")).format(new Date(updated));views.setTextViewText(R.id.widget_updated,stamp);
        Intent open=new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);PendingIntent pending=PendingIntent.getActivity(context,7,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);views.setOnClickPendingIntent(R.id.widget_root,pending);manager.updateAppWidget(id,views);
    }
}
