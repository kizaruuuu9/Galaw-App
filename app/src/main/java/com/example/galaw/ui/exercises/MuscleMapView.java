package com.example.galaw.ui.exercises;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.example.galaw.R;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Renders anterior (front) and posterior (back) anatomical muscle silhouettes,
 * highlighting primary target muscles in crimson red and secondary muscles in dark red.
 */
public class MuscleMapView extends View {

    private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint baseFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint primaryFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint secondaryFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Set<String> primaryMuscles = new HashSet<>();
    private final Set<String> secondaryMuscles = new HashSet<>();
    private final RectF tempRect = new RectF();
    private final Path tempPath = new Path();

    public MuscleMapView(Context context) {
        super(context);
        init(context);
    }

    public MuscleMapView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public MuscleMapView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        outlinePaint.setStyle(Paint.Style.STROKE);
        outlinePaint.setStrokeWidth(2.4f);
        outlinePaint.setColor(ContextCompat.getColor(context, R.color.text_muted));

        baseFillPaint.setStyle(Paint.Style.FILL);
        baseFillPaint.setColor(ContextCompat.getColor(context, R.color.surface_elevated));

        primaryFillPaint.setStyle(Paint.Style.FILL);
        primaryFillPaint.setColor(ContextCompat.getColor(context, R.color.red_highlight));

        secondaryFillPaint.setStyle(Paint.Style.FILL);
        secondaryFillPaint.setColor(ContextCompat.getColor(context, R.color.red_secondary_muscle));

