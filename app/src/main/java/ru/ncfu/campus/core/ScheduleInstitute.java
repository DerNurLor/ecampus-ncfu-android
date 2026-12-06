package ru.ncfu.campus.core;

public final class ScheduleInstitute {
    private final Long id; private final String name; private final long branchId;
    ScheduleInstitute(Long id,String name,long branchId){this.id=id;this.name=name;this.branchId=branchId;}
    public Long id(){return id;} public String name(){return name;} public long branchId(){return branchId;}
}
