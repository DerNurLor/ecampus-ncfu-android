package ru.ncfu.campus.core;

import java.util.*;

public final class ScheduleDay {
    private final String date, weekday;
    private final List<ScheduleLesson> lessons;
    ScheduleDay(String date,String weekday,List<ScheduleLesson> lessons){
        this.date=date;this.weekday=weekday;this.lessons=Collections.unmodifiableList(new ArrayList<>(lessons));
    }
    public String date(){return date;} public String weekday(){return weekday;}
    public List<ScheduleLesson> lessons(){return lessons;}
}
