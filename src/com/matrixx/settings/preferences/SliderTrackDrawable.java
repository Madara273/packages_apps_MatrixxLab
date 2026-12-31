/*
 * Copyright (C) 2026 Project Matrixx
 * SPDX-License-Identifier: Apache-2.0
 */

package com.matrixx.settings.preferences;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.MathUtils;
import android.widget.SeekBar;

import com.android.internal.graphics.ColorUtils;
import com.android.settings.Utils;

/**
 * A track that is thick enough for a finger. It is filled from the origin to the thumb and has a
 * dot at the default value.
 */
final class SliderTrackDrawable extends Drawable {

    private static final int TRACK_HEIGHT_DP = 36;
    private static final int CORNER_DP = 14;
    // The track goes on behind the ends of the range, so that the thumb always lies on it
    private static final int OVERHANG_DP = 14;
    private static final int THUMB_WIDTH_DP = 4;
    private static final int THUMB_HEIGHT_DP = 18;
    private static final float DOT_RADIUS_DP = 2.5f;
    private static final int REST_ALPHA = 0x33;
    private static final int DOT_ALPHA = 0x99;

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float mDensity;
    private final int mAccent;
    private final int mOnAccent;
    private float mOrigin = 0f;
    private float mDefault = -1f;
    private int mAlpha = 255;

    private SliderTrackDrawable(Context context) {
        mDensity = context.getResources().getDisplayMetrics().density;
        mAccent = Utils.getColorAttrDefaultColor(context, android.R.attr.colorAccent);
        mOnAccent = ColorUtils.calculateContrast(Color.WHITE, mAccent)
                > ColorUtils.calculateContrast(Color.BLACK, mAccent) ? Color.WHITE : Color.BLACK;
    }

    /** Gives the look to a bar and returns its track. */
    static SliderTrackDrawable install(SeekBar bar) {
        final SliderTrackDrawable track = new SliderTrackDrawable(bar.getContext());
        final int height = Math.round(TRACK_HEIGHT_DP * track.mDensity);
        final int overhang = Math.round(OVERHANG_DP * track.mDensity);
        final int space = Math.round(4 * track.mDensity);
        bar.setMinHeight(height);
        bar.setMaxHeight(height);
        bar.setProgressDrawable(track);

        final GradientDrawable thumb = new GradientDrawable();
        thumb.setColor(track.mOnAccent);
        thumb.setCornerRadius(THUMB_WIDTH_DP * track.mDensity / 2f);
        thumb.setSize(Math.round(THUMB_WIDTH_DP * track.mDensity),
                Math.round(THUMB_HEIGHT_DP * track.mDensity));
        bar.setThumbTintList(null);
        bar.setThumb(thumb);
        bar.setSplitTrack(false);
        bar.setBackground(null);
        bar.setPadding(overhang, space, overhang, space);
        return track;
    }

    /** Both are parts of the range. A negative default is not drawn. */
    void setMarks(float origin, float defaultValue) {
        if (mOrigin == origin && mDefault == defaultValue) return;
        mOrigin = origin;
        mDefault = defaultValue;
        invalidateSelf();
    }

    @Override
    public void draw(Canvas canvas) {
        final Rect bounds = getBounds();
        final float overhang = OVERHANG_DP * mDensity;
        final float corner = CORNER_DP * mDensity;
        final float thumb = bounds.left + bounds.width() * getLevel() / 10000f;
        final float origin = bounds.left + bounds.width() * mOrigin;
        final float start = Math.min(thumb, origin) - overhang;
        final float end = Math.max(thumb, origin) + overhang;

        setColor(mAccent, REST_ALPHA);
        canvas.drawRoundRect(bounds.left - overhang, bounds.top, bounds.right + overhang,
                bounds.bottom, corner, corner, mPaint);
        setColor(mAccent, 255);
        canvas.drawRoundRect(start, bounds.top, end, bounds.bottom, corner, corner, mPaint);

        if (mDefault < 0f) return;
        final float dot = bounds.left + bounds.width() * MathUtils.constrain(mDefault, 0f, 1f);
        // The thumb is the mark while it stands on the default
        if (Math.abs(dot - thumb) < 8 * mDensity) return;
        setColor(dot > start && dot < end ? mOnAccent : mAccent, DOT_ALPHA);
        canvas.drawCircle(dot, bounds.exactCenterY(), DOT_RADIUS_DP * mDensity, mPaint);
    }

    private void setColor(int color, int alpha) {
        mPaint.setColor(ColorUtils.setAlphaComponent(color, alpha * mAlpha / 255));
    }

    @Override
    protected boolean onLevelChange(int level) {
        invalidateSelf();
        return true;
    }

    @Override
    public void setAlpha(int alpha) {
        if (mAlpha == alpha) return;
        mAlpha = alpha;
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        mPaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
