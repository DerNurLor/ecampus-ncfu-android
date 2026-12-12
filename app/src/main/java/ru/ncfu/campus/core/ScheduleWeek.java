package ru.ncfu.campus.core;

import java.text.SimpleDateFormat;
import java.util.*;

public final class ScheduleWeek {
    private final long groupId; private final String groupName, sourceJson;
    private final int week; private final List<ScheduleDay> days;
    ScheduleWeek(long groupId,String groupName,int week,List<ScheduleDay> days,String sourceJson){
        this.groupId=groupId;this.groupName=groupName;this.week=week;this.sourceJson=sourceJson;
        this.days=Collections.unmodifiableList(new ArrayList<>(days));
    }
    public long groupId(){return groupId;} public String groupName(){return groupName;}
    public int week(){return week;} public List<ScheduleDay> days(){return days;}
    public String sourceJson(){return sourceJson;}

    /**
     * Display numbering only. The timetable endpoint does not supply term start dates;
     * use September 1 and February 1 as the default autumn and spring anchors.
     * The Monday–Sunday week containing the start date is week 1.
     */
    public static int semesterWeek(Calendar monday) {
        Calendar sunday = (Calendar) monday.clone();
        sunday.add(Calendar.DATE, 6);
        int month = sunday.get(Calendar.MONTH);
        int year = sunday.get(Calendar.YEAR);
        boolean autumn = month >= Calendar.SEPTEMBER || month == Calendar.JANUARY;
        if (month == Calendar.JANUARY) year--;

        Calendar firstMonday = (Calendar) monday.clone();
        firstMonday.set(year, autumn ? Calendar.SEPTEMBER : Calendar.FEBRUARY, 1);
        firstMonday.add(Calendar.DATE, -((firstMonday.get(Calendar.DAY_OF_WEEK) + 5) % 7));
        int weeks = 1;
        while (firstMonday.before(monday)) {
            firstMonday.add(Calendar.DATE, 7);
            weeks++;
        }
        return weeks;
    }

    /** Full Monday–Sunday interval, even if some or all days have no lessons. */
    public String calendarRange(Calendar monday) {
        Calendar sunday = (Calendar) monday.clone();
        sunday.add(Calendar.DATE, 6);
        SimpleDateFormat date = new SimpleDateFormat("dd.MM.yy", Locale.ROOT);
        date.setTimeZone(monday.getTimeZone());
        return date.format(monday.getTime()) + " - " + date.format(sunday.getTime());
    }

    public ScheduleDay dayOn(String date) {
        for (ScheduleDay day : days) if (day.date().equals(date)) return day;
        return null;
    }

    /** Returns the first or last day with lessons inside the requested Monday–Sunday week. */
    public Calendar teachingDay(Calendar monday, boolean last) {
        return findTeachingDay(monday, last ? 6 : 0, last ? -1 : 1);
    }

    /** Finds the next teaching day strictly beyond the current date, within this week. */
    public Calendar adjacentTeachingDay(Calendar monday, Calendar current, int direction) {
        if (direction != 1 && direction != -1) return null;
        int offset = (current.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        Calendar anchor = (Calendar) monday.clone();
        anchor.add(Calendar.DATE, offset);
        if (!isoDate(monday).format(anchor.getTime()).equals(isoDate(monday).format(current.getTime()))) return null;
        return findTeachingDay(monday, offset + direction, direction);
    }

    private Calendar findTeachingDay(Calendar monday, int offset, int direction) {
        Calendar date = (Calendar) monday.clone();
        date.add(Calendar.DATE, offset);
        SimpleDateFormat iso = isoDate(monday);
        for (int i = offset; i >= 0 && i < 7; i += direction, date.add(Calendar.DATE, direction)) {
            ScheduleDay day = dayOn(iso.format(date.getTime()));
            if (day != null && !day.lessons().isEmpty()) return date;
        }
        return null;
    }

    private SimpleDateFormat isoDate(Calendar date) {
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        iso.setTimeZone(date.getTimeZone());
        return iso;
    }
}
