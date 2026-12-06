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

    public ScheduleDay dayOn(String date) {
        for (ScheduleDay day : days) if (day.date().equals(date)) return day;
        return null;
    }

    /** Returns the first or last day with lessons inside the requested Monday–Sunday week. */
    public Calendar teachingDay(Calendar monday, boolean last) {
        Calendar date = (Calendar) monday.clone();
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        iso.setTimeZone(date.getTimeZone());
        if (last) date.add(Calendar.DAY_OF_MONTH, 6);
        for (int i = 0; i < 7; i++, date.add(Calendar.DAY_OF_MONTH, last ? -1 : 1)) {
            ScheduleDay day = dayOn(iso.format(date.getTime()));
            if (day != null && !day.lessons().isEmpty()) return date;
        }
        return null;
    }
}
