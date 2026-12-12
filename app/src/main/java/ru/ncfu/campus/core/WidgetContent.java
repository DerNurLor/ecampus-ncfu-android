package ru.ncfu.campus.core;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Platform-independent projections of the same offline data used inside the app. */
public final class WidgetContent {
    public final String main, detail, note;
    public final boolean heading;
    public final String scheduleDate;

    public WidgetContent(String main, String detail, String note) {
        this(main, detail, note, false, "");
    }

    private WidgetContent(String main, String detail, String note, boolean heading) {
        this(main, detail, note, heading, "");
    }

    private WidgetContent(String main, String detail, String note, boolean heading, String scheduleDate) {
        this.main = main; this.detail = detail; this.note = note; this.heading = heading;
        this.scheduleDate = scheduleDate;
    }

    public static boolean canShowPersonal(boolean guest, boolean hasStudies, boolean enabled) {
        return !guest && hasStudies && enabled;
    }

    private static final TimeZone MOSCOW = TimeZone.getTimeZone("Europe/Moscow");

    public static Calendar moscow(long time) {
        Calendar clock = Calendar.getInstance(MOSCOW);
        clock.setTimeInMillis(time);
        return clock;
    }

    private static SimpleDateFormat format(String pattern, Locale locale) {
        SimpleDateFormat date = new SimpleDateFormat(pattern, locale);
        date.setTimeZone(MOSCOW);
        return date;
    }

    public static WidgetContent schedule(ScheduleWeek current, ScheduleWeek next, long time, String group) {
        if (group.isEmpty()) return new WidgetContent("Выберите группу", "Откройте расписание", "");
        List<TimedLesson> candidates = lessons(current, time, false);
        candidates.addAll(lessons(next, time, true));
        TimedLesson upcoming = null;
        for (TimedLesson value : candidates) {
            if (value.start <= time && time < value.end) return value.row("Сейчас", group);
            if (value.start >= time && upcoming == null) upcoming = value;
        }
        if (upcoming != null) return upcoming.row("Следующая пара", group);
        return new WidgetContent(validWeek(current, time, false) ? "Предстоящих пар нет" : "Расписание не загружено",
                "Откройте расписание", group);
    }

    public static int scheduleOffset(String date, long time) {
        if (date == null || date.isEmpty()) return 0;
        Calendar day = moscow(time);
        SimpleDateFormat iso = format("yyyy-MM-dd", Locale.ROOT);
        // Only dates within the public schedule window can be opened from a widget.
        for (int offset = 0; offset < 14; offset++, day.add(Calendar.DATE, 1))
            if (iso.format(day.getTime()).equals(date)) return offset;
        return 0;
    }

    public static List<WidgetContent> scheduleWeek(ScheduleWeek week, long time, boolean next, String group) {
        if (group.isEmpty()) return Collections.singletonList(new WidgetContent("Выберите группу", "Откройте расписание", ""));
        if (!validWeek(week, time, next))
            return Collections.singletonList(new WidgetContent("Неделя не загружена", group, "Откройте расписание"));
        List<WidgetContent> rows = new ArrayList<>();
        String lastDay = "";
        for (TimedLesson value : lessons(week, time, next)) {
            if (!lastDay.equals(value.dayKey)) {
                lastDay = value.dayKey;
                rows.add(new WidgetContent(value.compactDay, "", "", true));
            }
            rows.add(value.row(value.start <= time && time < value.end ? "Сейчас" : "", ""));
        }
        if (rows.isEmpty()) rows.add(new WidgetContent("На этой неделе пар нет", group, ""));
        return rows;
    }

    /** Local presentation changes at starts/ends or at midnight, without a network call. */
    public static long nextScheduleChange(ScheduleWeek current, ScheduleWeek next, long time) {
        Calendar tomorrow = moscow(time);
        tomorrow.add(Calendar.DAY_OF_MONTH, 1);
        tomorrow.set(Calendar.HOUR_OF_DAY, 0); tomorrow.set(Calendar.MINUTE, 0);
        tomorrow.set(Calendar.SECOND, 0); tomorrow.set(Calendar.MILLISECOND, 0);
        long boundary = tomorrow.getTimeInMillis();
        List<TimedLesson> values = lessons(current, time, false);
        values.addAll(lessons(next, time, true));
        for (TimedLesson value : values) {
            if (value.start > time) boundary = Math.min(boundary, value.start);
            if (value.end > time) boundary = Math.min(boundary, value.end);
        }
        return boundary;
    }

