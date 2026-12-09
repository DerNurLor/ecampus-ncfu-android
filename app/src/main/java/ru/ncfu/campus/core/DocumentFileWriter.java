package ru.ncfu.campus.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** Stages a download before the Android picker and copies it without buffering it again. */
public final class DocumentFileWriter {
    @FunctionalInterface
    public interface Destination {
        OutputStream open() throws IOException;
    }

    private DocumentFileWriter() {}

    public static File stage(File directory, DownloadedFile download) throws IOException {
        if (download.size() == 0) throw new IOException("Empty download");
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Download cache unavailable");
        }
        File staged = File.createTempFile("material-", ".part", directory);
        boolean complete = false;
        try {
            try (OutputStream out = new FileOutputStream(staged)) {
                download.writeTo(out);
            }
            complete = true;
            return staged;
        } finally {
            if (!complete) staged.delete();
        }
    }

    public static long copy(File source, Destination destination) throws IOException {
        if (source == null || !source.isFile() || source.length() == 0) {
            throw new IOException("No file to save");
        }
        try (FileInputStream in = new FileInputStream(source)) {
            long expected = in.getChannel().size();
            if (expected == 0) throw new IOException("Empty source");
            try (OutputStream out = destination.open()) {
                if (out == null) throw new IOException("Destination unavailable");
                byte[] buffer = new byte[32 * 1024];
                long written = 0;
                for (int count; (count = in.read(buffer)) != -1; ) {
                    out.write(buffer, 0, count);
                    written += count;
                }
                if (written != expected) throw new IOException("Source changed during save");
            }
            return expected;
        }
    }
}
