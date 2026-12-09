package com.example.frostyimage;

import android.content.ClipData;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.lifecycle.ViewModelProvider;

import java.io.File;

public final class MainActivity extends ComponentActivity {
    private static final int PICK_PHOTO = 1;
    private static final int CAPTURE_PHOTO = 2;

    private int PAPER, PANEL, LINE, INK, MUTED, ICE, onAccent, previewColor;
    private EditorViewModel model;
    private boolean resumed;
    private LinearLayout root;
    private LinearLayout editorLayout;
    private LinearLayout controls;
    private FrameLayout preview;
    private ScrollView controlsScroll;
    private FrostView frostView;
    private TextView status, undoButton, resetButton, saveButton, shareButton;
    private TextView photoButton, cameraButton;

    @Override
    public void onCreate(Bundle saved) {
        super.onCreate(saved);
        model = new ViewModelProvider(this).get(EditorViewModel.class);
        boolean dark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        PAPER = dark ? 0xff101c2c : 0xffedf4f8;
        PANEL = dark ? 0xff1a2b3e : 0xffffffff;
        LINE = dark ? 0xff31465b : 0xffc9dce8;
        INK = dark ? 0xfff0f8ff : 0xff183347;
        MUTED = dark ? 0xffadc0d4 : 0xff506b7f;
        ICE = dark ? 0xffa7e2f3 : 0xff216b89;
        onAccent = dark ? 0xff101c2c : Color.WHITE;
        previewColor = dark ? 0xff0b1521 : 0xffdbe8ef;
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarContrastEnforced(false);

        root = column();
        root.setBackgroundColor(PAPER);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            view.setPadding(safe.left + dp(16), safe.top + dp(10), safe.right + dp(16), safe.bottom + dp(12));
            return insets;
        });

        LinearLayout header = row();
        LinearLayout brand = column();
        TextView title = text("FrostyImage", 27, INK, true);
        brand.addView(title);
        TextView tagline = text("SCRATCH AWAY THE FROST", 10, ICE, true);
        tagline.setLetterSpacing(.12f);
        brand.addView(tagline);
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView mark = text("❄", 34, ICE, false);
        header.addView(mark);
        root.addView(header);
        gap(root, 13);

        LinearLayout actions = row();
        photoButton = chip("Choose photo", false, this::pickPhoto);
        cameraButton = chip("Take photo", false, this::capturePhoto);
        addEqual(actions, photoButton, false);
        addEqual(actions, cameraButton, true);
        root.addView(actions);
        gap(root, 12);

        editorLayout = new LinearLayout(this);
        root.addView(editorLayout, new LinearLayout.LayoutParams(-1, 0, 1));

        preview = new FrameLayout(this);
        preview.setBackground(shape(previewColor, 18, LINE));
        preview.setClipToOutline(true);
        frostView = new FrostView(this, model.editor);
        preview.addView(frostView, new FrameLayout.LayoutParams(-1, -1));
        editorLayout.addView(preview);

        controlsScroll = new ScrollView(this);
        controlsScroll.setVerticalScrollBarEnabled(false);
        controls = column();
        controls.setPadding(dp(12), dp(10), dp(12), dp(10));
        controls.setBackground(shape(PANEL, 17, LINE));
        controlsScroll.addView(controls);
        editorLayout.addView(controlsScroll);

        status = text(model.getStatus(), 12, MUTED, false);
        controls.addView(status);
        gap(controls, 7);
        addSlider("Brush", 10, 100, model.editor.getBrush(), " dp", model.editor::setBrush);
        addSlider("Frost", 25, 100, model.editor.getDensity(), "%", model.editor::setFrostDensity);

        LinearLayout edit = row();
        undoButton = chip("Undo", false, model.editor::undo);
        resetButton = chip("Restore frost", false, model.editor::reset);
        addEqual(edit, undoButton, false);
        addEqual(edit, resetButton, true);
        controls.addView(edit);
        gap(controls, 8);

        LinearLayout output = row();
        saveButton = chip("Save image", true, () -> model.export(false));
        shareButton = chip("Share", false, () -> model.export(true));
        addEqual(output, saveButton, false);
        addEqual(output, shareButton, true);
        controls.addView(output);

        setContentView(root);
        updateOrientation();
        WindowInsetsController bars = getWindow().getInsetsController();
        if (bars != null) {
            int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            bars.setSystemBarsAppearance(dark ? 0 : mask, mask);
        }
        root.requestApplyInsets();
        model.changes().observe(this, revision -> refreshEditor());
        refreshEditor();
        model.initialize();
    }

    private void updateOrientation() {
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        editorLayout.setOrientation(landscape ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        LinearLayout.LayoutParams pictureParams = landscape
                ? new LinearLayout.LayoutParams(0, -1, 1)
                : new LinearLayout.LayoutParams(-1, 0, 1);
        preview.setLayoutParams(pictureParams);
        LinearLayout.LayoutParams controlParams = landscape
                ? new LinearLayout.LayoutParams(dp(285), -1)
                : new LinearLayout.LayoutParams(-1, -2);
        if (landscape) {
            controlParams.setMarginStart(dp(12));
        } else {
            controlParams.topMargin = dp(12);
        }
        controlsScroll.setLayoutParams(controlParams);
    }

    private void refreshEditor() {
        status.setText(model.getStatus());
        frostView.refresh();
        updateButtons();
        deliverShare();
    }

    private void deliverShare() {
        if (resumed) {
            Uri uri = model.takePendingShare();
            if (uri != null) {
                shareImage(uri);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        deliverShare();
    }

    @Override
    protected void onPause() {
        resumed = false;
        model.editor.endStroke();
        super.onPause();
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private void gap(LinearLayout parent, int size) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(size)));
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        view.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return view;
    }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        if (stroke != 0) {
            shape.setStroke(dp(1), stroke);
        }
        return shape;
    }

    private TextView chip(String label, boolean primary, Runnable action) {
        TextView view = text(label, 14, primary ? onAccent : ICE, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(12), dp(10), dp(12), dp(10));
        view.setMinHeight(dp(44));
        view.setBackground(new RippleDrawable(ColorStateList.valueOf((ICE & 0x00ffffff) | 0x33000000),
                shape(primary ? ICE : PANEL, 22, primary ? 0 : LINE), null));
        view.setOnClickListener(v -> action.run());
        view.setFocusable(true);
        return view;
    }

    private void addEqual(LinearLayout parent, View view, boolean margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        if (margin) {
            params.setMarginStart(dp(8));
        }
        parent.addView(view, params);
    }

    private interface SliderListener {
        void changed(int value);
    }

    private void addSlider(String label, int min, int max, int start,
                           String suffix, SliderListener listener) {
        LinearLayout line = row();
        TextView caption = text(label, 13, INK, true);
        line.addView(caption, new LinearLayout.LayoutParams(dp(52), -2));
        SeekBar slider = new SeekBar(this);
        slider.setMin(min);
        slider.setMax(max);
        slider.setProgress(start);
        slider.setContentDescription(label);
        slider.setProgressTintList(ColorStateList.valueOf(ICE));
        slider.setThumbTintList(ColorStateList.valueOf(ICE));
        slider.setProgressBackgroundTintList(ColorStateList.valueOf(LINE));
        line.addView(slider, new LinearLayout.LayoutParams(0, dp(38), 1));
        TextView value = text(start + suffix, 12, MUTED, false);
        value.setGravity(Gravity.END);
        line.addView(value, new LinearLayout.LayoutParams(dp(54), -2));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                value.setText(progress + suffix);
                listener.changed(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
        controls.addView(line);
    }

    private void updateButtons() {
        boolean busy = model.isBusy();
        boolean ready = !busy && model.editor.hasImage();
        setEnabled(photoButton, !busy);
        setEnabled(cameraButton, !busy);
        setEnabled(undoButton, ready && model.editor.canUndo());
        setEnabled(resetButton, ready);
        setEnabled(saveButton, ready);
        setEnabled(shareButton, ready);
        frostView.setDrawingEnabled(ready);
    }

    private void setEnabled(TextView view, boolean enabled) {
        if (view != null) {
            view.setEnabled(enabled);
            view.setAlpha(enabled ? 1 : .4f);
        }
    }

    private void pickPhoto() {
        if (model.isBusy()) {
            return;
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, PICK_PHOTO);
        } catch (RuntimeException error) {
            toast("No photo picker is available.");
        }
    }

    private Uri captureUri() {
        return Uri.parse("content://" + getPackageName() + ".capture/photo.jpg");
    }

    private void capturePhoto() {
        if (model.isBusy()) {
            return;
        }
        File file = new File(getCacheDir(), CaptureProvider.FILE_NAME);
        if (file.exists() && !file.delete()) {
            toast("Could not prepare the camera file.");
            return;
        }
        Uri uri = captureUri();
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        intent.putExtra(MediaStore.EXTRA_OUTPUT, uri);
        intent.setClipData(ClipData.newRawUri("Camera output", uri));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        try {
            startActivityForResult(intent, CAPTURE_PHOTO);
        } catch (RuntimeException error) {
            toast("No camera app is available.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == CAPTURE_PHOTO) {
            Uri uri = captureUri();
            revokeUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            if (result == RESULT_OK) {
                model.loadImage(uri);
            }
        } else if (request == PICK_PHOTO && result == RESULT_OK && data != null && data.getData() != null) {
            model.loadImage(data.getData());
        }
    }

    private void shareImage(Uri uri) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("image/jpeg");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.setClipData(ClipData.newRawUri("FrostyImage", uri));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(intent, "Share your frosted image"));
        } catch (RuntimeException error) {
            toast("Image saved, but sharing is unavailable.");
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

}
