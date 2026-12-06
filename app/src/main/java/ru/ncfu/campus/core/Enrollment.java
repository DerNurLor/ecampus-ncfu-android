package ru.ncfu.campus.core;

import java.util.Collections;
import java.util.List;

public final class Enrollment {
    private final long studentId;
    private final String name;
    private final String groupName;
    private final List<AcademicTerm> terms;

    public Enrollment(long studentId, String name, String groupName, List<AcademicTerm> terms) {
        this.studentId = studentId;
        this.name = name;
        this.groupName = groupName;
        this.terms = Collections.unmodifiableList(terms);
    }

    public long studentId() { return studentId; }
    public String name() { return name; }
    public String groupName() { return groupName; }
    public List<AcademicTerm> terms() { return terms; }
}
