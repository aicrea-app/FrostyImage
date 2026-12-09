package com.example.frostyimage;

import android.app.Application;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;

import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Owns the working document and asynchronous operations across Activity recreation. */
public final class EditorViewModel extends AndroidViewModel {
    private static final int MAX_SIDE = 2400;
    final EditorState editor = new EditorState();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private int revision;
    private int generation;
    private boolean initialized;
    private boolean busy;
    private boolean cleared;
    private String status = "Preparing the demo image…";
    private Uri pendingShare;

    public EditorViewModel(Application application) {
        super(application);
        editor.setChangeListener(this::changed);
    }

    LiveData<Integer> changes() {
        return changes;
    }

    private void changed() {
        if (!cleared) {
            changes.setValue(++revision);
        }
    }

    boolean isBusy() {
        return busy;
    }

    String getStatus() {
        return status;
    }

    Uri takePendingShare() {
        Uri uri = pendingShare;
        pendingShare = null;
        return uri;
    }

    void initialize() {
        if (!initialized) {
            loadImage(null);
        }
    }

    void loadImage(Uri uri) {
        if (cleared) {
            return;
        }
        initialized = true;
        editor.endStroke();
        busy = true;
        status = uri == null ? "Preparing the demo image…" : "Creating the frost…";
        int request = ++generation;
        changed();
        ContentResolver resolver = getApplication().getContentResolver();
        worker.execute(() -> {
            Bitmap photo = null;
            Bitmap frozen = null;
            try {
                if (uri == null) {
                    photo = FrostEffects.demo();
                } else {
                    photo = ImageDecoder.decodeBitmap(
                            ImageDecoder.createSource(resolver, uri),
                            (decoder, info, source) -> {
                                int width = info.getSize().getWidth();
                                int height = info.getSize().getHeight();
                                float scale = Math.min(1f, (float) MAX_SIDE / Math.max(width, height));
                                decoder.setTargetSize(Math.max(1, Math.round(width * scale)),
                                        Math.max(1, Math.round(height * scale)));
                                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                            });
                }
                frozen = FrostEffects.createFrost(photo);
                Bitmap finalPhoto = photo;
                Bitmap finalFrost = frozen;
                main.post(() -> {
                    if (cleared || request != generation) {
                        finalPhoto.recycle();
                        finalFrost.recycle();
                        return;
                    }
                    try {
                        editor.setImage(finalPhoto, finalFrost);
                        status = "Draw on the glass to reveal the image.";
                    } catch (OutOfMemoryError | RuntimeException error) {
                        finalPhoto.recycle();
                        finalFrost.recycle();
                        status = "Could not open image. Try a different photo.";
                    }
                    busy = false;
                    changed();
                });
            } catch (Exception | OutOfMemoryError error) {
                if (photo != null) {
                    photo.recycle();
                }
                if (frozen != null) {
                    frozen.recycle();
                }
                main.post(() -> {
                    if (!cleared && request == generation) {
                        busy = false;
                        status = "Could not open image. Try a different photo.";
                        changed();
                    }
                });
            }
        });
    }

    void export(boolean share) {
        if (busy || !editor.hasImage() || cleared) {
            return;
        }
        Bitmap result;
        try {
            result = editor.export();
        } catch (OutOfMemoryError error) {
            status = "Not enough memory to save this image.";
            changed();
            return;
        }
        busy = true;
        status = share ? "Preparing image to share…" : "Saving image…";
        changed();
        ContentResolver resolver = getApplication().getContentResolver();
        worker.execute(() -> {
            Uri uri = null;
            try {
                String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US)
                        .format(new Date());
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, "FrostyImage_" + timestamp + ".jpg");
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FrostyImage");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
                uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (uri == null) {
                    throw new IllegalStateException("MediaStore insert failed");
                }
                try (OutputStream output = resolver.openOutputStream(uri)) {
                    if (output == null || !result.compress(Bitmap.CompressFormat.JPEG, 94, output)) {
                        throw new IllegalStateException("Image compression failed");
                    }
                }
                values.clear();
                values.put(MediaStore.Images.Media.IS_PENDING, 0);
                resolver.update(uri, values, null, null);
                Uri savedUri = uri;
                main.post(() -> {
                    if (!cleared) {
                        busy = false;
                        status = "Saved to Pictures/FrostyImage.";
                        if (share) {
                            pendingShare = savedUri;
                        }
                        changed();
                    }
                });
            } catch (Exception error) {
                if (uri != null) {
                    try {
                        resolver.delete(uri, null, null);
                    } catch (RuntimeException ignored) {
                    }
                }
                main.post(() -> {
                    if (!cleared) {
                        busy = false;
                        status = "Could not save the image.";
                        changed();
                    }
                });
            } finally {
                result.recycle();
            }
        });
    }

    @Override
    protected void onCleared() {
        cleared = true;
        editor.setChangeListener(null);
        editor.release();
        worker.shutdown();
        super.onCleared();
    }
}
