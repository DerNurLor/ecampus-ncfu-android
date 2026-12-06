package ru.ncfu.campus;

import java.util.*;
import ru.ncfu.campus.core.*;

/** Conservative comparison shared by foreground and background schedule refreshes. */
final class ScheduleChanges {
    static List<String> detect(ScheduleWeek oldWeek,ScheduleWeek newWeek){List<String> changes=new ArrayList<>();if(oldWeek.days().isEmpty()||newWeek.days().isEmpty())return changes;Map<String,ScheduleLesson> oldLessons=index(oldWeek),newLessons=index(newWeek);for(Map.Entry<String,ScheduleLesson> entry:newLessons.entrySet()){ScheduleLesson before=oldLessons.get(entry.getKey()),after=entry.getValue();String date=entry.getKey().split("\\|",2)[0];if(before==null)changes.add("Добавлено · "+date+" · "+after.start()+" · "+after.subject());else{List<String> fields=new ArrayList<>();if(!Objects.equals(before.start(),after.start())||!Objects.equals(before.end(),after.end()))fields.add("время "+before.start()+"–"+before.end()+" → "+after.start()+"–"+after.end());if(!Objects.equals(before.room(),after.room()))fields.add("аудитория "+or(before.room())+" → "+or(after.room()));if(!Objects.equals(before.teacher(),after.teacher()))fields.add("преподаватель изменён");if(!fields.isEmpty())changes.add("Изменено · "+date+" · "+after.subject()+" · "+String.join(", ",fields));}}for(Map.Entry<String,ScheduleLesson> entry:oldLessons.entrySet())if(!newLessons.containsKey(entry.getKey()))changes.add("Удалено · "+entry.getKey().split("\\|",2)[0]+" · "+entry.getValue().start()+" · "+entry.getValue().subject());return changes;}
    private static Map<String,ScheduleLesson> index(ScheduleWeek week){Map<String,ScheduleLesson> values=new LinkedHashMap<>();for(ScheduleDay day:week.days())for(ScheduleLesson lesson:day.lessons()){String base=day.date()+"|"+lesson.subject()+"|"+lesson.type()+"|"+lesson.subgroup(),key=base;int duplicate=2;while(values.containsKey(key))key=base+"|"+(duplicate++);values.put(key,lesson);}return values;}
    private static String or(String value){return value==null||value.trim().isEmpty()?"—":value;}
}
