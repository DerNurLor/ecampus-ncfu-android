package ru.ncfu.campus.core;

import java.util.Collections;
import java.util.List;

public final class StudiesSnapshot {
    private final String viewModelJson;
    private final List<Enrollment> enrollments;

    public StudiesSnapshot(String viewModelJson, List<Enrollment> enrollments) {
        this.viewModelJson = viewModelJson;
        this.enrollments = Collections.unmodifiableList(enrollments);
    }

    public String viewModelJson() { return viewModelJson; }
    public List<Enrollment> enrollments() { return enrollments; }
}
