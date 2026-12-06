package ru.ncfu.campus;

import android.app.*;
import android.content.*;
import android.os.Build;

/** Delivers locally scheduled class reminders without network access. */
public final class ReminderReceiver extends BroadcastReceiver {
    private static final String CHANNEL="class_reminders";

    @Override public void onReceive(Context context,Intent source){
        int id=source.getIntExtra("id",0);if(id!=0)new SessionCache(context).removeReminder(id);
        NotificationManager manager=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Напоминания о занятиях",NotificationManager.IMPORTANCE_HIGH));
        Intent open=new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content=PendingIntent.getActivity(context,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        String title=source.getStringExtra("title"),detail=source.getStringExtra("detail");
        Notification.Builder builder=Build.VERSION.SDK_INT>=26?new Notification.Builder(context,CHANNEL):new Notification.Builder(context);
        builder.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title==null?"Скоро занятие":title).setContentText(detail==null?"Откройте расписание":detail).setContentIntent(content).setAutoCancel(true).setCategory(Notification.CATEGORY_REMINDER);
        manager.notify(id==0?((title==null?0:title.hashCode())^(int)System.currentTimeMillis()):id,builder.build());
    }
}
