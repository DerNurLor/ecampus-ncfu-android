package ru.ncfu.campus.core;

/** A public eCampus schedule owner: teacher, academic group, or classroom. */
public final class ScheduleTarget {
    public static final int TEACHER=1, GROUP=2, ROOM=3;
    private final long id;
    private final String name;
    private final int type;

    public ScheduleTarget(long id,String name,int type){this.id=id;this.name=name;this.type=type;}
    public long id(){return id;}
    public String name(){return name;}
    public int type(){return type;}
    public String compactLabel(){
        if(type==ROOM)return "Аудитория "+name;
        if(type!=TEACHER)return name;
        String[] parts=name.trim().split("\\s+");
        if(parts.length<2)return name;
        int surname=parts.length>=3?parts.length-3:0;
        StringBuilder value=new StringBuilder(parts[surname]).append(' ');
        for(int i=surname+1;i<parts.length;i++)for(String initial:parts[i].split("\\."))if(!initial.isEmpty())value.append(Character.toUpperCase(initial.charAt(0)));
        return value.toString();
    }
}
