package ru.ncfu.campus.core;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/** Defines the rolling timetable window retained for offline use. */
public final class ScheduleCacheWindow {
    private ScheduleCacheWindow() {}

    public static List<Calendar> mondays(Calendar date) {
        Calendar monday = (Calendar) date.clone();
        monday.setTimeZone(TimeZone.getTimeZone("Europe/Moscow"));
        monday.setFirstDayOfWeek(Calendar.MONDAY);
        monday.setMinimalDaysInFirstWeek(4);
        monday.add(Calendar.DAY_OF_MONTH, -((monday.get(Calendar.DAY_OF_WEEK) + 5) % 7));
        clearTime(monday);
        List<Calendar> result = new ArrayList<>();
        result.add(monday);
        Calendar next = (Calendar) monday.clone();
        next.add(Calendar.DAY_OF_MONTH, 7);
        result.add(next);
        return result;
    }

    private static void clearTime(Calendar value) {
        value.set(Calendar.HOUR_OF_DAY, 0);
        value.set(Calendar.MINUTE, 0);
        value.set(Calendar.SECOND, 0);
        value.set(Calendar.MILLISECOND, 0);
    }
}
