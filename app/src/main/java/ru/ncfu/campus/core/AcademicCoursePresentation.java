package ru.ncfu.campus.core;

import java.util.Locale;

/** Pure UI-facing normalization for controls that are actually present in course data. */
public final class AcademicCoursePresentation {
    private AcademicCoursePresentation() {}

    public static String assessment(Course course) {
        for (LessonType type : course.lessonTypes()) {
            String name = normalized(type.name());
            if (name.contains("дифф") && name.contains("зач")) return "Дифференцированный зачёт";
        }
        for (LessonType type : course.lessonTypes()) {
            String name = normalized(type.name());
            if (name.contains("экзам")) return "Экзамен";
            if (name.contains("зач")) return "Зачёт";
        }
        return "";
    }

    private static String normalized(String value) {
        return value == null ? "" : value.trim().toLowerCase(new Locale("ru"));
    }
}
