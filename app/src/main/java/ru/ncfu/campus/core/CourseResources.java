package ru.ncfu.campus.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Grade rows and resource links normalized from an authenticated course page. */
public final class CourseResources {
    public static final class Link {
        private final String name;
        private final String url;
        public Link(String name, String url) { this.name = name; this.url = url; }
        public String name() { return name; }
        public String url() { return url; }
    }
    private final List<List<String>> gradeRows;
    private final List<Link> files;
    private final List<Link> externalLinks;
    CourseResources(List<List<String>> gradeRows, List<Link> files, List<Link> externalLinks) {
        List<List<String>> rows = new ArrayList<>();
        for (List<String> row : gradeRows) rows.add(Collections.unmodifiableList(new ArrayList<>(row)));
        this.gradeRows = Collections.unmodifiableList(rows);
        this.files = Collections.unmodifiableList(new ArrayList<>(files));
        this.externalLinks = Collections.unmodifiableList(new ArrayList<>(externalLinks));
    }
    public List<List<String>> gradeRows() { return gradeRows; }
    public List<Link> files() { return files; }
    public List<Link> externalLinks() { return externalLinks; }
}
