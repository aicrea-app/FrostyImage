package com.example.frostyimage;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/** Gives the external camera temporary access to one private output file. */
public final class CaptureProvider extends ContentProvider {
    static final String FILE_NAME = "camera-output.jpg";

    @Override
    public boolean onCreate() {
        return true;
    }

    private File file(Uri uri) {
        if (!"/photo.jpg".equals(uri.getPath())) {
            throw new IllegalArgumentException("Unknown capture URI");
        }
        return new File(getContext().getCacheDir(), FILE_NAME);
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        int flags = ParcelFileDescriptor.parseMode(mode);
        return ParcelFileDescriptor.open(file(uri), flags);
    }

    @Override
    public String getType(Uri uri) {
        file(uri);
        return "image/jpeg";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        File capture = file(uri);
        String[] columns = projection == null
                ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}
                : projection;
        MatrixCursor cursor = new MatrixCursor(columns);
        Object[] values = new Object[columns.length];
        for (int i = 0; i < columns.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(columns[i])) {
                values[i] = "photo.jpg";
            } else if (OpenableColumns.SIZE.equals(columns[i])) {
                values[i] = capture.length();
            }
        }
        cursor.addRow(values);
        return cursor;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException();
    }
}
