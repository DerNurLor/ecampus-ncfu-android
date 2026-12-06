package ru.ncfu.campus.core;

import java.util.*;

/** Pure normalizer for the authenticated ecampus.ncfu.ru schedule contract. */
final class EcampusScheduleParser {
    private static final String[][] TIMES={{"",""},{"08:00","09:30"},{"09:40","11:10"},{"11:20","12:50"},{"13:20","14:50"},{"15:00","16:30"},{"16:50","18:20"},{"18:30","20:00"},{"20:10","21:40"}};
    private EcampusScheduleParser(){}

    static ScheduleGroup studentGroup(String json)throws EcampusException{
        Map<?,?> root=map(MiniJson.parse(json));
        for(Object rawDay:list(first(root,"weekdays","Weekdays","Days"))){
            Map<?,?> day=map(rawDay);
            for(Object rawLesson:list(first(day,"Lessons","lessons","Items"))){
                Map<?,?> lesson=map(rawLesson);
                for(Object rawGroup:list(first(lesson,"Groups","groups"))){
                    Map<?,?> group=map(rawGroup);long id=number(first(group,"Id","id"));String name=text(first(group,"Name","name"));
                    if(id!=0&&!name.isEmpty())return new ScheduleGroup(id,name);
                }
                Map<?,?> group=map(first(lesson,"AcademicGroup","academicGroup"));long id=number(first(group,"Id","id"));String name=text(first(group,"Name","name"));
                if(id!=0&&!name.isEmpty())return new ScheduleGroup(id,name);
            }
        }
        return null;
    }

    static ScheduleWeek week(long groupId,String groupName,int week,String json)throws EcampusException{
        Object parsed=MiniJson.parse(json);List<?> rawDays;
        if(parsed instanceof List)rawDays=(List<?>)parsed;else{Map<?,?> root=map(parsed);rawDays=list(first(root,"Days","weekdays","Weekdays","Schedule","Items","Data"));}
        List<ScheduleDay> days=new ArrayList<>();
        for(Object rawDay:rawDays){Map<?,?> day=map(rawDay);String date=date(first(day,"Date","Day"));if(date.isEmpty())continue;List<ScheduleLesson> lessons=new ArrayList<>();
            for(Object rawLesson:list(first(day,"Lessons","Items"))){Map<?,?> l=map(rawLesson);int number=(int)number(first(l,"PairNumberStart","Number","LessonNumber","Order")),numberEnd=(int)number(first(l,"PairNumberEnd"));if(numberEnd==0)numberEnd=number;String start=time(first(l,"TimeBegin","TimeStart"));String end=time(first(l,"TimeEnd"));if(start.isEmpty()&&number>0&&number<TIMES.length){start=TIMES[number][0];end=TIMES[number][1];}
                Map<?,?> teacher=map(first(l,"Teacher","Lecturer")),room=map(first(l,"Aud","Classroom","Room"));
                lessons.add(new ScheduleLesson(text(first(l,"Discipline","SubjectName","Subject")),text(first(l,"LessonType","LessonTypeName","TypeName")),start,end,number,numberEnd,named(first(l,"TeacherName","Teacher","Lecturer")),relatedId(l,teacher,"TeacherId","teacherId"),named(first(l,"Aud","Classroom","RoomName","Room")),relatedId(l,room,"RoomId","roomId","AudId","audId"),groups(l),subgroup(l),text(l.get("Note"))));}
            days.add(new ScheduleDay(date,"",lessons));}
        days.sort(Comparator.comparing(ScheduleDay::date));return new ScheduleWeek(groupId,groupName,week,days,json);
    }
    static ScheduleTarget target(String json)throws EcampusException{
        Map<?,?> value=map(MiniJson.parse(json));Map<?,?> nested=map(first(value,"Model","model"));if(!nested.isEmpty())value=nested;long id=number(first(value,"Id","id"));int type=(int)number(first(value,"Type","type"));String name=text(first(value,"Name","name"));
        if(id==0||name.isEmpty()||type<ScheduleTarget.TEACHER||type>ScheduleTarget.ROOM)throw new EcampusException(EcampusException.Kind.PARSE,"Schedule target is missing");
        return new ScheduleTarget(id,name,type);
    }
    private static List<ScheduleLessonGroup> groups(Map<?,?> lesson){List<ScheduleLessonGroup> result=new ArrayList<>();for(Object raw:list(first(lesson,"Groups","groups"))){Map<?,?> value=map(raw);long id=number(first(value,"Id","id"));String name=text(first(value,"Name","name")),subgroup=text(first(value,"Subgroup","SubGroup","subgroup"));if(id!=0&&!name.isEmpty())result.add(new ScheduleLessonGroup(id,name,subgroup));}return result;}
    private static long relatedId(Map<?,?> lesson,Map<?,?> nested,String... keys){long direct=number(first(lesson,keys));return direct!=0?direct:number(first(nested,"Id","id"));}
    private static String subgroup(Map<?,?> l){String direct=text(first(l,"SubGroup","Subgroup"));if(!direct.isEmpty())return direct;for(Object value:list(first(l,"SubGroups","Groups"))){String result=text(first(map(value),"Subgroup","SubGroup"));if(!result.isEmpty())return result;}return "";}
    private static String named(Object value){return value instanceof Map?text(first(map(value),"Name","name")):text(value);}
    private static String date(Object value){String s=text(value);return s.length()>=10?s.substring(0,10):s;}
    private static String time(Object value){String s=text(value);int t=s.indexOf('T');if(t>=0&&s.length()>=t+6)return s.substring(t+1,t+6);return s.length()>=5?s.substring(0,5):s;}
    private static Object first(Map<?,?> map,String... keys){for(String key:keys)if(map.containsKey(key))return map.get(key);return null;}
    private static String text(Object v){return v==null?"":String.valueOf(v).trim();}
    private static long number(Object v){if(v instanceof Number)return((Number)v).longValue();try{return Long.parseLong(text(v));}catch(Exception e){return 0;}}
    private static Map<?,?> map(Object v){return v instanceof Map?(Map<?,?>)v:Collections.emptyMap();}
    private static List<?> list(Object v){return v instanceof List?(List<?>)v:Collections.emptyList();}
}
