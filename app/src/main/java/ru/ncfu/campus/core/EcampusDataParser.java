package ru.ncfu.campus.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

final class EcampusDataParser {
    private EcampusDataParser() {}

    static List<Enrollment> enrollments(String json) throws EcampusException {
        Map<String, Object> root = object(MiniJson.parse(json), "studies root");
        List<Enrollment> result = new ArrayList<>();
        for (Object value : list(first(root, "specialities", "Specialities"))) {
            Map<String, Object> item = object(value, "speciality");
            long studentId = longValue(first(item, "Id", "StudentId", "id"));
            String name = text(first(item, "Name", "SpecialityName", "SpecialtyName",
                    "Speciality", "Specialty"));
            String group = text(first(item, "GroupName", "groupName", "Group", "group"));
            List<AcademicTerm> terms = new ArrayList<>();
            for (Object yearValue : list(first(item, "AcademicYears", "academicYears"))) {
                Map<String, Object> year = object(yearValue, "academic year");
                String yearName = text(first(year, "Name", "name"));
                for (Object termValue : list(first(year, "Terms", "terms"))) {
                    Map<String, Object> term = object(termValue, "term");
                    terms.add(new AcademicTerm(
                            longValue(first(term, "Id", "id", "termId")),
                            text(first(term, "Name", "name")), yearName));
                }
            }
            result.add(new Enrollment(studentId, name, group, terms));
        }
        return result;
    }

    static List<Course> courses(String json) throws EcampusException {
        Object root = MiniJson.parse(json);
        List<Object> items;
        if (root instanceof List) items = list(root);
        else items = list(first(object(root, "courses root"), "courses", "Courses"));
        List<Course> result = new ArrayList<>();
        for (Object value : items) {
            Map<String, Object> item = object(value, "course");
            List<LessonType> types = new ArrayList<>();
            for (Object typeValue : list(first(item, "LessonTypes", "lessonTypes", "Types", "types"))) {
                Map<String, Object> type = object(typeValue, "lesson type");
                types.add(new LessonType(longValue(first(type, "Id", "id", "LessonTypeId", "lessonTypeId")),
                        text(first(type, "Name", "name", "LessonTypeName", "lessonTypeName"))));
            }
            result.add(new Course(
                    longValue(first(item, "Id", "id")),
                    text(first(item, "Name", "name")),
                    text(first(item, "Url", "url")),
                    doubleValue(first(item, "CurrentRating", "currentRating")),
                    doubleValue(first(item, "MaxRating", "maxRating")), types,
                    booleanValue(first(item, "locked", "Locked")),
                    booleanValue(first(item, "HasLectures", "hasLectures")),
                    booleanValue(first(item, "HasInstruction", "hasInstruction")),
                    booleanValue(first(item, "HasUMK", "hasUMK", "hasUmk"))));
        }
        return result;
    }

    static List<Lesson> lessons(String json) throws EcampusException {
        List<Lesson> result = new ArrayList<>();
        Object parsed = MiniJson.parse(json);
        List<Object> values = parsed instanceof List ? list(parsed) : list(first(object(parsed, "lessons root"), "lessons", "Lessons", "items", "Items"));
        for (Object value : values) {
            Map<String, Object> item = object(value, "lesson");
            result.add(new Lesson(
                    longValue(first(item, "Id", "id")),
                    nullableText(first(item, "Name", "name")),
                    nullableText(first(item, "Date", "date")),
                    nullableText(first(item, "Room", "room")),
                    nullableText(first(item, "GradeText", "gradeText")),
                    nullableText(first(item, "Theme", "theme")),
                    nullableText(first(item, "HomeWork", "homeWork", "homework")),
                    nullableText(first(item, "Teacher", "teacher")),
                    nullableDouble(first(item, "GainedScore", "gainedScore")),
                    nullableDouble(first(item, "MaxScore", "maxScore")),
                    nullableDouble(first(item, "LostScore", "lostScore")),
                    nullableDouble(first(item, "PenaltyScore", "penaltyScore")),
                    nullableInteger(first(item, "Attendance", "attendance")),
                    booleanValue(first(item, "IsCheckpoint", "isCheckpoint")),
                    booleanValue(first(item, "HasFile", "hasFile")),
                    identifierText(first(item, "LoadId", "loadId", "FileId", "fileId")),
                    nullableText(first(item, "FileUrl", "fileUrl", "DownloadUrl", "downloadUrl",
                            "FilePath", "filePath")),
                    longValue(first(item, "Kod_pr", "kod_pr", "KodPr", "kodPr"))));
        }
        return result;
    }

