package com.example.android.notepad;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

public class RingProgressView extends View {
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private float progress = 0f;
    private String label = "0";
    private float strokeWidth;

    public RingProgressView(Context context) {
        this(context, null);
    }

    public RingProgressView(Context context, AttributeSet attrs) {
        super(context, attrs);
        strokeWidth = StudyUi.dp(context, 4);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(strokeWidth);
        trackPaint.setColor(StudyTheme.color(context, R.attr.studyOutline));

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setStrokeWidth(strokeWidth);
        progressPaint.setColor(StudyTheme.color(context, R.attr.studyPrimary));

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(StudyUi.dp(context, 12));
        textPaint.setFakeBoldText(true);
        textPaint.setColor(StudyTheme.color(context, R.attr.studyText));
    }

    void setData(float progressFraction, String centerText, int ringColor, int trackColor, int textColor) {
        this.progress = Math.max(0f, Math.min(1f, progressFraction));
        this.label = centerText == null ? "" : centerText;
        progressPaint.setColor(ringColor);
        trackPaint.setColor(trackColor);
        textPaint.setColor(textColor);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float pad = strokeWidth / 2f + 1f;
        arcBounds.set(pad, pad, getWidth() - pad, getHeight() - pad);
        canvas.drawOval(arcBounds, trackPaint);
        if (progress > 0f) {
            canvas.drawArc(arcBounds, -90f, 360f * progress, false, progressPaint);
        }
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float y = getHeight() / 2f - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(label, getWidth() / 2f, y, textPaint);
    }
}
