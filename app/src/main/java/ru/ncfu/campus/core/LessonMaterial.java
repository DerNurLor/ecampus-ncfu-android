package ru.ncfu.campus.core;

/** Read-only file advertised by the eCampus lesson chat endpoint. */
public final class LessonMaterial {
    private final String name;
    private final long size;
    private final String downloadPath;
    private final long kodPr;
    private final String kodCont;
    private final long fileTypeId;

    LessonMaterial(String name, long size, String downloadPath, long kodPr,
                   String kodCont, long fileTypeId) {
        this.name = name;
        this.size = size;
        this.downloadPath = downloadPath;
        this.kodPr = kodPr;
        this.kodCont = kodCont;
        this.fileTypeId = fileTypeId;
    }

    public String name() { return name; }
    public long size() { return size; }
    public String downloadPath() { return downloadPath; }
    public long kodPr() { return kodPr; }
    public String kodCont() { return kodCont; }
    public long fileTypeId() { return fileTypeId; }
}