    private static String identifierText(Object value) {
        if (value == null) return null;
        if (value instanceof Number) {
            double number = ((Number) value).doubleValue();
            if (Double.isFinite(number) && number == Math.rint(number)) return String.valueOf(((Number) value).longValue());
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    static GradebookSnapshot gradebook(String json) throws EcampusException {
        Map<String, Object> root = object(MiniJson.parse(json), "gradebook root");
        List<GradebookSnapshot.Education> educations = new ArrayList<>();
        for (Object educationValue : list(first(root, "EducationDetails", "education_details"))) {
            Map<String, Object> education = object(educationValue, "gradebook education");
            List<GradebookSnapshot.StudyYear> years = new ArrayList<>();
            for (Object yearValue : list(first(education, "StudyYears", "study_years"))) {
                Map<String, Object> year = object(yearValue, "gradebook year");
                List<GradebookSnapshot.Term> terms = new ArrayList<>();
                for (Object termValue : list(first(year, "Terms", "terms"))) {
                    Map<String, Object> term = object(termValue, "gradebook term");
                    terms.add(new GradebookSnapshot.Term(text(first(term, "Name", "name")),
                            gradebookEntries(first(term, "Exams", "exams")),
                            gradebookEntries(first(term, "Zachets", "zachets")),
                            gradebookEntries(first(term, "Other", "other"))));
                }
                years.add(new GradebookSnapshot.StudyYear(text(first(year, "Name", "name")), terms));
            }
            educations.add(new GradebookSnapshot.Education(
                    longValue(first(education, "Id", "StudentId", "Kod_cart", "KodCart", "education_id")),
                    clean(first(education, "FullName", "full_name")),
                    nullableInteger(first(education, "EntranceYear", "entrance_year")),
                    nullableInteger(first(education, "Course", "course")),
                    clean(first(education, "Specialty", "specialty")),
                    clean(first(education, "SpecialtyName", "specialty_name")),
                    clean(first(education, "StudyForm", "study_form")),
                    nullableDouble(first(education, "StudyPeriod", "study_period")),
                    clean(first(education, "EducationLevel", "education_level")), years));
        }

        List<GradebookSnapshot.Coursework> coursework = new ArrayList<>();
        for (Object value : list(first(root, "OVZ", "ovz"))) {
            Map<String, Object> item = object(value, "coursework");
            coursework.add(new GradebookSnapshot.Coursework(
                    longValue(first(item, "EducationId", "StudentId", "Kod_cart", "KodCart", "education_id")),
                    nullableInteger(first(item, "Kurs", "kurs")),
                    nullableInteger(first(item, "Sem", "sem")), clean(first(item, "Name", "name")),
                    clean(first(item, "AttName", "mark")), date(first(item, "Date", "date")),
                    clean(first(item, "TeacherName", "teacher")), clean(first(item, "Topic", "topic")),
                    clean(first(item, "Kod_v_name", "type"))));
        }
        return new GradebookSnapshot(educations, coursework);
    }

    private static List<GradebookSnapshot.Entry> gradebookEntries(Object value) throws EcampusException {
        List<GradebookSnapshot.Entry> result = new ArrayList<>();
        for (Object rawValue : list(value)) {
            Map<String, Object> raw = object(rawValue, "gradebook entry");
            result.add(new GradebookSnapshot.Entry(clean(first(raw, "Discipline", "discipline")),
                    doubleValue(first(raw, "Hours", "hours")), clean(first(raw, "Mark", "mark")),
                    date(first(raw, "Date", "date")), clean(first(raw, "Teacher", "teacher")),
                    clean(first(raw, "Kod_v_name", "type"))));
        }
        return result;
    }

    private static Object first(Map<String, Object> object, String... names) {
        for (String name : names) if (object.containsKey(name)) return object.get(name);
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> object(Object value, String label) throws EcampusException {
        if (!(value instanceof Map)) {
            throw new EcampusException(EcampusException.Kind.PARSE,
                    "Expected JSON object for " + label);
        }
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object value) throws EcampusException {
        if (value == null) return Collections.emptyList();
        if (!(value instanceof List)) {
            throw new EcampusException(EcampusException.Kind.PARSE, "Expected JSON array");
        }
        return (List<Object>) value;
    }

    private static String text(Object value) { return value == null ? "" : String.valueOf(value); }

    private static String nullableText(Object value) {
        String result = text(value);
        return result.isEmpty() || result.equalsIgnoreCase("none")
                || result.equalsIgnoreCase("null") ? null : result;
    }

    private static String clean(Object value) { return text(value).trim(); }

    private static String date(Object value) {
        String result = clean(value);
        return result.length() > 10 ? result.substring(0, 10) : result;
    }

    private static Integer nullableInteger(Object value) {
        if (value instanceof Number) return ((Number) value).intValue();
        try { return value == null || String.valueOf(value).trim().isEmpty()
                ? null : Integer.valueOf(String.valueOf(value)); }
        catch (NumberFormatException ignored) { return null; }
    }

    private static boolean booleanValue(Object value) {
        if (value instanceof Boolean) return (Boolean) value;
        return value != null && ("true".equalsIgnoreCase(String.valueOf(value)) || "1".equals(String.valueOf(value)));
    }

    private static long longValue(Object value) {
        if (value instanceof Number) return ((Number) value).longValue();
        try { return value == null ? 0 : Long.parseLong(String.valueOf(value)); }
        catch (NumberFormatException ignored) { return 0; }
    }

    private static double doubleValue(Object value) {
        Double result = nullableDouble(value);
        return result == null ? 0 : result;
    }

    private static Double nullableDouble(Object value) {
        if (value instanceof Number) return ((Number) value).doubleValue();
        try { return value == null ? null : Double.valueOf(String.valueOf(value)); }
        catch (NumberFormatException ignored) { return null; }
    }
}
