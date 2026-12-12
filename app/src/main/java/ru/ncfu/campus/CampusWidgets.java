package ru.ncfu.campus;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ru.ncfu.campus.core.AcademicSelection;
import ru.ncfu.campus.core.AcademicTerm;
import ru.ncfu.campus.core.EcampusApi;
import ru.ncfu.campus.core.Enrollment;
import ru.ncfu.campus.core.GradebookSnapshot;
import ru.ncfu.campus.core.ScheduleCacheWindow;
import ru.ncfu.campus.core.ScheduleWeek;
import ru.ncfu.campus.core.WidgetContent;

/** One render and data pipeline for the launcher providers and in-app catalog. */
public final class CampusWidgets extends android.content.BroadcastReceiver {
    static final String OPEN = "ru.ncfu.campus.OPEN_WIDGET";
    private static final String DESTINATION = "widget_destination";
    private static final String PERIOD = "ru.ncfu.campus.WIDGET_PERIOD";
    private static final String CLOCK = "ru.ncfu.campus.WIDGET_CLOCK";
    static final String LESSON_DATE = "widget_lesson_date";
    static final String INSTANCE = AppWidgetManager.EXTRA_APPWIDGET_ID;
    private static final String PREFERENCES = "campus_widgets";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService RENDERER = Executors.newSingleThreadExecutor();
    private static Runnable queued;
    private static volatile long revision;
    private static final Object PUBLICATION = new Object();

    enum Kind {
        SCHEDULE("schedule", "Текущая или следующая пара", "Время, вид занятия, преподаватель и аудитория", R.drawable.ic_calendar, false, ScheduleWidget.class),
        WEEK("week", "Расписание на неделю", "Все пары; можно переключить на следующую неделю", R.drawable.ic_calendar, false, Week.class),
        GRADES("grades", "Оценки", "Оценки выбранной программы, начиная с последних", R.drawable.ic_star, true, Grades.class),
        PROGRESS("progress", "Успеваемость", "Баллы и предметы выбранного семестра", R.drawable.ic_analytics, true, Progress.class),
        INBOX("inbox", "Уведомления", "Количество непрочитанных без текста сообщений", R.drawable.ic_notifications, true, Inbox.class),
        GRADEBOOK("gradebook", "Зачётка", "Записи текущего семестра или учебного года", R.drawable.ic_school, true, Gradebook.class),
        STUDENT("student", "Студент", "ФИО, специальность и курс; без номера пропуска", R.drawable.ic_person, true, Student.class),
        REMINDERS("reminders", "Напоминания", "Все активные напоминания о занятиях", R.drawable.ic_notifications, true, Reminders.class),
        MAP("map", "Корпуса", "Быстрый переход к карте СКФУ", R.drawable.ic_map, false, MapShortcut.class);

        final String key, title, description;
        final int icon;
        final boolean personal;
        final Class<? extends AppWidgetProvider> provider;

        Kind(String key, String title, String description, int icon, boolean personal,
             Class<? extends AppWidgetProvider> provider) {
            this.key = key; this.title = title; this.description = description;
            this.icon = icon; this.personal = personal; this.provider = provider;
        }

        ComponentName component(Context context) { return new ComponentName(context, provider); }

        boolean requiresAccount() { return personal && this != REMINDERS; }
        boolean isSchedule() { return this == SCHEDULE || this == WEEK; }
        boolean switchesPeriod() { return this == WEEK || this == GRADEBOOK; }

        String shortTitle() {
            switch (this) {
                case SCHEDULE: return "Пара";
                case WEEK: return "Неделя";
                case PROGRESS: return "Баллы";
                case INBOX: return "Входящие";
                case REMINDERS: return "Напомин.";
                default: return title;
            }
        }
    }

    public static final class Week extends Template {}
    public static final class Grades extends Template {}
    public static final class Progress extends Template {}
    public static final class Inbox extends Template {}
    public static final class Gradebook extends Template {}
    public static final class Student extends Template {}
    public static final class Reminders extends Template {}
    public static final class MapShortcut extends Template {}

    public abstract static class Template extends AppWidgetProvider {
        @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
            updateBroadcast(context, goAsync());
            if (this instanceof Inbox && hasVisibleInbox(context)) CampusInboxJob.ensure(context, true);
        }