        labelPaint.setColor(ContextCompat.getColor(context, R.color.text_muted));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(26f);
    }

    public void setMuscles(@Nullable List<String> primary, @Nullable List<String> secondary) {
        primaryMuscles.clear();
        secondaryMuscles.clear();
        if (primary != null) {
            for (String m : primary) {
                primaryMuscles.add(normalize(m));
            }
        }
        if (secondary != null) {
            for (String m : secondary) {
                secondaryMuscles.add(normalize(m));
            }
        }
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        float figureScale = Math.min((w * 0.45f) / 200f, (h - 24f) / 360f);
        float frontCx = w * 0.27f;
        float backCx = w * 0.73f;
        float topY = (h - 340f * figureScale) / 2f;

        drawAnterior(canvas, frontCx, topY, figureScale);
        drawPosterior(canvas, backCx, topY, figureScale);
    }

    private void drawAnterior(Canvas canvas, float cx, float topY, float s) {
        // Head & Neck
        drawOval(canvas, cx, topY + 22 * s, 18 * s, 22 * s, baseFillPaint);
        drawRoundRect(canvas, cx - 9 * s, topY + 42 * s, cx + 9 * s, topY + 58 * s, 4 * s, baseFillPaint);

        // Traps (front upper)
        Paint trapPaint = paintFor("traps");
        drawPolygon(canvas, trapPaint,
                cx - 9 * s, topY + 50 * s,
                cx - 32 * s, topY + 60 * s,
                cx - 10 * s, topY + 62 * s);
        drawPolygon(canvas, trapPaint,
                cx + 9 * s, topY + 50 * s,
                cx + 32 * s, topY + 60 * s,
                cx + 10 * s, topY + 62 * s);

        // Chest (left & right pectorals)
        Paint chestPaint = paintFor("chest");
        drawRoundRect(canvas, cx - 34 * s, topY + 62 * s, cx - 2 * s, topY + 96 * s, 8 * s, chestPaint);
        drawRoundRect(canvas, cx + 2 * s, topY + 62 * s, cx + 34 * s, topY + 96 * s, 8 * s, chestPaint);

        // Shoulders / Anterior & Lateral Delts
        Paint deltPaint = paintForAny("anterior_delts", "lateral_delts", "shoulders");
        drawOval(canvas, cx - 44 * s, topY + 74 * s, 13 * s, 16 * s, deltPaint);
        drawOval(canvas, cx + 44 * s, topY + 74 * s, 13 * s, 16 * s, deltPaint);

        // Biceps
        Paint bicepsPaint = paintFor("biceps");
        drawRoundRect(canvas, cx - 56 * s, topY + 90 * s, cx - 38 * s, topY + 132 * s, 8 * s, bicepsPaint);
        drawRoundRect(canvas, cx + 38 * s, topY + 90 * s, cx + 56 * s, topY + 132 * s, 8 * s, bicepsPaint);

        // Forearms & Hands
        Paint forearmPaint = paintFor("forearms");
        drawRoundRect(canvas, cx - 64 * s, topY + 134 * s, cx - 44 * s, topY + 180 * s, 7 * s, forearmPaint);
        drawRoundRect(canvas, cx + 44 * s, topY + 134 * s, cx + 64 * s, topY + 180 * s, 7 * s, forearmPaint);
        drawOval(canvas, cx - 57 * s, topY + 192 * s, 8 * s, 12 * s, baseFillPaint);
        drawOval(canvas, cx + 57 * s, topY + 192 * s, 8 * s, 12 * s, baseFillPaint);

        // Abs (6-pack blocks) & Obliques
        Paint absPaint = paintFor("abs");
        Paint obliquesPaint = paintForAny("obliques", "abs");
        for (int row = 0; row < 3; row++) {
            float y1 = topY + (100 + row * 19) * s;
            float y2 = y1 + 16 * s;
            drawRoundRect(canvas, cx - 17 * s, y1, cx - 2 * s, y2, 4 * s, absPaint);
            drawRoundRect(canvas, cx + 2 * s, y1, cx + 17 * s, y2, 4 * s, absPaint);
        }
        drawRoundRect(canvas, cx - 32 * s, topY + 102 * s, cx - 19 * s, topY + 154 * s, 5 * s, obliquesPaint);
        drawRoundRect(canvas, cx + 19 * s, topY + 102 * s, cx + 32 * s, topY + 154 * s, 5 * s, obliquesPaint);

        // Pelvis
        drawRoundRect(canvas, cx - 30 * s, topY + 158 * s, cx + 30 * s, topY + 182 * s, 8 * s, baseFillPaint);

        // Quads
        Paint quadsPaint = paintFor("quads");
        drawRoundRect(canvas, cx - 34 * s, topY + 184 * s, cx - 6 * s, topY + 262 * s, 12 * s, quadsPaint);
        drawRoundRect(canvas, cx + 6 * s, topY + 184 * s, cx + 34 * s, topY + 262 * s, 12 * s, quadsPaint);

        // Knees & Calves & Feet
        drawOval(canvas, cx - 20 * s, topY + 268 * s, 10 * s, 9 * s, baseFillPaint);
        drawOval(canvas, cx + 20 * s, topY + 268 * s, 10 * s, 9 * s, baseFillPaint);

        Paint calvesPaint = paintFor("calves");
        drawRoundRect(canvas, cx - 30 * s, topY + 278 * s, cx - 10 * s, topY + 332 * s, 9 * s, calvesPaint);
        drawRoundRect(canvas, cx + 10 * s, topY + 278 * s, cx + 30 * s, topY + 332 * s, 9 * s, calvesPaint);
        drawOval(canvas, cx - 21 * s, topY + 340 * s, 11 * s, 7 * s, baseFillPaint);
        drawOval(canvas, cx + 21 * s, topY + 340 * s, 11 * s, 7 * s, baseFillPaint);
    }

    private void drawPosterior(Canvas canvas, float cx, float topY, float s) {
        // Head & Neck
        drawOval(canvas, cx, topY + 22 * s, 18 * s, 22 * s, baseFillPaint);
        drawRoundRect(canvas, cx - 9 * s, topY + 42 * s, cx + 9 * s, topY + 58 * s, 4 * s, baseFillPaint);

        // Traps / Upper Back
        Paint trapsPaint = paintFor("traps");
        drawPolygon(canvas, trapsPaint,
                cx, topY + 52 * s,
                cx - 32 * s, topY + 66 * s,
                cx, topY + 92 * s,
                cx + 32 * s, topY + 66 * s);

        // Rear Delts
        Paint rearDeltPaint = paintForAny("rear_delts", "lateral_delts", "shoulders");
        drawOval(canvas, cx - 44 * s, topY + 74 * s, 13 * s, 16 * s, rearDeltPaint);
        drawOval(canvas, cx + 44 * s, topY + 74 * s, 13 * s, 16 * s, rearDeltPaint);

        // Lats & Middle Back
        Paint latsPaint = paintForAny("lats", "middle_back");
        drawPolygon(canvas, latsPaint,
                cx - 34 * s, topY + 76 * s,
                cx - 4 * s, topY + 90 * s,
                cx - 10 * s, topY + 132 * s,
                cx - 28 * s, topY + 124 * s);
        drawPolygon(canvas, latsPaint,
                cx + 34 * s, topY + 76 * s,
                cx + 4 * s, topY + 90 * s,
                cx + 10 * s, topY + 132 * s,
                cx + 28 * s, topY + 124 * s);

        // Lower Back
        Paint lowerBackPaint = paintFor("lower_back");
        drawRoundRect(canvas, cx - 18 * s, topY + 126 * s, cx + 18 * s, topY + 154 * s, 6 * s, lowerBackPaint);

        // Triceps
        Paint tricepsPaint = paintFor("triceps");
        drawRoundRect(canvas, cx - 56 * s, topY + 90 * s, cx - 38 * s, topY + 132 * s, 8 * s, tricepsPaint);
        drawRoundRect(canvas, cx + 38 * s, topY + 90 * s, cx + 56 * s, topY + 132 * s, 8 * s, tricepsPaint);

        // Forearms & Hands
        Paint forearmPaint = paintFor("forearms");
        drawRoundRect(canvas, cx - 64 * s, topY + 134 * s, cx - 44 * s, topY + 180 * s, 7 * s, forearmPaint);
        drawRoundRect(canvas, cx + 44 * s, topY + 134 * s, cx + 64 * s, topY + 180 * s, 7 * s, forearmPaint);
        drawOval(canvas, cx - 57 * s, topY + 192 * s, 8 * s, 12 * s, baseFillPaint);
        drawOval(canvas, cx + 57 * s, topY + 192 * s, 8 * s, 12 * s, baseFillPaint);

        // Glutes
        Paint glutesPaint = paintFor("glutes");
        drawOval(canvas, cx - 16 * s, topY + 172 * s, 16 * s, 18 * s, glutesPaint);
        drawOval(canvas, cx + 16 * s, topY + 172 * s, 16 * s, 18 * s, glutesPaint);

        // Hamstrings
        Paint hamsPaint = paintFor("hamstrings");
        drawRoundRect(canvas, cx - 34 * s, topY + 192 * s, cx - 6 * s, topY + 262 * s, 12 * s, hamsPaint);
        drawRoundRect(canvas, cx + 6 * s, topY + 192 * s, cx + 34 * s, topY + 262 * s, 12 * s, hamsPaint);

        // Calves & Feet
        Paint calvesPaint = paintFor("calves");
        drawRoundRect(canvas, cx - 30 * s, topY + 276 * s, cx - 10 * s, topY + 332 * s, 10 * s, calvesPaint);
        drawRoundRect(canvas, cx + 10 * s, topY + 276 * s, cx + 30 * s, topY + 332 * s, 10 * s, calvesPaint);
        drawOval(canvas, cx - 21 * s, topY + 340 * s, 10 * s, 7 * s, baseFillPaint);
        drawOval(canvas, cx + 21 * s, topY + 340 * s, 10 * s, 7 * s, baseFillPaint);
    }

    private Paint paintFor(String key) {
        if (primaryMuscles.contains(key)) {
            return primaryFillPaint;
        }
        if (secondaryMuscles.contains(key)) {
            return secondaryFillPaint;
        }
        return baseFillPaint;
    }

    private Paint paintForAny(String... keys) {
        for (String key : keys) {
            if (primaryMuscles.contains(key)) {
                return primaryFillPaint;
            }
        }
        for (String key : keys) {
            if (secondaryMuscles.contains(key)) {
                return secondaryFillPaint;
            }
        }
        return baseFillPaint;
    }

    private void drawOval(Canvas canvas, float cx, float cy, float rx, float ry, Paint fill) {
        tempRect.set(cx - rx, cy - ry, cx + rx, cy + ry);
        canvas.drawOval(tempRect, fill);
        canvas.drawOval(tempRect, outlinePaint);
    }

    private void drawRoundRect(Canvas canvas, float l, float t, float r, float b, float radius, Paint fill) {
        tempRect.set(l, t, r, b);
        canvas.drawRoundRect(tempRect, radius, radius, fill);
        canvas.drawRoundRect(tempRect, radius, radius, outlinePaint);
    }

    private void drawPolygon(Canvas canvas, Paint fill, float... pts) {
        tempPath.reset();
        tempPath.moveTo(pts[0], pts[1]);
        for (int i = 2; i < pts.length; i += 2) {
            tempPath.lineTo(pts[i], pts[i + 1]);
        }
        tempPath.close();
        canvas.drawPath(tempPath, fill);
        canvas.drawPath(tempPath, outlinePaint);
    }

    private static String normalize(String raw) {
        String s = raw.trim().toLowerCase(Locale.US);
        switch (s) {
            case "pectorals":
                return "chest";
            case "abdominals":
                return "abs";
            case "quadriceps":
                return "quads";
            case "shoulders":
                return "anterior_delts";
            default:
                return s;
        }
    }
}
