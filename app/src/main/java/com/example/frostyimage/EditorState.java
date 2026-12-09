package com.example.frostyimage;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.ArrayList;

final class EditorState {
    private static final int UNDO_LIMIT = 30;

    private static final class Stroke {
        final ArrayList<Float> points = new ArrayList<>();
        final float radius;

        Stroke(float radius) {
            this.radius = radius;
        }
    }

    private final Paint imagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint erasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArrayList<Stroke> strokes = new ArrayList<>();

    private Bitmap original;
    private Bitmap frost;
    private Bitmap scratched;
    private Bitmap baseline;
    private Canvas scratchCanvas;
    private Stroke activeStroke;
    private float brushDp = 38;
    private int density = 100;
    private Runnable changeListener;

    EditorState() {
        erasePaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
    }

    void setImage(Bitmap photo, Bitmap frozen) {
        Bitmap editable = frozen.copy(Bitmap.Config.ARGB_8888, true);
        if (editable == null) {
            throw new IllegalStateException("Could not allocate scratch layer");
        }
        release();
        original = photo;
        frost = frozen;
        scratched = editable;
        scratchCanvas = new Canvas(scratched);
        strokes.clear();
        changed();
    }

    void setChangeListener(Runnable listener) {
        changeListener = listener;
    }

    boolean hasImage() {
        return original != null;
    }

    boolean canUndo() {
        return !strokes.isEmpty() || activeStroke != null;
    }

    int getWidth() {
        return original == null ? 0 : original.getWidth();
    }

    int getHeight() {
        return original == null ? 0 : original.getHeight();
    }

    int getBrush() {
        return Math.round(brushDp);
    }

    int getDensity() {
        return density;
    }

    void setBrush(float dp) {
        brushDp = dp;
        changed();
    }

    void setFrostDensity(int percent) {
        density = Math.max(0, Math.min(100, percent));
        changed();
    }

    void reset() {
        if (frost == null) {
            return;
        }
        activeStroke = null;
        strokes.clear();
        if (baseline != null) {
            baseline.recycle();
            baseline = null;
        }
        rebuild();
    }

    void undo() {
        endStroke();
        if (!strokes.isEmpty()) {
            strokes.remove(strokes.size() - 1);
            rebuild();
        }
    }

    private void rebuild() {
        scratched.eraseColor(Color.TRANSPARENT);
        scratchCanvas.drawBitmap(baseline != null ? baseline : frost, 0, 0, imagePaint);
        for (Stroke stroke : strokes) {
            paintStroke(scratchCanvas, stroke);
        }
        changed();
    }

    private void changed() {
        if (changeListener != null) {
            changeListener.run();
        }
    }

    void draw(Canvas canvas, android.graphics.RectF rect) {
        if (original == null || rect.isEmpty()) {
            return;
        }
        imagePaint.setAlpha(255);
        canvas.drawBitmap(original, null, rect, imagePaint);
        imagePaint.setAlpha(Math.round(density * 2.55f));
        canvas.drawBitmap(scratched, null, rect, imagePaint);
        imagePaint.setAlpha(255);
    }

    void beginStroke(float x, float y, float radius) {
        endStroke();
        activeStroke = new Stroke(radius);
        addPoint(x, y);
    }

    void addPoint(float imageX, float imageY) {
        if (activeStroke == null) {
            return;
        }
        float x = Math.max(0, Math.min(original.getWidth(), imageX));
        float y = Math.max(0, Math.min(original.getHeight(), imageY));
        ArrayList<Float> points = activeStroke.points;
        int size = points.size();
        if (size == 0) {
            stamp(scratchCanvas, x, y, activeStroke.radius);
        } else {
            float oldX = points.get(size - 2);
            float oldY = points.get(size - 1);
            if (Math.hypot(x - oldX, y - oldY) < Math.max(1, activeStroke.radius * .06f)) {
                return;
            }
            segment(scratchCanvas, oldX, oldY, x, y, activeStroke.radius);
        }
        points.add(x);
        points.add(y);
    }

    void endStroke() {
        if (activeStroke == null) {
            return;
        }
        strokes.add(activeStroke);
        activeStroke = null;
        if (strokes.size() > UNDO_LIMIT) {
            if (baseline == null) {
                baseline = frost.copy(Bitmap.Config.ARGB_8888, true);
            }
            paintStroke(new Canvas(baseline), strokes.remove(0));
        }
        changed();
    }

    private void paintStroke(Canvas canvas, Stroke stroke) {
        ArrayList<Float> points = stroke.points;
        if (points.size() < 2) {
            return;
        }
        stamp(canvas, points.get(0), points.get(1), stroke.radius);
        for (int i = 2; i < points.size(); i += 2) {
            segment(canvas, points.get(i - 2), points.get(i - 1),
                    points.get(i), points.get(i + 1), stroke.radius);
        }
    }

    private void segment(Canvas canvas, float x1, float y1, float x2, float y2, float radius) {
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(x2 - x1, y2 - y1)
                / Math.max(1, radius * .22f)));
        for (int i = 1; i <= steps; i++) {
            float fraction = (float) i / steps;
            stamp(canvas, x1 + (x2 - x1) * fraction, y1 + (y2 - y1) * fraction, radius);
        }
    }

    private void stamp(Canvas canvas, float x, float y, float radius) {
        erasePaint.setShader(new RadialGradient(x, y, Math.max(1, radius),
                new int[]{Color.WHITE, Color.WHITE, 0x00FFFFFF},
                new float[]{0, .72f, 1}, Shader.TileMode.CLAMP));
        canvas.drawCircle(x, y, radius, erasePaint);
        erasePaint.setShader(null);
    }

    Bitmap export() {
        if (original == null) {
            return null;
        }
        endStroke();
        Bitmap result = Bitmap.createBitmap(original.getWidth(), original.getHeight(),
                Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        canvas.drawColor(Color.WHITE);
        canvas.drawBitmap(original, 0, 0, paint);
        paint.setAlpha(Math.round(density * 2.55f));
        canvas.drawBitmap(scratched, 0, 0, paint);
        return result;
    }

    void release() {
        activeStroke = null;
        strokes.clear();
        scratchCanvas = null;
        if (original != null) {
            original.recycle();
            original = null;
        }
        if (frost != null) {
            frost.recycle();
            frost = null;
        }
        if (scratched != null) {
            scratched.recycle();
            scratched = null;
        }
        if (baseline != null) {
            baseline.recycle();
            baseline = null;
        }
    }
}