        @Override public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
            updateBroadcast(context, goAsync());
        }
        @Override public void onDeleted(Context context, int[] ids) {
            SharedPreferences.Editor edit = preferences(context).edit();
            for (int id : ids) edit.remove(periodKey(id));
            edit.apply();
            refresh(context);
        }
    }

    static void updateBroadcast(Context context, PendingResult result) {
        Context app = context.getApplicationContext();
        RENDERER.execute(() -> {
            try { renderAll(app); }
            finally { if (result != null) result.finish(); }
        });
    }

    @Override public void onReceive(Context context, Intent intent) {
        if (PERIOD.equals(intent.getAction())) {
            int id = intent.getIntExtra(INSTANCE, AppWidgetManager.INVALID_APPWIDGET_ID);
            Kind kind = findKind(intent);
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            if (kind == null || !kind.switchesPeriod() || manager == null
                    || !ownsInstance(context, kind, id) || unavailable(context, kind) != null) return;
            preferences(context).edit().putBoolean(periodKey(id), !alternative(context, id)).apply();
            updateBroadcast(context, goAsync());
        } else if (CLOCK.equals(intent.getAction()) || Intent.ACTION_LOCALE_CHANGED.equals(intent.getAction())
                || Intent.ACTION_TIME_CHANGED.equals(intent.getAction())
                || Intent.ACTION_TIMEZONE_CHANGED.equals(intent.getAction())
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) {
            updateBroadcast(context, goAsync());
        }
    }

    static void refresh(Context context) {
        Context app = context.getApplicationContext();
        // Changes to multiple cache keys often happen together; don't parse the same data per write.
        MAIN.post(() -> {
            long request = ++revision;
            if (queued != null) MAIN.removeCallbacks(queued);
            queued = () -> RENDERER.execute(() -> { if (request == revision) renderAll(app); });
            MAIN.postDelayed(queued, 180);
        });
    }

    static Kind destination(Intent intent) {
        if (intent == null || !OPEN.equals(intent.getAction())) return null;
        return findKind(intent);
    }

    static Kind findKind(Intent intent) {
        String key = intent.getStringExtra(DESTINATION);
        for (Kind kind : Kind.values()) if (kind.key.equals(key)) return kind;
        return null;
    }

    static boolean pin(Context context, Kind kind) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        try {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager != null
                    && manager.isRequestPinAppWidgetSupported()
                    && manager.requestPinAppWidget(kind.component(context), null, null);
        } catch (IllegalStateException | SecurityException ignored) {
            return false;
        }
    }

    static boolean hasVisibleInbox(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        return manager != null && detailsEnabled(context, Kind.INBOX)
                && manager.getAppWidgetIds(Kind.INBOX.component(context)).length > 0;
    }

    static boolean detailsEnabled(Context context, Kind kind) {
        return preferences(context).getBoolean(kind.key, false);
    }

    static void setDetailsEnabled(Context context, Kind kind, boolean enabled) {
        synchronized (PUBLICATION) {
            preferences(context).edit().putBoolean(kind.key, enabled)
                    .putLong("privacy_" + kind.key, privacyGeneration(context, kind) + 1).apply();
            if (!enabled) replacePrivate(context, kind, hidden());
        }
        refresh(context);
    }

    static void clearPersonal(Context context) {
        synchronized (PUBLICATION) {
            SharedPreferences.Editor edit = preferences(context).edit();
            for (Kind kind : Kind.values()) if (kind.personal) edit.remove(kind.key)
                    .putLong("privacy_" + kind.key, privacyGeneration(context, kind) + 1);
            edit.apply();
            for (Kind kind : Kind.values()) if (kind.personal)
                replacePrivate(context, kind, kind.requiresAccount() ? signIn() : hidden());
        }
        refresh(context);
    }

    private static void replacePrivate(Context context, Kind kind, WidgetContent content) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) return;
        for (int id : manager.getAppWidgetIds(kind.component(context))) {
            manager.updateAppWidget(id, views(context, manager, kind, id, content));
            manager.notifyAppWidgetViewDataChanged(id, R.id.widget_rows);
        }
    }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    private static String periodKey(int id) { return "alternative_" + id; }

    static boolean alternative(Context context, int id) { return preferences(context).getBoolean(periodKey(id), false); }

    static boolean ownsInstance(Context context, Kind kind, int id) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null || id == AppWidgetManager.INVALID_APPWIDGET_ID) return false;
        for (int actual : manager.getAppWidgetIds(kind.component(context))) if (id == actual) return true;
        return false;
    }

    static WidgetContent unavailable(Context context, Kind kind) {
        if (!kind.personal) return null;
        SessionCache cache = new SessionCache(context);
        if (kind.requiresAccount() && (cache.guestMode() || !cache.hasWidgetAccount())) return signIn();
        return detailsEnabled(context, kind) ? null : hidden();
    }

    static long privacyGeneration(Context context, Kind kind) {
        return preferences(context).getLong("privacy_" + kind.key, 0);
    }

    private static void renderAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) return;
        boolean calendarVisible = false, gradebookVisible = false;
        long change = Long.MAX_VALUE;
        long now = System.currentTimeMillis();
        for (Kind kind : Kind.values()) {
            int[] ids = manager.getAppWidgetIds(kind.component(context));
            if (ids.length == 0) continue;
            synchronized (PUBLICATION) {
                WidgetContent blocked = unavailable(context, kind);
                for (int id : ids) {
                    manager.updateAppWidget(id, views(context, manager, kind, id, blocked));
                    manager.notifyAppWidgetViewDataChanged(id, R.id.widget_rows);
                }
                calendarVisible |= kind.isSchedule();
                gradebookVisible |= kind == Kind.GRADEBOOK && blocked == null;
                if (kind == Kind.REMINDERS && blocked == null) {
                    for (SessionCache.ReminderData item : new SessionCache(context).reminders())
                        if (item.trigger > now) change = Math.min(change, item.trigger);
                }
            }
        }
        if (calendarVisible) {
            Data data = new Data(context);
            data.loadSchedule();
            change = Math.min(change, WidgetContent.nextScheduleChange(data.current, data.next, now));
        } else if (gradebookVisible) {
            change = Math.min(change, WidgetContent.nextScheduleChange(null, null, now));
        }
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) return;
        PendingIntent clock = PendingIntent.getBroadcast(context, 0, new Intent(context, CampusWidgets.class)
                .setAction(CLOCK), PendingIntent.FLAG_IMMUTABLE);
        if (change == Long.MAX_VALUE) alarms.cancel(clock);
        else {
            // Non-wakeup and no new permission. Android can batch delivery when the device is idle.
            if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
                try { alarms.setExact(AlarmManager.RTC, change, clock); return; }
                catch (SecurityException ignored) { /* permission can be revoked while rendering */ }
            }
            alarms.set(AlarmManager.RTC, change, clock);
        }
    }

    static Intent route(Context context, Kind kind, int id) {
        return new Intent(context, MainActivity.class).setAction(OPEN)
                .setData(android.net.Uri.parse("ecampus-widget://" + kind.key + "/" + id))
                .putExtra(DESTINATION, kind.key).putExtra(INSTANCE, id)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }

    private static RemoteViews views(Context context, AppWidgetManager manager, Kind kind, int id, WidgetContent blocked) {
        boolean night = AppTheme.dark(context);
        Bundle size = manager.getAppWidgetOptions(id);
        int width = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180);
        boolean compact = width < 155;
        boolean period = kind.switchesPeriod() && blocked == null;
        int accent = night ? 0xffb7d4ff : 0xff245a9b;
        int primary = night ? 0xfff0f3f8 : 0xff192330;
        RemoteViews view = new RemoteViews(context.getPackageName(), R.layout.schedule_widget);
        view.setInt(R.id.widget_root, "setBackgroundResource", night ? R.drawable.widget_background_dark : R.drawable.widget_background);
        view.setImageViewResource(R.id.widget_icon, kind.icon);
        view.setInt(R.id.widget_icon, "setColorFilter", accent);
        view.setTextViewText(R.id.widget_title, compact || period || kind == Kind.SCHEDULE ? kind.shortTitle() : kind.title);
        view.setContentDescription(R.id.widget_header, kind.title);
        view.setTextColor(R.id.widget_title, accent);
        view.setViewVisibility(R.id.widget_title, period && width < 124 ? View.GONE : View.VISIBLE);
        view.setViewVisibility(R.id.widget_rows, blocked == null ? View.VISIBLE : View.GONE);
        view.setViewVisibility(R.id.widget_fallback, blocked == null ? View.GONE : View.VISIBLE);
        view.setViewVisibility(R.id.widget_period, period ? View.VISIBLE : View.GONE);
        PendingIntent open = PendingIntent.getActivity(context, id, route(context, kind, id),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        view.setOnClickPendingIntent(R.id.widget_header, open);
        view.setOnClickPendingIntent(R.id.widget_fallback, open);
        if (blocked != null) {
            view.setTextViewText(R.id.widget_fallback, blocked.main);
            view.setTextColor(R.id.widget_fallback, primary);
            return view;
        }

        Intent adapter = new Intent(context, WidgetRowsService.class)
                .setData(android.net.Uri.parse("ecampus-rows://" + kind.key + "/" + id))
                .putExtra(DESTINATION, kind.key).putExtra(INSTANCE, id);
        view.setRemoteAdapter(R.id.widget_rows, adapter);
        Intent row = route(context, kind, id).setData(android.net.Uri.parse("ecampus-row://" + kind.key + "/" + id));
        int mutable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0;
        view.setPendingIntentTemplate(R.id.widget_rows,
                PendingIntent.getActivity(context, id, row, PendingIntent.FLAG_UPDATE_CURRENT | mutable));
        if (period) {
            boolean alternate = alternative(context, id);
            String current = kind == Kind.GRADEBOOK ? (alternate ? "Год" : "Семестр")
                    : (width < 220 ? (alternate ? "След. нед." : "Эта нед.") : (alternate ? "Следующая неделя" : "Текущая неделя"));
            String action = kind == Kind.GRADEBOOK ? (alternate ? "Показать текущий семестр" : "Показать учебный год")
                    : (alternate ? "Показать текущую неделю" : "Показать следующую неделю");
            view.setTextViewText(R.id.widget_period, current + (width < 220 ? "" : " ↔"));
            view.setContentDescription(R.id.widget_period, current + ". " + action);
            view.setTextColor(R.id.widget_period, accent);
            Intent toggle = new Intent(context, CampusWidgets.class).setAction(PERIOD)
                    .setData(android.net.Uri.parse("ecampus-period://" + kind.key + "/" + id))
                    .putExtra(DESTINATION, kind.key).putExtra(INSTANCE, id);
            view.setOnClickPendingIntent(R.id.widget_period, PendingIntent.getBroadcast(context, id, toggle,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        return view;
    }

    private static WidgetContent signIn() {
        return new WidgetContent("Требуется вход", "Откройте My eCampus", "");
    }

    private static WidgetContent hidden() {
        return new WidgetContent("Данные скрыты", "Нажмите, чтобы открыть раздел", "");
    }

    static final class Data {
        final Context context;
        final SessionCache cache;
        final long now = System.currentTimeMillis();
        final EcampusApi parsers = new EcampusApi(new ru.ncfu.campus.core.HttpTransport() {
            @Override public ru.ncfu.campus.core.HttpResponse execute(ru.ncfu.campus.core.HttpRequest request)
                    throws java.io.IOException { throw new java.io.IOException("Widget cache only"); }
            @Override public void clearSession() {}
        });
        Enrollment enrollment;
        GradebookSnapshot book;
        ScheduleWeek current, next;
        boolean loadedEnrollment, loadedBook;

        Data(Context context) { this.context = context; cache = new SessionCache(context); }

        List<WidgetContent> content(Kind kind, boolean alternate) throws Exception {
            switch (kind) {
                case SCHEDULE:
                case WEEK:
                    loadSchedule();
                    String group = cache.scheduleGroup();
                    return kind == Kind.SCHEDULE ? one(WidgetContent.schedule(current, next, now, group))
                            : WidgetContent.scheduleWeek(alternate ? next : current, now, alternate, group);
                case GRADES:
                case GRADEBOOK:
                    Enrollment program = enrollment();
                    long programId = program == null ? 0 : program.studentId();
                    String programName = program == null ? "" : program.name();
                    return kind == Kind.GRADES ? WidgetContent.grades(book(), programId, programName)
                            : WidgetContent.gradebook(book(), programId, programName, now, alternate);
                case PROGRESS:
                    Enrollment selected = enrollment();
                    AcademicTerm term = AcademicSelection.term(selected, cache.academicTermId());
                    if (term == null) return one(WidgetContent.missing());
                    String courses = cache.courses(selected.studentId(), term.id());
                    return courses.isEmpty() ? one(WidgetContent.missing()) : WidgetContent.progressRows(
                            parsers.parseCachedCourses(courses), WidgetContent.join(term.name(), selected.name()));
                case INBOX:
                    int unread = cache.widgetUnread(), total = cache.widgetInboxTotal(), chats = cache.widgetInboxChats();
                    if (unread < 0) return one(WidgetContent.missing());
                    return Arrays.asList(new WidgetContent(unread == 0 ? "Новых уведомлений нет"
                                    : "Непрочитанных: " + unread,
                                    total >= unread ? "В ленте: " + total + " · Прочитано: " + (total - unread) : "",
                                    WidgetContent.lines(chats > 0 ? "Из чатов: " + chats : "", stamp(cache.widgetInboxTime()))),
                            new WidgetContent("Открыть уведомления", "", ""));
                case STUDENT:
                    SessionCache.StudentCardData card = cache.studentCard();
                    return card == null || card.empty() ? one(WidgetContent.missing()) : one(new WidgetContent(
                            card.fullName.isEmpty() ? "Профиль студента" : card.fullName, card.specialty,
                            WidgetContent.lines(WidgetContent.join(courseLabel(card.course),
                                    card.entranceYear.isEmpty() ? "" : card.entranceYear + " г. поступления"),
                                    card.studyForm, card.educationLevel, card.institute)));
                case REMINDERS:
                    List<SessionCache.ReminderData> items = cache.reminders();
                    items.sort(Comparator.comparingLong(item -> item.trigger));
                    List<WidgetContent> reminders = new ArrayList<>();
                    for (SessionCache.ReminderData item : items)
                        if (item.trigger > now) reminders.add(new WidgetContent(item.title, date(item.trigger), item.detail));
                    return reminders.isEmpty() ? one(new WidgetContent("Нет активных напоминаний", "Откройте настройки", ""))
                            : reminders;
                case MAP:
                    return one(new WidgetContent("Найти корпус СКФУ", "Карта, адреса и маршруты", "Открыть карту"));
                default:
                    return one(WidgetContent.missing());
            }
        }

        void loadSchedule() {
            String group = cache.scheduleGroup();
            long id = cache.scheduleGroupId();
            List<Calendar> weeks = ScheduleCacheWindow.mondays(WidgetContent.moscow(now));
            try { current = week(id, group, weeks.get(0)); } catch (Exception ignored) {}
            try { next = week(id, group, weeks.get(1)); } catch (Exception ignored) {}
        }

        private static List<WidgetContent> one(WidgetContent row) { return Collections.singletonList(row); }

        private ScheduleWeek week(long id, String group, Calendar monday) throws Exception {
            if (id == 0 || group.isEmpty()) return null;
            int number = monday.get(Calendar.WEEK_OF_YEAR);
            long loaded = cache.scheduleStoredAt(group, number);
            if (loaded > 0 && Math.abs(loaded - monday.getTimeInMillis()) > 21L * 24 * 60 * 60 * 1000) return null;
            String saved = cache.schedule(group, number);
            return saved.isEmpty() ? null : parsers.parseCachedSchedule(id, group, number, saved);
        }

        private Enrollment enrollment() throws Exception {
            if (!loadedEnrollment) {
                String studies = cache.studies();
                enrollment = studies.isEmpty() ? null : AcademicSelection.enrollment(
                        parsers.parseCachedStudies(studies).enrollments(), cache.academicStudentId());
                loadedEnrollment = true;
            }
            return enrollment;
        }

        private GradebookSnapshot book() throws Exception {
            if (!loadedBook) {
                String saved = cache.gradebook();
                book = saved.isEmpty() ? null : parsers.parseCachedGradebook(saved);
                loadedBook = true;
            }
            return book;
        }
    }

    private static String courseLabel(String value) {
        return value.matches("\\d+") ? value + " курс" : value;
    }

    private static String stamp(long time) { return time == 0 ? "" : "Обновлено " + date(time); }

    private static String date(long time) {
        SimpleDateFormat format = new SimpleDateFormat("d MMM, HH:mm", new Locale("ru"));
        format.setTimeZone(TimeZone.getTimeZone("Europe/Moscow"));
        return format.format(new java.util.Date(time));
    }
}
