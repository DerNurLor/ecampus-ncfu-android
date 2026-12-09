package ru.ncfu.campus.core;

import java.io.IOException;
import java.io.OutputStream;

public final class DownloadedFile {
    private final byte[] content;
    private final String contentType;
    private final String contentDisposition;
    DownloadedFile(byte[] content, String contentType, String contentDisposition) {
        this.content = content.clone(); this.contentType = contentType;
        this.contentDisposition = contentDisposition;
    }
    public byte[] content() { return content.clone(); }
    int size() { return content.length; }
    void writeTo(OutputStream output) throws IOException { output.write(content); }
    public String contentType() { return contentType; }
    public String contentDisposition() { return contentDisposition; }
}
