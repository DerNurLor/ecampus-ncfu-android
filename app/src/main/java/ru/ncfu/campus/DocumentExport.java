package ru.ncfu.campus;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ru.ncfu.campus.core.DocumentFileWriter;

final class DocumentExport {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private DocumentExport() {}

    static Intent createDocument(String mime, String name) {
        String type = mime == null ? "" : mime.split(";", 2)[0].trim();
        return new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .setType(type.isEmpty() ? "application/octet-stream" : type)
                .putExtra(Intent.EXTRA_TITLE, name)
                .addCategory(Intent.CATEGORY_OPENABLE);
    }

    // The result grants access to the newly created document. Keep the write independent
    // of either Activity so it finishes even if the screen is recreated or closed.
    static void save(Context context, Uri uri, File source, boolean staged) {
        Context app = context.getApplicationContext();
        IO.execute(() -> {
            ContentResolver resolver = app.getContentResolver();
            boolean success = false;
            try {
                long written = DocumentFileWriter.copy(source, () -> resolver.openOutputStream(uri, "w"));
                long actual = storedSize(resolver, uri);
                if (actual >= 0 && actual != written) throw new IOException("Incomplete destination");
                success = true;
            } catch (IOException | RuntimeException ex) {
                // ACTION_CREATE_DOCUMENT creates a new entry, even for an existing name.
                // Some providers do not support deletion; report failure either way.
                try {
                    if (DocumentsContract.isDocumentUri(app, uri)) {
                        DocumentsContract.deleteDocument(resolver, uri);
                    }
                } catch (IOException | RuntimeException ignored) {
                    // Best effort: the provider may be unavailable.
                }
            } finally {
                if (staged && source != null) source.delete();
            }
            boolean saved = success;
            new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(app,
                    saved ? "Файл сохранён" : "Ошибка сохранения. Попробуйте ещё раз",
                    saved ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show());
        });
    }

    private static long storedSize(ContentResolver resolver, Uri uri) {
        try (ParcelFileDescriptor file = resolver.openFileDescriptor(uri, "r")) {
            return file == null ? -1 : file.getStatSize();
        } catch (IOException | RuntimeException ignored) {
            // Some document providers are write-only or do not expose a regular file.
            return -1;
        }
    }
}