    private static boolean validWeek(ScheduleWeek week, long time, boolean next) {
        if (week == null) return false;
        Calendar monday = ScheduleCacheWindow.mondays(moscow(time)).get(next ? 1 : 0);
        if (week.week() != monday.get(Calendar.WEEK_OF_YEAR)) return false;
        return week.days().isEmpty() || daysInsideWeek(week, monday);
    }

    private static boolean daysInsideWeek(ScheduleWeek week, Calendar monday) {
        for (ScheduleDay day : week.days()) if (inWeek(day.date(), monday)) return true;
        return false;
    }

    private static boolean inWeek(String day, Calendar monday) {
        SimpleDateFormat iso = format("yyyy-MM-dd", Locale.ROOT);
        String first = iso.format(monday.getTime());
        Calendar end = (Calendar) monday.clone();
        end.add(Calendar.DAY_OF_MONTH, 7);
        return day.compareTo(first) >= 0 && day.compareTo(iso.format(end.getTime())) < 0;
    }

    private static List<TimedLesson> lessons(ScheduleWeek week, long time, boolean next) {
        List<TimedLesson> values = new ArrayList<>();
        Calendar monday = ScheduleCacheWindow.mondays(moscow(time)).get(next ? 1 : 0);
        if (week == null || week.week() != monday.get(Calendar.WEEK_OF_YEAR)) return values;
        SimpleDateFormat iso = format("yyyy-MM-dd", Locale.ROOT);
        iso.setLenient(false);
        for (ScheduleDay day : week.days()) {
            if (!inWeek(day.date(), monday)) continue;
            try {
                long midnight = iso.parse(day.date()).getTime();
                for (ScheduleLesson lesson : day.lessons()) values.add(new TimedLesson(day.date(), midnight, lesson));
            } catch (java.text.ParseException ignored) { }
        }
        values.sort(java.util.Comparator.comparing((TimedLesson value) -> value.dayKey)
                .thenComparingLong(value -> value.start < 0 ? Long.MAX_VALUE : value.start));
        return values;
    }

    private static long lessonTime(long midnight, String value) {
        if (!value.matches("[0-9]{1,2}:[0-9]{2}")) return -1;
        String[] parts = value.split(":");
        int hour = Integer.parseInt(parts[0]), minute = Integer.parseInt(parts[1]);
        return hour < 24 && minute < 60 ? midnight + (hour * 60L + minute) * 60000L : -1;
    }

    private static final class TimedLesson {
        final String dayKey, dayLabel, shortDay, compactDay;
        final ScheduleLesson lesson;
        final long start, end;

        TimedLesson(String dayKey, long midnight, ScheduleLesson lesson) {
            this.dayKey = dayKey;
            this.dayLabel = format("EEEE, d MMMM", new Locale("ru")).format(midnight);
            this.shortDay = format("d MMM", new Locale("ru")).format(midnight);
            this.compactDay = format("EEE, d MMM", new Locale("ru")).format(midnight);
            this.lesson = lesson;
            start = lessonTime(midnight, lesson.start());
            end = start < 0 ? -1 : lessonTime(midnight, lesson.end());
        }

        WidgetContent row(String status, String group) {
            String hours = joinTime(lesson.start(), lesson.end());
            String room = lesson.room();
            if (!room.isEmpty() && !room.toLowerCase(Locale.ROOT).contains("ауд")) room = "ауд. " + room;
            String subgroup = ScheduleLessonGroup.subgroupLabel(lesson.subgroup());
            return new WidgetContent(lesson.subject().isEmpty() ? "Занятие" : lesson.subject(),
                    lines(join(status, group), join(group.isEmpty() ? shortDay : dayLabel, hours), lesson.type()),
                    lines(lesson.teacher(), room, subgroup), false, dayKey);
        }
    }

    private static String joinTime(String start, String end) {
        return start.isEmpty() ? end : end.isEmpty() ? start : start + "–" + end;
    }

