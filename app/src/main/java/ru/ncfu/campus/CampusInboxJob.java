package ru.ncfu.campus;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.text.Html;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import ru.ncfu.campus.core.CampusNotification;
import ru.ncfu.campus.core.EcampusApi;
import ru.ncfu.campus.core.EcampusException;
import ru.ncfu.campus.core.InboxDelivery;
import ru.ncfu.campus.core.JdkHttpTransport;

/** Read-only background checks of the authenticated campus notification feed. */
public final class CampusInboxJob extends JobService {
    static final String OPEN = "ru.ncfu.campus.OPEN_INBOX";
    private static final String CHANNEL = "campus_inbox";
    private static final String TAG_PREFIX = "campus_inbox:";
    private static final int PERIODIC = 0x4e434657, NOW = 0x4e434658, NOTIFICATION_ID = 1;
    private static final long INTERVAL = 15 * 60_000L;
    private static final Object DELIVERY_LOCK = new Object();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private final java.util.Map<JobParameters, Future<?>> runs = new java.util.IdentityHashMap<>();

    static void ensure(Context context, boolean checkNow) {
        SessionCache cache = new SessionCache(context);
        if (cache.guestMode() || cache.cookies().isEmpty()) return;
        manager(context); // Register the channel even before new messages arrive.
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        ComponentName service = new ComponentName(context, CampusInboxJob.class);
        if (scheduler.getPendingJob(PERIODIC) == null)
            scheduler.schedule(new JobInfo.Builder(PERIODIC, service).setPersisted(true)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(INTERVAL).build());
        if (checkNow && scheduler.getPendingJob(NOW) == null)
            scheduler.schedule(new JobInfo.Builder(NOW, service).setMinimumLatency(500)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    }

    private static NotificationManager manager(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Уведомления eCampus",
                    NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Сообщения, справки и другие обновления университета");
            manager.createNotificationChannel(channel);
        }
        return manager;
    }

    static void clearAccount(Context context, SessionCache cache) {
        synchronized (DELIVERY_LOCK) {
            JobScheduler scheduler = context.getSystemService(JobScheduler.class);
            scheduler.cancel(PERIODIC);
            scheduler.cancel(NOW);
            cache.clear();
            NotificationManager manager = manager(context);
            for (android.service.notification.StatusBarNotification entry : manager.getActiveNotifications())
                if (entry.getTag() != null && entry.getTag().startsWith(TAG_PREFIX))
                    manager.cancel(entry.getTag(), entry.getId());
        }
    }

    @Override public boolean onStartJob(JobParameters params) {
        runs.put(params, worker.submit(() -> {
            boolean retry = checkFeed();
            main.post(() -> {
                if (runs.remove(params) != null) jobFinished(params, retry);
            });
        }));
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) {
        Future<?> task = runs.remove(params);
        if (task != null) task.cancel(true);
        return true;
    }

    @Override public void onDestroy() {
        runs.clear();
        worker.shutdownNow();
        super.onDestroy();
    }

    private boolean checkFeed() {
        SessionCache cache = new SessionCache(this);
        String cookies = cache.cookies(), login = cache.login();
        if (cookies.isEmpty() || cache.guestMode()) return false;
        NotificationManager manager = manager(this);
        boolean delivery = manager.areNotificationsEnabled() && (Build.VERSION.SDK_INT < 26
                || manager.getNotificationChannel(CHANNEL).getImportance() != NotificationManager.IMPORTANCE_NONE);
        if (!delivery && !CampusWidgets.hasVisibleInbox(this)) return false;
        try {
            EcampusApi api = new EcampusApi(new JdkHttpTransport(8_000, 15_000));
            api.restoreSession(cookies);
            List<CampusNotification> snapshot = api.getNotifications();
            synchronized (DELIVERY_LOCK) {
                if (Thread.currentThread().isInterrupted() || cache.guestMode()
                        || !login.equals(cache.login()) || !cookies.equals(cache.cookies())) return false;
                cache.saveWidgetInbox(snapshot);
                if (!delivery) return false;
                Set<String> seen = cache.inboxSeen();
                Set<String> known = seen == null ? new HashSet<>() : new HashSet<>(seen);
                for (CampusNotification item : InboxDelivery.newUnread(snapshot, seen)) {
                    post(manager, item);
                }
                for (CampusNotification item : snapshot) if (!item.id.isEmpty()) known.add(item.id);
                if (seen == null || !known.equals(seen)) cache.saveInboxSeen(known);
            }
            return false;
        } catch (EcampusException ex) {
            // Foreground session renewal remains the responsibility of MainActivity.
            return ex.kind() != EcampusException.Kind.SESSION_EXPIRED;
        } catch (Exception ex) {
            return true;
        }
    }

    private void post(NotificationManager manager, CampusNotification item) {
        String title = item.title.isEmpty() ? "Уведомление eCampus" : item.title;
        String text = Html.fromHtml(item.preview, Html.FROM_HTML_MODE_COMPACT).toString().trim();
        if (text.isEmpty()) text = "Откройте уведомления eCampus";
        Intent open = new Intent(this, MainActivity.class).setAction(OPEN)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        builder.setSmallIcon(R.drawable.ic_notifications).setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setContentIntent(content)
                .setCategory(Notification.CATEGORY_STATUS).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setOnlyAlertOnce(true).setAutoCancel(true);
        manager.notify(TAG_PREFIX + item.id, NOTIFICATION_ID, builder.build());
    }
}
