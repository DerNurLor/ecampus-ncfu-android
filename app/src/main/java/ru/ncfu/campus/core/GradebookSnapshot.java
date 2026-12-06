package ru.ncfu.campus.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Normalized equivalent of the legacy /details/zachetka frontend contract. */
public final class GradebookSnapshot {
    public static final class Education {
        private final long educationId;
        private final String fullName;
        private final Integer entranceYear;
        private final Integer course;
        private final String specialty;
        private final String specialtyName;
        private final String studyForm;
        private final Double studyPeriod;
        private final String educationLevel;
        private final List<StudyYear> studyYears;

        Education(long educationId, String fullName, Integer entranceYear, Integer course,
                String specialty, String specialtyName, String studyForm, Double studyPeriod,
                String educationLevel, List<StudyYear> studyYears) {
            this.educationId = educationId;
            this.fullName = fullName;
            this.entranceYear = entranceYear;
            this.course = course;
            this.specialty = specialty;
            this.specialtyName = specialtyName;
            this.studyForm = studyForm;
            this.studyPeriod = studyPeriod;
            this.educationLevel = educationLevel;
            this.studyYears = immutable(studyYears);
        }

        public long educationId() { return educationId; }
        public String fullName() { return fullName; }
        public Integer entranceYear() { return entranceYear; }
        public Integer course() { return course; }
        public String specialty() { return specialty; }
        public String specialtyName() { return specialtyName; }
        public String studyForm() { return studyForm; }
        public Double studyPeriod() { return studyPeriod; }
        public String educationLevel() { return educationLevel; }
        public List<StudyYear> studyYears() { return studyYears; }
    }

    public static final class StudyYear {
        private final String name;
        private final List<Term> terms;
        StudyYear(String name, List<Term> terms) { this.name = name; this.terms = immutable(terms); }
        public String name() { return name; }
        public List<Term> terms() { return terms; }
    }

    public static final class Term {
        private final String name;
        private final List<Entry> exams;
        private final List<Entry> credits;
        private final List<Entry> other;
        Term(String name, List<Entry> exams, List<Entry> credits, List<Entry> other) {
            this.name = name;
            this.exams = immutable(exams);
            this.credits = immutable(credits);
            this.other = immutable(other);
        }
        public String name() { return name; }
        public List<Entry> exams() { return exams; }
        public List<Entry> credits() { return credits; }
        public List<Entry> other() { return other; }
    }

    public static final class Entry {
        private final String discipline;
        private final double hours;
        private final String mark;
        private final String date;
        private final String teacher;
        private final String type;
        Entry(String discipline, double hours, String mark, String date, String teacher, String type) {
            this.discipline = discipline;
            this.hours = hours;
            this.mark = mark;
            this.date = date;
            this.teacher = teacher;
            this.type = type;
        }
        public String discipline() { return discipline; }
        public double hours() { return hours; }
        public String mark() { return mark; }
        public String date() { return date; }
        public String teacher() { return teacher; }
        public String type() { return type; }
    }

    public static final class Coursework {
        private final long educationId;
        private final Integer course;
        private final Integer semester;
        private final String name;
        private final String mark;
        private final String date;
        private final String teacher;
        private final String topic;
        private final String type;
        Coursework(long educationId, Integer course, Integer semester, String name, String mark,
                String date, String teacher, String topic, String type) {
            this.educationId = educationId; this.course = course; this.semester = semester;
            this.name = name; this.mark = mark; this.date = date; this.teacher = teacher;
            this.topic = topic; this.type = type;
        }
        public long educationId() { return educationId; }
        public Integer course() { return course; }
        public Integer semester() { return semester; }
        public String name() { return name; }
        public String mark() { return mark; }
        public String date() { return date; }
        public String teacher() { return teacher; }
        public String topic() { return topic; }
        public String type() { return type; }
    }

    private final List<Education> educations;
    private final List<Coursework> coursework;
    GradebookSnapshot(List<Education> educations, List<Coursework> coursework) {
        this.educations = immutable(educations);
        this.coursework = immutable(coursework);
    }
    public List<Education> educations() { return educations; }
    public List<Coursework> coursework() { return coursework; }

    private static <T> List<T> immutable(List<T> source) {
        return Collections.unmodifiableList(new ArrayList<>(source));
    }
}
