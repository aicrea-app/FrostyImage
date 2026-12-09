package com.example.frostyimage;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Maps view coordinates to image coordinates; owns no editing bitmaps. */
final class FrostView extends View {
    private final EditorState editor;
    private final RectF imageRect = new RectF();
    private boolean drawingEnabled;

    FrostView(Context context, EditorState editor) {
        super(context);
        this.editor = editor;
        setContentDescription("Frosted image. Draw with your finger to reveal the photo.");
        setFocusable(true);
    }

    void setDrawingEnabled(boolean enabled) {
        drawingEnabled = enabled;
        if (!enabled) {
            editor.endStroke();
        }
    }

    void refresh() {
        updateRect();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        updateRect();
    }

    private void updateRect() {
        imageRect.setEmpty();
        if (!editor.hasImage() || getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        float scale = Math.min((float) getWidth() / editor.getWidth(),
                (float) getHeight() / editor.getHeight());
        float width = editor.getWidth() * scale;
        float height = editor.getHeight() * scale;
        float left = (getWidth() - width) / 2;
        float top = (getHeight() - height) / 2;
        imageRect.set(left, top, left + width, top + height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        editor.draw(canvas, imageRect);
    }

    private float imageX(float x) {
        return (x - imageRect.left) * editor.getWidth() / imageRect.width();
    }

    private float imageY(float y) {
        return (y - imageRect.top) * editor.getHeight() / imageRect.height();
    }

    private void addPoint(float x, float y) {
        editor.addPoint(imageX(x), imageY(y));
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!drawingEnabled || !editor.hasImage() || imageRect.isEmpty()) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!imageRect.contains(event.getX(), event.getY())) {
                    return false;
                }
                getParent().requestDisallowInterceptTouchEvent(true);
                float pixels = editor.getBrush() * getResources().getDisplayMetrics().density;
                editor.beginStroke(imageX(event.getX()), imageY(event.getY()),
                        pixels * editor.getWidth() / imageRect.width() / 2);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < event.getHistorySize(); i++) {
                    addPoint(event.getHistoricalX(i), event.getHistoricalY(i));
                }
                addPoint(event.getX(), event.getY());
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                editor.endStroke();
                return true;
            case MotionEvent.ACTION_UP:
                addPoint(event.getX(), event.getY());
                editor.endStroke();
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                editor.endStroke();
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
}
