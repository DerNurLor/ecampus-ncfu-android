package ru.ncfu.campus.core;

/** A searchable timetable group from the legacy schedule service. */
public final class ScheduleGroup {
    private final long id;
    private final String name;
    public ScheduleGroup(long id,String name){this.id=id;this.name=name;}
    public long id(){return id;}
    public String name(){return name;}
}
