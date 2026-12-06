package ru.ncfu.campus.core;

import java.util.*;

public final class ScheduleLesson {
    private final String subject, type, start, end, teacher, room, subgroup, note;
    private final int pairStart,pairEnd;
    private final long teacherId,roomId;
    private final List<ScheduleLessonGroup> groups;
    ScheduleLesson(String subject, String type, String start, String end, int pairStart,int pairEnd,String teacher,
            long teacherId,String room,long roomId,List<ScheduleLessonGroup> groups,String subgroup,String note) {
        this.subject=subject; this.type=type; this.start=start; this.end=end;
        this.pairStart=pairStart;this.pairEnd=pairEnd;
        this.teacher=teacher;this.teacherId=teacherId;this.room=room;this.roomId=roomId;
        this.groups=Collections.unmodifiableList(new ArrayList<>(groups));this.subgroup=subgroup;this.note=note;
    }
    public String subject(){return subject;} public String type(){return type;}
    public String start(){return start;} public String end(){return end;}
    public int pairStart(){return pairStart;} public int pairEnd(){return pairEnd;}
    public String teacher(){return teacher;} public String room(){return room;}
    public long teacherId(){return teacherId;} public long roomId(){return roomId;}
    public List<ScheduleLessonGroup> groups(){return groups;}
    public String subgroup(){return subgroup;} public String note(){return note;}
}