    public static List<WidgetContent> grades(GradebookSnapshot book, long programId, String programName) {
        GradebookSnapshot.Education education = education(book, programId, programName);
        if (education == null) return Collections.singletonList(missing());
        List<Result> entries = new ArrayList<>();
        for (GradebookSnapshot.StudyYear year : education.studyYears())
            for (GradebookSnapshot.Term term : year.terms()) entries.addAll(results(term, false));
        for (GradebookSnapshot.Coursework work : book.coursework())
            if (belongs(book, education, work)) entries.add(result(work));
        List<WidgetContent> rows = new ArrayList<>();
        rows.add(new WidgetContent(educationName(education), "", "", true));
        appendResults(rows, entries);
        if (rows.size() == 1) rows.add(new WidgetContent("Оценок пока нет", "", ""));
        return rows;
    }

    public static List<WidgetContent> gradebook(GradebookSnapshot book, long programId, String programName,
                                               long time, boolean wholeYear) {
        GradebookSnapshot.Education education = education(book, programId, programName);
        if (education == null) return Collections.singletonList(missing());
        Calendar clock = moscow(time);
        int month = clock.get(Calendar.MONTH) + 1;
        Integer course = education.course();
        if ((course == null || course <= 0) && education.entranceYear() != null) {
            int fromEntrance = clock.get(Calendar.YEAR) - education.entranceYear() + (month >= 9 ? 1 : 0);
            if (fromEntrance > 0) course = fromEntrance;
        }
        List<WidgetContent> rows = new ArrayList<>();
        String title = course != null && course > 0 ? join(educationName(education), course + " курс")
                : educationName(education);
        rows.add(new WidgetContent(title, "", "", true));
        if (course == null || course <= 0) {
            rows.add(new WidgetContent("Текущий курс не указан", "Откройте зачётку", ""));
            return rows;
        }
        int expected = course * 2 - (month == 1 || month >= 9 ? 1 : 0);
        java.util.Set<Integer> shown = new java.util.HashSet<>();
        for (GradebookSnapshot.StudyYear year : education.studyYears()) {
            if (!course.equals(AcademicSelection.courseNumber(year.name()))) continue;
            for (GradebookSnapshot.Term term : year.terms()) {
                Integer number = AcademicSelection.courseNumber(term.name());
                if (number == null || !wholeYear && number != expected) continue;
                shown.add(number);
                List<Result> values = results(term, true);
                for (GradebookSnapshot.Coursework work : book.coursework())
                    if (belongs(book, education, work) && number.equals(work.semester())
                            && (work.course() == null || course.equals(work.course()))) values.add(result(work));
                rows.add(new WidgetContent(number + " семестр", "", "", true));
                appendResults(rows, values);
            }
        }
        List<Result> yearOnly = new ArrayList<>();
        for (GradebookSnapshot.Coursework work : book.coursework()) {
            if (!belongs(book, education, work) || work.course() != null && !course.equals(work.course())) continue;
            if (work.semester() != null ? !shown.contains(work.semester()) &&
                    (work.semester() == expected || wholeYear && (work.semester() + 1) / 2 == course)
                    : wholeYear && course.equals(work.course())) yearOnly.add(result(work));
        }
        if (!yearOnly.isEmpty()) {
            rows.add(new WidgetContent("Курсовые работы", "", "", true));
            appendResults(rows, yearOnly);
        }
        boolean found = false;
        for (WidgetContent row : rows) if (!row.heading) found = true;
        if (!found) rows.add(new WidgetContent(wholeYear ? "За учебный год записей пока нет"
                : "За текущий семестр записей пока нет", wholeYear ? "" : expected + " семестр", ""));
        return rows;
    }

    public static List<WidgetContent> progressRows(List<Course> courses, String period) {
        List<WidgetContent> rows = new ArrayList<>();
        rows.add(progress(courses, period));
        if (courses == null) return rows;
        java.text.NumberFormat number = java.text.NumberFormat.getNumberInstance(new Locale("ru"));
        number.setMaximumFractionDigits(1);
        for (Course course : courses) {
            String points = rated(course) ? number.format(course.currentRating()) + " / "
                    + number.format(course.maxRating()) : "Баллы не указаны";
            rows.add(new WidgetContent(course.name(), points, ""));
        }
        return rows;
    }

    private static boolean rated(Course course) {
        return Double.isFinite(course.maxRating()) && course.maxRating() > 0
                && Double.isFinite(course.currentRating()) && course.currentRating() >= 0;
    }

