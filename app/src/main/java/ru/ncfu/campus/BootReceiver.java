package ru.ncfu.campus;

import android.content.*;
import java.util.*;

/** Restores future local reminders after Android clears alarms during reboot. */
public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){SessionCache cache=new SessionCache(context);List<SessionCache.ReminderData> future=new ArrayList<>();long now=System.currentTimeMillis();for(SessionCache.ReminderData value:cache.reminders())if(value.trigger>now){ReminderScheduler.schedule(context,value);future.add(value);}cache.saveReminders(future);ScheduleWidget.updateAll(context);CampusInboxJob.ensure(context,true);}
}
