package ru.ncfu.campus;

import android.app.*;
import android.content.*;

/** Owns stable alarm identity so creation, cancellation and reboot restore agree. */
final class ReminderScheduler {
    static void schedule(Context context,SessionCache.ReminderData value){Intent intent=new Intent(context,ReminderReceiver.class).putExtra("id",value.id).putExtra("title",value.title).putExtra("detail",value.detail);PendingIntent pending=PendingIntent.getBroadcast(context,value.id,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);AlarmManager alarms=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);if(android.os.Build.VERSION.SDK_INT<android.os.Build.VERSION_CODES.S||alarms.canScheduleExactAlarms())alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,value.trigger,pending);else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,value.trigger,pending);}
    static boolean canScheduleExact(Context context){AlarmManager alarms=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);return android.os.Build.VERSION.SDK_INT<android.os.Build.VERSION_CODES.S||alarms.canScheduleExactAlarms();}
    static void cancel(Context context,int id){Intent intent=new Intent(context,ReminderReceiver.class);PendingIntent pending=PendingIntent.getBroadcast(context,id,intent,PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);if(pending!=null){((AlarmManager)context.getSystemService(Context.ALARM_SERVICE)).cancel(pending);pending.cancel();}}
    static void cancelAll(Context context,java.util.List<SessionCache.ReminderData> values){for(SessionCache.ReminderData value:values)cancel(context,value.id);}
}
