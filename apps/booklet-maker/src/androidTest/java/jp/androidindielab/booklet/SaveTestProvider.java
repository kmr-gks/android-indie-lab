package jp.androidindielab.booklet;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;

// The provider runs in the test APK's own process, without the target APK's Kotlin runtime.
public final class SaveTestProvider extends ContentProvider {
    @Override
    public boolean onCreate() {
        return true;
    }

    private File file(String name) {
        if (!Arrays.asList("existing", "empty", "no-truncate", "unreadable", "fail-empty", "fail-existing",
                "stall", "stall-save", "stale-size", "image", "bad-image", "deep-pdf").contains(name)) {
            throw new IllegalArgumentException(name);
        }
        return new File(getContext().getCacheDir(), "save-test-" + name);
    }

    private volatile boolean started;
    private volatile boolean cancelled;

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order,
                        android.os.CancellationSignal signal) {
        if ("stall".equals(uri.getLastPathSegment())) stall(signal);
        return query(uri, projection, selection, args, order);
    }

    private void stall(android.os.CancellationSignal signal) {
        if (signal != null) signal.setOnCancelListener(() -> cancelled = true);
        started = true;
        android.os.SystemClock.sleep(10000);
    }

    @Override
    public android.content.res.AssetFileDescriptor openAssetFile(Uri uri, String mode,
            android.os.CancellationSignal signal) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        if ("stall-save".equals(name) && !"r".equals(mode)) {
            stall(signal);
            if (cancelled) throw new FileNotFoundException();
        }
        return super.openAssetFile(uri, mode, signal);
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        File target = file(name);
        if ("r".equals(mode) && "unreadable".equals(name)) {
            throw new FileNotFoundException();
        }
        if ("r".equals(mode) && "stale-size".equals(name)) {
            if (!target.exists()) {
                throw new FileNotFoundException();
            }
            return openPipeHelper(uri, "application/pdf", null, target, (output, source, type, options, file) -> {
                try (FileInputStream input = new FileInputStream(file);
                     FileOutputStream stream = new FileOutputStream(output.getFileDescriptor())) {
                    byte[] buffer = new byte[4096];
                    int length;
                    while ((length = input.read(buffer)) != -1) {
                        stream.write(buffer, 0, length);
                    }
                } catch (IOException ignored) {
                    // A reader can close early after testing whether the document is empty.
                }
            });
        }
        if (!"r".equals(mode) && name.startsWith("fail-")) {
            // Simulate damage after opening, followed by a write error.
            write(target, new byte[]{42});
            return ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY);
        }
        if ("no-truncate".equals(name) && !"r".equals(mode)) {
            if (!"w".equals(mode)) {
                throw new FileNotFoundException();
            }
            return ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_WRITE_ONLY);
        }
        return ParcelFileDescriptor.open(target, ParcelFileDescriptor.parseMode(mode));
    }

    @Override
    @SuppressWarnings("deprecation")
    public Bundle call(String method, String arg, Bundle extras) {
        Bundle result = new Bundle();
        switch (method) {
            case "probe":
                result.putBoolean("started", started);
                result.putBoolean("cancelled", cancelled);
                return result;
            case "reset":
                started = cancelled = false;
                byte[] data = extras.getByteArray("bytes");
                if (data == null) {
                    data = new byte[extras.getInt("length")];
                    Arrays.fill(data, (byte) 66);
                }
                write(file(arg), data);
                return result;
            case "size":
            case "android:deleteDocument":
                Uri uri = extras.getParcelable("uri");
                File target = file(uri.getLastPathSegment());
                if ("size".equals(method)) {
                    result.putLong("size", target.length());
                } else if (!target.delete()) {
                    throw new IllegalStateException("Could not delete test destination");
                }
                return result;
            default:
                return super.call(method, arg, extras);
        }
    }

    private static void write(File target, byte[] data) {
        try (FileOutputStream stream = new FileOutputStream(target)) {
            stream.write(data);
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    @Override public String getType(Uri uri) { return "application/pdf"; }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        String name = uri.getLastPathSegment();
        if ("stale-size".equals(name) || "image".equals(name) || "bad-image".equals(name)) {
            MatrixCursor rows = new MatrixCursor(new String[]{OpenableColumns.SIZE, OpenableColumns.DISPLAY_NAME});
            rows.addRow(new Object[]{0L, name + ".png"});
            return rows;
        }
        return null;
    }

    @Override public Uri insert(Uri uri, ContentValues values) { return null; }

    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}
