/*
 * Copyright (C) 2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package com.matrixx.settings.fragments.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RecordingCanvas;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.android.internal.graphics.drawable.AxBlurCustomization;
import com.android.internal.graphics.drawable.AxBlurRimPainter;
import com.android.settings.R;

public class SystemBlurPreviewView extends LinearLayout {
    private static final float STAGE_CORNER_DP = 20f;
    private static final float DIALOG_CORNER_DP = 24f;

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mStagePath = new Path();
    private final Path mSurfacePath = new Path();
    private final RectF mStageRect = new RectF();
    private final RectF mDialogRect = new RectF();

    private final RenderNode mBackdropNode = new RenderNode("SystemBlurPreviewBackdrop");
    private final RenderNode mBlurredNode = new RenderNode("SystemBlurPreviewBlurred");

    private final AxBlurRimPainter mDialogRimPainter = new AxBlurRimPainter();

    private AxBlurCustomization.State mState;
    private float mBlurRadiusPx;
    private boolean mLightTheme;
    @Nullable private Context mThemeContext;
    private int mRecordedWidth = -1;
    private int mRecordedHeight = -1;
    private boolean mRecordedLight;
    private float mBlurEffectRadius = -1f;

    public SystemBlurPreviewView(Context context) {
        this(context, null);
    }

    public SystemBlurPreviewView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SystemBlurPreviewView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setWillNotDraw(false);
        mState = AxBlurCustomization.getInstance(context).getState();
    }

    public void setPreviewState(AxBlurCustomization.State state, float effectiveBlurRadiusPx) {
        mState = state;
        updateTextColor();
        final float clamped = Float.isFinite(effectiveBlurRadiusPx)
                ? Math.max(0f, effectiveBlurRadiusPx) : 0f;
        if (mBlurRadiusPx != clamped) {
            mBlurRadiusPx = clamped;
            mBlurEffectRadius = -1f;
        }
        invalidate();
    }

    /** Shows the glass of the other theme too, whichever one the system uses. */
    public void setLightTheme(boolean light) {
        if (mThemeContext != null && mLightTheme == light) return;
        mLightTheme = light;
        final Configuration configuration = new Configuration();
        configuration.uiMode = (getResources().getConfiguration().uiMode
                & ~Configuration.UI_MODE_NIGHT_MASK)
                | (light ? Configuration.UI_MODE_NIGHT_NO : Configuration.UI_MODE_NIGHT_YES);
        mThemeContext = getContext().createConfigurationContext(configuration);
        ((TextView) findViewById(R.id.system_blur_preview_title)).setText(light
                ? R.string.system_blur_light_glass_category
                : R.string.system_blur_dark_glass_category);
        updateTextColor();
        mRecordedWidth = -1;
        invalidate();
    }

    private void updateTextColor() {
        final int color = isSurfaceLight() ? 0xFF16181F : Color.WHITE;
        ((TextView) findViewById(R.id.system_blur_preview_title)).setTextColor(color);
        ((TextView) findViewById(R.id.system_blur_preview_header_summary)).setTextColor(color);
    }

    @Override
    protected void onDetachedFromWindow() {
        mBackdropNode.discardDisplayList();
        mBlurredNode.discardDisplayList();
        mRecordedWidth = -1;
        mRecordedHeight = -1;
        mBlurEffectRadius = -1f;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final int w = getWidth();
        final int h = getHeight();
        if (w <= 0 || h <= 0) return;

        final float d = getResources().getDisplayMetrics().density;
        final float stageCorner = STAGE_CORNER_DP * d;
        mStageRect.set(0f, 0f, w, h);
        mStagePath.rewind();
        mStagePath.addRoundRect(mStageRect, stageCorner, stageCorner, Path.Direction.CW);

        final int stageSave = canvas.save();
        canvas.clipPath(mStagePath);

        final boolean hw = canvas.isHardwareAccelerated();
        if (hw) {
            ensureBackdropNodes(w, h);
            canvas.drawRenderNode(mBackdropNode);
        } else {
            drawBackdropContent(canvas, w, h);
        }

        final float inset = 20f * d;
        mDialogRect.set(inset, inset, w - inset, h - inset);
        drawGlassSurface(canvas, hw, mDialogRect, DIALOG_CORNER_DP * d, resolveSurfaceTint(),
                mState != null ? mState.rim : AxBlurCustomization.Rim.NONE, mDialogRimPainter, d);

        canvas.restoreToCount(stageSave);

        // Subtle outer border for the preview stage itself
        mPaint.reset();
        mPaint.setAntiAlias(true);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(d);
        mPaint.setColor(mLightTheme ? 0x24000000 : 0x26FFFFFF);
        canvas.drawRoundRect(mStageRect, stageCorner, stageCorner, mPaint);
    }

    private void ensureBackdropNodes(int w, int h) {
        if (mRecordedWidth != w || mRecordedHeight != h || mRecordedLight != mLightTheme
                || !mBackdropNode.hasDisplayList()) {
            mBackdropNode.setPosition(0, 0, w, h);
            final RecordingCanvas rc = mBackdropNode.beginRecording(w, h);
            try {
                drawBackdropContent(rc, w, h);
            } finally {
                mBackdropNode.endRecording();
            }
            mRecordedWidth = w;
            mRecordedHeight = h;
            mRecordedLight = mLightTheme;
            mBlurEffectRadius = -1f;
        }
        if (mBlurEffectRadius != mBlurRadiusPx || !mBlurredNode.hasDisplayList()) {
            mBlurredNode.setPosition(0, 0, w, h);
            if (mBlurRadiusPx > 0.5f) {
                mBlurredNode.setRenderEffect(RenderEffect.createBlurEffect(
                        mBlurRadiusPx, mBlurRadiusPx, Shader.TileMode.CLAMP));
            } else {
                mBlurredNode.setRenderEffect(null);
            }
            final RecordingCanvas rc = mBlurredNode.beginRecording(w, h);
            try {
                rc.drawRenderNode(mBackdropNode);
            } finally {
                mBlurredNode.endRecording();
            }
            mBlurEffectRadius = mBlurRadiusPx;
        }
    }

    private void drawBackdropContent(Canvas canvas, int w, int h) {
        mPaint.reset();
        mPaint.setAntiAlias(true);
        mPaint.setStyle(Paint.Style.FILL);
        final int[] baseColors = mLightTheme
                ? new int[]{0xFFF5F2F3, 0xFFF0E5E8, 0xFFE5E7EC}
                : new int[]{0xFF0B0D12, 0xFF1A1016, 0xFF300E18};
        mPaint.setShader(new LinearGradient(0f, 0f, w, h, baseColors, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, w, h, mPaint);

        // A low-contrast angular M watermark keeps the preview tied to Matrixx branding.
        mPaint.setShader(null);
        final Path mark = new Path();
        mark.moveTo(0.55f * w, 0.15f * h);
        mark.lineTo(0.69f * w, 0.78f * h);
        mark.lineTo(0.79f * w, 0.38f * h);
        mark.lineTo(0.91f * w, 0.77f * h);
        mark.lineTo(1.06f * w, 0.16f * h);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeCap(Paint.Cap.ROUND);
        mPaint.setStrokeJoin(Paint.Join.ROUND);
        mPaint.setStrokeWidth(2.2f * getResources().getDisplayMetrics().density);
        mPaint.setColor(mLightTheme ? 0x1E650D20 : 0x30FF536A);
        canvas.drawPath(mark, mPaint);

        // Layered crimson ribbons give the live blur sample a distinct Matrixx identity.
        final Path ribbon = new Path();
        ribbon.moveTo(-0.16f * w, 0.96f * h);
        ribbon.cubicTo(0.12f * w, 0.34f * h, 0.40f * w, 0.20f * h,
                0.64f * w, 0.62f * h);
        ribbon.cubicTo(0.83f * w, 0.96f * h, 0.99f * w, 0.90f * h,
                1.16f * w, 0.36f * h);
        ribbon.lineTo(1.16f * w, 0.70f * h);
        ribbon.cubicTo(0.98f * w, 1.10f * h, 0.80f * w, 1.10f * h,
                0.59f * w, 0.78f * h);
        ribbon.cubicTo(0.35f * w, 0.42f * h, 0.14f * w, 0.48f * h,
                -0.16f * w, 1.14f * h);
        ribbon.close();
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setShader(new LinearGradient(0f, 0.35f * h, w, 0.8f * h,
                mLightTheme
                        ? new int[]{0x00A31632, 0xB8B82942, 0xD77A2638}
                        : new int[]{0x003E0A16, 0xE8BE1834, 0xC85A1025},
                null, Shader.TileMode.CLAMP));
        canvas.drawPath(ribbon, mPaint);

        // A fine highlight along the ribbon adds a glass-like edge without competing with text.
        final Path highlight = new Path();
        highlight.moveTo(-0.08f * w, 0.84f * h);
        highlight.cubicTo(0.20f * w, 0.28f * h, 0.42f * w, 0.28f * h,
                0.66f * w, 0.66f * h);
        highlight.cubicTo(0.86f * w, 0.98f * h, 1.02f * w, 0.82f * h,
                1.12f * w, 0.48f * h);
        mPaint.setShader(null);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(1.1f * getResources().getDisplayMetrics().density);
        mPaint.setColor(mLightTheme ? 0x70FFFFFF : 0xAFFF8290);
        canvas.drawPath(highlight, mPaint);
    }

    private void drawGlassSurface(
            Canvas canvas,
            boolean hw,
            RectF rect,
            float cornerRadius,
            int tintColor,
            AxBlurCustomization.Rim rim,
            AxBlurRimPainter rimPainter,
            float density) {
        if (rect.isEmpty()) return;
        mSurfacePath.rewind();
        mSurfacePath.addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW);

        final int save = canvas.save();
        canvas.clipPath(mSurfacePath);
        if (hw) {
            canvas.drawRenderNode(mBlurredNode);
        }
        mPaint.reset();
        mPaint.setAntiAlias(true);
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(tintColor);
        canvas.drawRect(rect, mPaint);
        canvas.restoreToCount(save);

        if (rim != null && rim.enabled) {
            rimPainter.draw(
                    canvas,
                    rim,
                    density,
                    rect.left,
                    rect.top,
                    rect.right,
                    rect.bottom,
                    cornerRadius,
                    null,
                    255);
        }
    }

    private int resolveSurfaceTint() {
        return mState != null ? mState.resolveSurfaceColor(
                mThemeContext != null ? mThemeContext : getContext()) : Color.TRANSPARENT;
    }

    private boolean isSurfaceLight() {
        final int tint = resolveSurfaceTint();
        final float alpha = Color.alpha(tint) / 255f;
        final double tintLuma = (0.299 * Color.red(tint)
                + 0.587 * Color.green(tint)
                + 0.114 * Color.blue(tint)) / 255.0;
        return alpha * tintLuma + (1f - alpha) * (mLightTheme ? 0.82 : 0.24) > 0.52;
    }
}
