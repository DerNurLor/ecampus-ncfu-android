package ru.ncfu.campus.core;

public final class Lesson {
    private final long id;
    private final String date;
    private final String name;
    private final String room;
    private final String grade;
    private final String theme;
    private final String homework;
    private final String teacher;
    private final Double gainedScore;
    private final Double maxScore;
    private final Double lostScore;
    private final Double penaltyScore;
    private final Integer attendance;
    private final boolean checkpoint;
    private final boolean hasFile;
    private final String loadId;
    private final String fileUrl;
    private final long kodPr;

    public Lesson(long id, String date, String room, String grade, Double gainedScore, Double maxScore) {
        this(id, null, date, room, grade, null, null, null, gainedScore, maxScore,
                null, null, null, false, false, null, null);
    }

    public Lesson(long id, String name, String date, String room, String grade, String theme,
                  String homework, String teacher, Double gainedScore, Double maxScore,
                  Double lostScore, Double penaltyScore, Integer attendance,
                  boolean checkpoint, boolean hasFile) {
        this(id, name, date, room, grade, theme, homework, teacher, gainedScore, maxScore,
                lostScore, penaltyScore, attendance, checkpoint, hasFile, null, null);
    }

    public Lesson(long id, String name, String date, String room, String grade, String theme,
                  String homework, String teacher, Double gainedScore, Double maxScore,
                  Double lostScore, Double penaltyScore, Integer attendance,
                  boolean checkpoint, boolean hasFile, String loadId, String fileUrl) {
        this(id, name, date, room, grade, theme, homework, teacher, gainedScore, maxScore,
                lostScore, penaltyScore, attendance, checkpoint, hasFile, loadId, fileUrl, 0);
    }

    public Lesson(long id, String name, String date, String room, String grade, String theme,
                  String homework, String teacher, Double gainedScore, Double maxScore,
                  Double lostScore, Double penaltyScore, Integer attendance,
                  boolean checkpoint, boolean hasFile, String loadId, String fileUrl, long kodPr) {
        this.id = id;
        this.name = name;
        this.date = date;
        this.room = room;
        this.grade = grade;
        this.theme = theme;
        this.homework = homework;
        this.teacher = teacher;
        this.gainedScore = gainedScore;
        this.maxScore = maxScore;
        this.lostScore = lostScore;
        this.penaltyScore = penaltyScore;
        this.attendance = attendance;
        this.checkpoint = checkpoint;
        this.hasFile = hasFile;
        this.loadId = loadId;
        this.fileUrl = fileUrl;
        this.kodPr = kodPr;
    }

    public long id() { return id; }
    public String name() { return name; }
    public String date() { return date; }
    public String room() { return room; }
    public String grade() { return grade; }
    public String theme() { return theme; }
    public String homework() { return homework; }
    public String teacher() { return teacher; }
    public Double gainedScore() { return gainedScore; }
    public Double maxScore() { return maxScore; }
    public Double lostScore() { return lostScore; }
    public Double penaltyScore() { return penaltyScore; }
    public Integer attendance() { return attendance; }
    public boolean checkpoint() { return checkpoint; }
    public boolean hasFile() { return hasFile; }
    public String loadId() { return loadId; }
    public String fileUrl() { return fileUrl; }
    public long kodPr() { return kodPr; }
}
