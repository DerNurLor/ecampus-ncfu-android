package ru.ncfu.campus.core;

/** Normalized fields emitted by the legacy /details parser. */
public final class ProfileEducation {
    private final String fullName, specialty, entranceYear, course, studyPeriod;
    private final String studyForm, educationLevel, institute, department, adviser, graduateWork;

    ProfileEducation(String fullName, String specialty, String entranceYear, String course,
            String studyPeriod, String studyForm, String educationLevel, String institute,
            String department, String adviser, String graduateWork) {
        this.fullName = fullName; this.specialty = specialty; this.entranceYear = entranceYear;
        this.course = course; this.studyPeriod = studyPeriod; this.studyForm = studyForm;
        this.educationLevel = educationLevel; this.institute = institute;
        this.department = department; this.adviser = adviser; this.graduateWork = graduateWork;
    }
    public String fullName() { return fullName; }
    public String specialty() { return specialty; }
    public String entranceYear() { return entranceYear; }
    public String course() { return course; }
    public String studyPeriod() { return studyPeriod; }
    public String studyForm() { return studyForm; }
    public String educationLevel() { return educationLevel; }
    public String institute() { return institute; }
    public String department() { return department; }
    public String adviser() { return adviser; }
    public String graduateWork() { return graduateWork; }
}