    public static WidgetContent progress(List<Course> courses, String period) {
        if (courses == null) return missing();
        if (courses.isEmpty()) return new WidgetContent("Нет предметов", "", period);
        int rated = 0;
        double earned = 0, maximum = 0;
        for (Course course : courses) if (rated(course)) {
            rated++;
            earned += course.currentRating();
            maximum += course.maxRating();
        }
        java.text.NumberFormat format = java.text.NumberFormat.getNumberInstance(new Locale("ru"));
        format.setMaximumFractionDigits(1);
        return new WidgetContent("Предметов: " + courses.size(), rated == 0 ? "Баллы не указаны"
                : "Баллы: " + format.format(earned) + " / " + format.format(maximum), period);
    }

    public static String join(String first, String second) {
        first = first == null ? "" : first.trim();
        second = second == null ? "" : second.trim();
        return first.isEmpty() ? second : second.isEmpty() ? first : first + " · " + second;
    }

    public static WidgetContent missing() {
        return new WidgetContent("Данных пока нет", "Откройте раздел для загрузки", "");
    }

    static GradebookSnapshot.Education education(GradebookSnapshot book, long id, String name) {
        if (book == null) return null;
        for (GradebookSnapshot.Education value : book.educations())
            if (id > 0 && value.educationId() == id) return value;
        GradebookSnapshot.Education match = null;
        for (GradebookSnapshot.Education value : book.educations()) {
            if (!AcademicSelection.sameProgramName(educationName(value), name)) continue;
            if (match != null) return null;
            match = value;
        }
        if (match != null) return match;
        return id == 0 && (name == null || name.isEmpty()) && book.educations().size() == 1
                ? book.educations().get(0) : null;
    }

    private static String educationName(GradebookSnapshot.Education education) {
        return education.specialtyName().isEmpty() ? education.specialty() : education.specialtyName();
    }

    public static String lines(String... values) {
        StringBuilder visible = new StringBuilder();
        for (String value : values) {
            if (value == null || value.trim().isEmpty()) continue;
            if (visible.length() > 0) visible.append('\n');
            visible.append(value.trim());
        }
        return visible.toString();
    }

    private static List<Result> results(GradebookSnapshot.Term term, boolean includeUnmarked) {
        List<Result> entries = new ArrayList<>();
        addEntries(entries, term.exams(), "Экзамен", includeUnmarked);
        addEntries(entries, term.credits(), "Зачёт", includeUnmarked);
        addEntries(entries, term.other(), "", includeUnmarked);
        return entries;
    }

    private static void addEntries(List<Result> values, List<GradebookSnapshot.Entry> entries, String fallbackType, boolean includeUnmarked) {
        for (GradebookSnapshot.Entry entry : entries) {
            if (entry.discipline().isEmpty()) continue;
            boolean unmarked = entry.mark().trim().isEmpty();
            if (includeUnmarked || !unmarked) values.add(new Result(entry.discipline(),
                    unmarked ? "Оценка не выставлена" : entry.mark(), entry.date(),
                    entry.type().isEmpty() ? fallbackType : entry.type(), entry.teacher()));
        }
    }

    private static boolean belongs(GradebookSnapshot book, GradebookSnapshot.Education education,
                                   GradebookSnapshot.Coursework work) {
        return !work.mark().trim().isEmpty() && (work.educationId() == 0 ? book.educations().size() == 1
                : work.educationId() == education.educationId());
    }

    private static Result result(GradebookSnapshot.Coursework work) {
        String type = work.type().isEmpty() ? "Курсовая работа" : work.type();
        return new Result(work.name(), work.mark(), work.date(), type, work.teacher());
    }

    private static void appendResults(List<WidgetContent> rows, List<Result> entries) {
        entries.sort(java.util.Comparator.comparing((Result value) -> value.date).reversed());
        for (Result entry : entries) rows.add(entry.row);
    }

    private static final class Result {
        final String date;
        final WidgetContent row;
        Result(String name, String mark, String value, String type, String teacher) {
            date = sortableDate(value);
            String displayDate = date.isEmpty() ? value : date.substring(8) + "." + date.substring(5, 7) + "." + date.substring(0, 4);
            row = new WidgetContent(name, join(mark, displayDate), lines(type, teacher));
        }
    }

    static String sortableDate(String value) {
        if (value == null) return "";
        if (value.matches("\\d{4}-\\d{2}-\\d{2}.*")) return value.substring(0, 10);
        if (value.matches("\\d{2}\\.\\d{2}\\.\\d{4}.*"))
            return value.substring(6, 10) + "-" + value.substring(3, 5) + "-" + value.substring(0, 2);
        return "";
    }
}
