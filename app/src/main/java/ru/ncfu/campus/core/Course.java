package ru.ncfu.campus.core;

import java.util.Collections;
import java.util.List;

public final class Course {
    private final long id;
    private final String name;
    private final String url;
    private final double currentRating;
    private final double maxRating;
    private final List<LessonType> lessonTypes;
    private final boolean locked;
    private final boolean hasLectures;
    private final boolean hasInstruction;
    private final boolean hasUmk;

    public Course(long id, String name, String url, double currentRating, double maxRating) {
        this(id, name, url, currentRating, maxRating, Collections.<LessonType>emptyList());
    }
    public Course(long id, String name, String url, double currentRating, double maxRating, List<LessonType> lessonTypes) {
        this(id, name, url, currentRating, maxRating, lessonTypes, false, false, false, false);
    }
    public Course(long id, String name, String url, double currentRating, double maxRating,
                  List<LessonType> lessonTypes, boolean locked, boolean hasLectures,
                  boolean hasInstruction, boolean hasUmk) {
        this.id = id;
        this.name = name;
        this.url = url;
        this.currentRating = currentRating;
        this.maxRating = maxRating;
        this.lessonTypes = Collections.unmodifiableList(lessonTypes);
        this.locked = locked;
        this.hasLectures = hasLectures;
        this.hasInstruction = hasInstruction;
        this.hasUmk = hasUmk;
    }

    public long id() { return id; }
    public String name() { return name; }
    public String url() { return url; }
    public double currentRating() { return currentRating; }
    public double maxRating() { return maxRating; }
    public List<LessonType> lessonTypes() { return lessonTypes; }
    public boolean locked() { return locked; }
    public boolean hasLectures() { return hasLectures; }
    public boolean hasInstruction() { return hasInstruction; }
    public boolean hasUmk() { return hasUmk; }
}
