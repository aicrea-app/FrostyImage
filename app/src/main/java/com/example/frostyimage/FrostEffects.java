package com.example.frostyimage;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.Random;

final class FrostEffects {
    private FrostEffects() {
    }

    static Bitmap createFrost(Bitmap original) {
        int width = original.getWidth();
        int height = original.getHeight();

        // Heavily scatter the light passing through the ice. At maximum
        // density the underlying photo should be almost completely hidden.
        Bitmap tiny = Bitmap.createScaledBitmap(original,
                Math.max(1, width / 100), Math.max(1, height / 100), true);
        Bitmap blurred = Bitmap.createScaledBitmap(tiny, width, height, true);
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        canvas.drawColor(0xffb6cbd7);
        canvas.drawBitmap(blurred, 0, 0, paint);
        canvas.drawColor(0xf2b0c6d4);
        if (tiny != original && tiny != blurred) {
            tiny.recycle();
        }
        if (blurred != original) {
            blurred.recycle();
        }

        // Work in normalized coordinates so the crystals retain their
        // proportions when the photo resolution changes.
        float scale = Math.max(.12f, Math.min(width, height) / 1000f);
        canvas.save();
        canvas.scale(scale, scale);
        float w = width / scale;
        float h = height / scale;
        float shortSide = Math.min(w, h);
        Random random = new Random(1201);

        // Uneven translucent deposits produce cloudy, overlapping patches.
        for (int i = 0; i < 110; i++) {
            float x = random.nextFloat() * w;
            float y = random.nextFloat() * h;
            float radius = Math.max(1, shortSide * (.035f + random.nextFloat() * .20f));
            int color = random.nextBoolean() ? 0x75f5fbff : 0x3964879e;
            paint.setShader(new RadialGradient(x, y, radius, color,
                    color & 0x00ffffff, Shader.TileMode.CLAMP));
            canvas.drawCircle(x, y, radius, paint);
        }
        paint.setShader(null);

        // A thin granular ice layer fills the spaces between large crystals.
        int grains = Math.min(160000, (int) (w * h / 9));
        for (int i = 0; i < grains; i++) {
            float x = random.nextFloat() * w;
            float y = random.nextFloat() * h;
            float radius = .4f + random.nextFloat() * 1.7f;
            paint.setColor(random.nextBoolean() ? 0x68ffffff : 0x31617f95);
            canvas.drawCircle(x, y, radius, paint);
        }

        // Large fern-shaped ice formations grow inwards from the window rim.
        // Each has a bent spine, branching needles and smaller side branches.
        for (int i = 0; i < 92; i++) {
            int edge = i % 4;
            float x;
            float y;
            float angle;
            switch (edge) {
                case 0:
                    x = random.nextFloat() * w;
                    y = random.nextFloat() * shortSide * .045f;
                    angle = (float) (Math.PI / 2);
                    break;
                case 1:
                    x = w - random.nextFloat() * shortSide * .045f;
                    y = random.nextFloat() * h;
                    angle = (float) Math.PI;
                    break;
                case 2:
                    x = random.nextFloat() * w;
                    y = h - random.nextFloat() * shortSide * .045f;
                    angle = (float) (-Math.PI / 2);
                    break;
                default:
                    x = random.nextFloat() * shortSide * .045f;
                    y = random.nextFloat() * h;
                    angle = 0;
                    break;
            }
            angle += (random.nextFloat() - .5f) * 1.45f;
            float length = shortSide * (.12f + random.nextFloat() * .35f);
            growCrystal(canvas, paint, random, x, y, angle, length, 2);
        }

        // Smaller overlapping crystal colonies extend across the central pane.
        int colonies = Math.min(330, Math.max(100, (int) (w * h / 8500)));
        for (int i = 0; i < colonies; i++) {
            float x = random.nextFloat() * w;
            float y = random.nextFloat() * h;
            float length = shortSide * (.025f + random.nextFloat() * .095f);
            float angle = random.nextFloat() * (float) (2 * Math.PI);
            int arms = 3 + random.nextInt(4);
            for (int arm = 0; arm < arms; arm++) {
                float direction = angle + arm * (float) (2 * Math.PI / arms);
                direction += (random.nextFloat() - .5f) * .38f;
                growCrystal(canvas, paint, random, x, y, direction,
                        length * (.60f + random.nextFloat() * .75f), 1);
            }
        }

        // Tiny needles and bright facets provide sharp crystalline sparkle.
        for (int i = 0; i < 8500; i++) {
            float x = random.nextFloat() * w;
            float y = random.nextFloat() * h;
            float angle = random.nextFloat() * (float) (2 * Math.PI);
            float length = 1.3f + random.nextFloat() * 7;
            paint.setColor(random.nextBoolean() ? 0x96ffffff : 0x3556758a);
            paint.setStrokeWidth(.55f + random.nextFloat() * .6f);
            canvas.drawLine(x, y, x + (float) Math.cos(angle) * length,
                    y + (float) Math.sin(angle) * length, paint);
        }

        // A final light dusting thickens the frost close to the glass edges.
        paint.setShader(new RadialGradient(w * .5f, h * .5f,
                Math.max(w, h) * .66f,
                new int[]{0x00ffffff, 0x05ffffff, 0x48f5fbff},
                new float[]{0f, .58f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        canvas.restore();
        return result;
    }

    /**
     * Draw an irregular ice dendrite. Side branches shorten towards the
     * growing tip; recursive branches create the characteristic fern shape.
     */
    private static void growCrystal(Canvas canvas, Paint paint, Random random,
                                    float x, float y, float angle,
                                    float length, int depth) {
        if (length < 3) {
            return;
        }
        int steps = depth == 2 ? 15 : depth == 1 ? 9 : 5;
        float step = length / steps;
        float bend = (random.nextFloat() - .5f) * .65f;
        float branchAngle = .65f + random.nextFloat() * .45f;
        float thickness = depth == 2 ? 2.6f : depth == 1 ? 1.35f : .65f;
        for (int i = 0; i < steps; i++) {
            float progress = (float) i / steps;
            float direction = angle + bend * progress
                    + (random.nextFloat() - .5f) * .12f;
            float nx = x + (float) Math.cos(direction) * step;
            float ny = y + (float) Math.sin(direction) * step;
            float stroke = thickness * (1f - .65f * progress);
            crystalLine(canvas, paint, x, y, nx, ny, stroke);
            if (depth > 0 && i >= 1 && i < steps - 1) {
                // Stagger the branches and vary their length rather than
                // producing a regular six-point snowflake symbol.
                for (int side = -1; side <= 1; side += 2) {
                    if (random.nextFloat() < .13f) {
                        continue;
                    }
                    float branchLength = length * (depth == 2 ? .30f : .25f)
                            * (1f - .82f * progress)
                            * (.65f + random.nextFloat() * .60f);
                    float sideAngle = direction + side * branchAngle
                            + (random.nextFloat() - .5f) * .23f;
                    float offset = side == 1 ? .30f : 0f;
                    growCrystal(canvas, paint, random,
                            x + (nx - x) * offset, y + (ny - y) * offset,
                            sideAngle, branchLength, depth - 1);
                }
            }
            x = nx;
            y = ny;
        }
    }

    private static void crystalLine(Canvas canvas, Paint paint,
                                    float x, float y, float nx, float ny, float width) {
        paint.setStrokeCap(Paint.Cap.ROUND);
        // A cool shadow next to the white ridge suggests raised ice.
        paint.setColor(0x41617d95);
        paint.setStrokeWidth(width + 1.2f);
        canvas.drawLine(x + .65f, y + .8f, nx + .65f, ny + .8f, paint);
        paint.setColor(0xc9f5fcff);
        paint.setStrokeWidth(Math.max(.45f, width));
        canvas.drawLine(x, y, nx, ny, paint);
    }

    // A local illustration means the first launch is interactive without permissions.
    static Bitmap demo() {
        int width = 1000;
        int height = 1250;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0, 0, 0, height,
                new int[]{0xff192f52, 0xffad718e, 0xffffc69b, 0xff577c93},
                new float[]{0f, .36f, .60f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);
        paint.setShader(null);
        paint.setColor(0xffffdfad);
        canvas.drawCircle(725, 350, 112, paint);

        mountain(canvas, paint, 0xff63718e, new float[]{0, 650, 210, 360, 360, 570,
                510, 400, 730, 640, 1000, 450}, height);
        mountain(canvas, paint, 0xff374f69, new float[]{0, 790, 180, 510, 365, 745,
                600, 490, 840, 760, 1000, 600}, height);
        mountain(canvas, paint, 0xff183b4b, new float[]{0, 925, 150, 820, 390, 900,
                650, 790, 1000, 860}, height);

        paint.setShader(new LinearGradient(0, 875, 0, height,
                0xff7ea8a8, 0xff244b60, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 900, width, height, paint);
        paint.setShader(null);
        Random random = new Random(42);
        for (int i = 0; i < 180; i++) {
            float y = 907 + random.nextFloat() * 343;
            float x = random.nextFloat() * width;
            paint.setColor(i % 3 == 0 ? 0x55FFD5A3 : 0x2753D3DD);
            paint.setStrokeWidth(2 + random.nextFloat() * 5);
            canvas.drawLine(x, y, Math.min(width, x + 20 + random.nextFloat() * 170), y, paint);
        }
        for (int i = 0; i < 29; i++) {
            float x = i < 15 ? random.nextFloat() * 220 : 800 + random.nextFloat() * 200;
            float base = 910 + random.nextFloat() * 345;
            float size = 80 + random.nextFloat() * 255;
            tree(canvas, paint, x, base, size, i % 2 == 0 ? 0xff17383e : 0xff24534e);
        }
        return bitmap;
    }

    private static void mountain(Canvas canvas, Paint paint, int color, float[] points, int height) {
        Path path = new Path();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        path.lineTo(points[points.length - 2], height);
        path.lineTo(points[0], height);
        path.close();
        paint.setColor(color);
        canvas.drawPath(path, paint);
    }

    private static void tree(Canvas canvas, Paint paint, float x, float base, float size, int color) {
        paint.setColor(0xff263a3e);
        canvas.drawRect(x - size * .025f, base - size * .4f, x + size * .025f, base, paint);
        paint.setColor(color);
        for (int i = 0; i < 4; i++) {
            float top = base - size + i * size * .19f;
            float half = size * (.12f + i * .035f);
            Path path = new Path();
            path.moveTo(x, top);
            path.lineTo(x - half, top + size * .43f);
            path.lineTo(x + half, top + size * .43f);
            path.close();
            canvas.drawPath(path, paint);
        }
    }
}
