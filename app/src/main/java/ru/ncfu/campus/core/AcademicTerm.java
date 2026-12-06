package ru.ncfu.campus.core;

public final class AcademicTerm {
    private final long id;
    private final String name;
    private final String academicYear;

    public AcademicTerm(long id, String name, String academicYear) {
        this.id = id;
        this.name = name;
        this.academicYear = academicYear;
    }

    public long id() { return id; }
    public String name() { return name; }
    public String academicYear() { return academicYear; }
}
