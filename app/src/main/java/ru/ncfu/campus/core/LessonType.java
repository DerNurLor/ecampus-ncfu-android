package ru.ncfu.campus.core;

public final class LessonType {
    private final long id;
    private final String name;
    public LessonType(long id, String name) { this.id = id; this.name = name == null ? "" : name; }
    public long id() { return id; }
    public String name() { return name; }
}
