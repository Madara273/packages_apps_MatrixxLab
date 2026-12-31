/*
 * Copyright (C) 2011 Sergey Margaritov
 * Copyright (C) 2013 Slimroms
 * Copyright (C) 2015 The TeamEos Project
 * Copyright (C) 2020-2021 crDroid Android Project
 * Copyright (C) 2026 Project Matrixx
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.matrixx.settings.preferences.colorpicker;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.res.TypedArrayUtils;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.internal.graphics.ColorUtils;
import com.android.settings.R;
import com.android.settings.Utils;

/** A color with a round sample in its row. A tap opens the {@link ColorPickerDialog}. */
public class ColorPickerPreference extends Preference {

    private static final String ANDROIDNS = "http://schemas.android.com/apk/res/android";

    private ColorPickerDialog mDialog;
    private int mDefaultValue = Color.BLACK;
    private boolean mHasDefaultValue;
    private int mCurrentValue = mDefaultValue;
    private boolean mAutoSummary = true;
    private Integer mSampleColor;

    public ColorPickerPreference(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public ColorPickerPreference(Context context, AttributeSet attrs) {
        this(context, attrs, TypedArrayUtils.getAttr(context,
                androidx.preference.R.attr.preferenceStyle, android.R.attr.preferenceStyle));
    }

    public ColorPickerPreference(Context context) {
        this(context, null);
    }

    public ColorPickerPreference(Context context, AttributeSet attrs, int defStyleAttr,
            int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        setWidgetLayoutResource(R.layout.preference_widget_color);
        if (attrs != null) {
            mHasDefaultValue = attrs.getAttributeValue(ANDROIDNS, "defaultValue") != null;
            mDefaultValue = attrs.getAttributeIntValue(ANDROIDNS, "defaultValue", Color.BLACK);
        }
    }

    @Override
    protected Object onGetDefaultValue(TypedArray ta, int index) {
        return ta.getInt(index, Color.BLACK);
    }

    @Override
    protected void onSetInitialValue(boolean restorePersistedValue, Object defaultValue) {
        // A data store always asks to restore, so the default only stands in for a missing value
        onColorChanged(getPersistedInt(defaultValue == null ? Color.BLACK : (Integer) defaultValue));
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final View sample = holder.findViewById(R.id.color_sample);
        if (sample == null) return;
        final float density = getContext().getResources().getDisplayMetrics().density;
        final GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(ColorUtils.setAlphaComponent(
                mSampleColor != null ? mSampleColor : mCurrentValue, 255));
        circle.setStroke(Math.round(1.5f * density), ColorUtils.setAlphaComponent(
                Utils.getColorAttrDefaultColor(getContext(), android.R.attr.textColorPrimary), 64));
        sample.setBackground(circle);
        sample.setAlpha(isEnabled() ? 1f : 0.38f);
    }

    @Override
    protected void onClick() {
        showDialog(ColorSource.PALETTE);
    }

    /** Opens the dialog with one of its pages. */
    public void showDialog(ColorSource source) {
        showDialog(source, mCurrentValue);
    }

    private void showDialog(ColorSource source, int choice) {
        if (!isEnabled() || (mDialog != null && mDialog.isShowing())) return;
        mDialog = new ColorPickerDialog(getContext(), getTitle(), mCurrentValue,
                mHasDefaultValue ? mDefaultValue : null, choice, source, this::onColorChanged);
        mDialog.show();
    }

    @Override
    public void onDetached() {
        super.onDetached();
        if (mDialog != null) mDialog.dismiss();
        mDialog = null;
    }

    /** Shows and stores a color, and tells the listener about it. */
    public void onColorChanged(int color) {
        setShownColor(color);
        persistInt(color);
        final OnPreferenceChangeListener listener = getOnPreferenceChangeListener();
        if (listener != null) listener.onPreferenceChange(this, color);
    }

    /** Shows a color that the page keeps somewhere else. */
    public void setShownColor(int color) {
        mCurrentValue = color;
        if (mAutoSummary) setSummary(getColorName(color));
        notifyChanged();
    }

    /** What the sample shows instead of the color, for a color that stands for something else. */
    public void setSampleColor(@Nullable Integer color) {
        mSampleColor = color;
        notifyChanged();
    }

    public void setNewPreviewColor(int color) {
        onColorChanged(color);
    }

    public void setDefaultValue(int value) {
        mHasDefaultValue = true;
        mDefaultValue = value;
    }

    /** Toggle Auto Summary (by default it's enabled) */
    public void setAutoSummaryEnabled(boolean enable) {
        mAutoSummary = enable;
    }

    /** The color as people write it, such as #24B7D6. */
    public static String getColorName(int color) {
        return Color.alpha(color) == 255 ? String.format("#%06X", color & 0xFFFFFF)
                : String.format("#%08X", color);
    }

    public static String convertToARGB(int color) {
        return String.format("#%08x", color);
    }

    public static int convertToColorInt(String argb) throws NumberFormatException {
        final String digits = argb.replace("#", "");
        final int color = Integer.parseUnsignedInt(digits, 16);
        return digits.length() == 6 ? color | 0xFF000000 : color;
    }

    @Override
    protected Parcelable onSaveInstanceState() {
        final Parcelable superState = super.onSaveInstanceState();
        if (mDialog == null || !mDialog.isShowing()) return superState;
        final SavedState state = new SavedState(superState);
        state.mChoice = mDialog.getColor();
        state.mSource = mDialog.getSource().ordinal();
        return state;
    }

    @Override
    protected void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof SavedState)) {
            super.onRestoreInstanceState(state);
            return;
        }
        final SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        showDialog(ColorSource.values()[saved.mSource], saved.mChoice);
    }

    private static class SavedState extends BaseSavedState {
        int mChoice;
        int mSource;

        SavedState(Parcelable superState) {
            super(superState);
        }

        SavedState(Parcel source) {
            super(source);
            mChoice = source.readInt();
            mSource = source.readInt();
        }

        @Override
        public void writeToParcel(Parcel dest, int flags) {
            super.writeToParcel(dest, flags);
            dest.writeInt(mChoice);
            dest.writeInt(mSource);
        }

        public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<>() {
            @Override
            public SavedState createFromParcel(Parcel in) {
                return new SavedState(in);
            }

            @Override
            public SavedState[] newArray(int size) {
                return new SavedState[size];
            }
        };
    }
}
