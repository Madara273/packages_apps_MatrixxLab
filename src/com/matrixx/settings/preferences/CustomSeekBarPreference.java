/*
 * Copyright (C) 2016-2025 crDroid Android Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.matrixx.settings.preferences;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.animation.PathInterpolator;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.core.content.res.TypedArrayUtils;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settings.Utils;

/** A number that is shown in its row. The slider unfolds below it with a tap on the row. */
public class CustomSeekBarPreference extends Preference implements SeekBar.OnSeekBarChangeListener {
    protected final String TAG = getClass().getName();
    private static final String SETTINGS_NS = "http://schemas.android.com/apk/res/com.android.settings";
    private static final String APP_NS = "http://schemas.android.com/apk/res-auto";
    protected static final String ANDROIDNS = "http://schemas.android.com/apk/res/android";

    protected int mInterval = 1;
    protected boolean mShowSign = false;
    protected String mUnits = "";
    protected boolean mContinuousUpdates = false;

    protected int mMinValue = 0;
    protected int mMaxValue = 100;
    protected boolean mDefaultValueExists = false;
    protected int mDefaultValue;
    protected boolean mDefaultValueTextExists = false;
    protected String mDefaultValueText;

    protected int mValue;

    private static final long UNFOLD_DURATION = 280;
    private static final long REPEAT_INTERVAL = 80;

    protected SeekBar mSeekBar;
    private final SliderTrackDrawable mTrack;

    protected boolean mTrackingTouch = false;
    protected int mTrackingValue;

    private boolean mUnfolded = false;
    private View mRow;
    private ValueAnimator mUnfoldAnimator;
    private View mRepeatButton;
    private int mRepeatStep;
    private final Runnable mRepeat = this::repeatStep;

    public CustomSeekBarPreference(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);

        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.CustomSeekBarPreference);
        try {
            mShowSign = a.getBoolean(R.styleable.CustomSeekBarPreference_showSign, mShowSign);
            String units = a.getString(R.styleable.CustomSeekBarPreference_units);
            if (units != null)
                mUnits = " " + units;
            mContinuousUpdates = a.getBoolean(R.styleable.CustomSeekBarPreference_continuousUpdates, mContinuousUpdates);
            String defaultValueText = a.getString(R.styleable.CustomSeekBarPreference_defaultValueText);
            mDefaultValueTextExists = defaultValueText != null && !defaultValueText.isEmpty();
            if (mDefaultValueTextExists) {
                mDefaultValueText = defaultValueText;
            }
        } finally {
            a.recycle();
        }

        try {
            String newInterval = attrs.getAttributeValue(SETTINGS_NS, "interval");
            if (newInterval != null)
                mInterval = Integer.parseInt(newInterval);
        } catch (Exception e) {
            Log.e(TAG, "Invalid interval value", e);
        }
        mMinValue = attrs.getAttributeIntValue(SETTINGS_NS, "min",
                attrs.getAttributeIntValue(APP_NS, "min",
                attrs.getAttributeIntValue(ANDROIDNS, "min", mMinValue)));
        mMaxValue = attrs.getAttributeIntValue(ANDROIDNS, "max", mMaxValue);
        if (mMaxValue < mMinValue)
            mMaxValue = mMinValue;
        String defaultValue = attrs.getAttributeValue(ANDROIDNS, "defaultValue");
        mDefaultValueExists = defaultValue != null && !defaultValue.isEmpty();
        if (mDefaultValueExists) {
            mDefaultValue = getLimitedValue(Integer.parseInt(defaultValue));
            mValue = mDefaultValue;
        } else {
            mValue = mMinValue;
        }

        // The bar counts intervals from the minimum
        mSeekBar = new SeekBar(context);
        mSeekBar.setMax(getSeekValue(mMaxValue));
        mTrack = SliderTrackDrawable.install(mSeekBar);
        setLayoutResource(R.layout.preference_custom_seekbar);
        setSelectable(true);
    }

    public CustomSeekBarPreference(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public CustomSeekBarPreference(Context context, AttributeSet attrs) {
        this(context, attrs, TypedArrayUtils.getAttr(context,
                        androidx.preference.R.attr.seekBarPreferenceStyle,
                        com.android.internal.R.attr.seekBarPreferenceStyle));
    }

    public CustomSeekBarPreference(Context context) {
        this(context, null);
    }

    @Override
    public void onDependencyChanged(Preference dependency, boolean disableDependent) {
        setShouldDisableView(true);
        super.onDependencyChanged(dependency, disableDependent);
    }

    @Override
    protected void onClick() {
        setUnfolded(!mUnfolded);
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        mRow = holder.itemView;
        // The row may still be known to the setting that had it before
        mRow.setTag(R.id.value, this);

        // move our seekbar to the new view we've been given
        final ViewParent oldContainer = mSeekBar.getParent();
        final ViewGroup newContainer = mRow.findViewById(R.id.seekbar);
        if (oldContainer != newContainer) {
            if (oldContainer != null) {
                ((ViewGroup) oldContainer).removeView(mSeekBar);
            }
            // remove the seekbar of the setting that had this row before
            newContainer.removeAllViews();
            newContainer.addView(mSeekBar, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        mSeekBar.setMax(getSeekValue(mMaxValue));
        mSeekBar.setProgress(getSeekValue(mTrackingTouch ? mTrackingValue : mValue));
        mSeekBar.setEnabled(isEnabled());
        mSeekBar.setOnSeekBarChangeListener(this);

        setUpStepButton(R.id.minus, -mInterval);
        setUpStepButton(R.id.plus, mInterval);
        mRow.findViewById(R.id.reset).setOnClickListener(v -> setValue(mDefaultValue, true));
        // A tap next to the slider must not fold the row
        mRow.findViewById(R.id.seekbar_frame).setOnTouchListener((v, event) -> true);

        if (!isEnabled()) mUnfolded = false;
        showUnfolded();
        updateValueViews();
    }

    private void setUpStepButton(int id, int step) {
        final View button = mRow.findViewById(id);
        button.setOnClickListener(v -> setValue(mValue + step, true));
        button.setOnLongClickListener(v -> {
            mRepeatButton = v;
            mRepeatStep = step;
            onStartTrackingTouch(mSeekBar);
            repeatStep();
            return true;
        });
        button.setOnTouchListener((v, event) -> {
            final int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                stopRepeating();
            }
            return false;
        });
    }

    /** Counts on for as long as the button is held. The value is stored like after a drag. */
    private void repeatStep() {
        final View button = mRepeatButton;
        if (button == null) return;
        final int next = getLimitedValue(mTrackingValue + mRepeatStep);
        if (!button.isPressed() || !button.isAttachedToWindow() || next == mTrackingValue) {
            stopRepeating();
            return;
        }
        mSeekBar.setProgress(getSeekValue(next));
        mTrackingValue = next;
        button.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        button.postDelayed(mRepeat, REPEAT_INTERVAL);
    }

    private void stopRepeating() {
        if (mRepeatButton == null) return;
        mRepeatButton.removeCallbacks(mRepeat);
        mRepeatButton = null;
        onStopTrackingTouch(mSeekBar);
    }

    /** The row on the screen, unless it already belongs to another setting. */
    private View getRow() {
        return mRow != null && mRow.getTag(R.id.value) == this ? mRow : null;
    }

    private void setUnfolded(boolean unfolded) {
        mUnfolded = unfolded;
        final View row = getRow();
        if (row == null) return;
        if (mUnfoldAnimator != null) mUnfoldAnimator.cancel();

        final View panel = row.findViewById(R.id.seekbar_frame);
        final ImageView arrow = row.findViewById(R.id.arrow);
        final int from = panel.getVisibility() == View.VISIBLE ? panel.getHeight() : 0;
        panel.measure(View.MeasureSpec.makeMeasureSpec(
                        row.getWidth() - row.getPaddingLeft() - row.getPaddingRight(),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        final int full = Math.max(1, panel.getMeasuredHeight());

        mUnfoldAnimator = ValueAnimator.ofInt(from, unfolded ? full : 0);
        mUnfoldAnimator.setDuration(UNFOLD_DURATION);
        mUnfoldAnimator.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
        mUnfoldAnimator.addUpdateListener(animator -> {
            if (getRow() != row) {
                animator.cancel();
                return;
            }
            final int height = (int) animator.getAnimatedValue();
            final float shown = Math.min(1f, height / (float) full);
            panel.setAlpha(shown);
            arrow.setRotation(180f * shown);
            setPanelHeight(panel, height);
        });
        mUnfoldAnimator.addListener(new AnimatorListenerAdapter() {
            private boolean mCanceled;

            @Override
            public void onAnimationCancel(Animator animation) {
                mCanceled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (mCanceled || getRow() != row) return;
                showUnfolded();
                if (mUnfolded) {
                    panel.requestRectangleOnScreen(
                            new Rect(0, 0, panel.getWidth(), panel.getHeight()));
                }
            }
        });
        setPanelHeight(panel, from);
        panel.setVisibility(View.VISIBLE);
        mUnfoldAnimator.start();
    }

    private static void setPanelHeight(View panel, int height) {
        panel.getLayoutParams().height = height;
        panel.requestLayout();
    }

    private void showUnfolded() {
        final View panel = mRow.findViewById(R.id.seekbar_frame);
        final ImageView arrow = mRow.findViewById(R.id.arrow);
        panel.setAlpha(1f);
        setPanelHeight(panel, ViewGroup.LayoutParams.WRAP_CONTENT);
        panel.setVisibility(mUnfolded ? View.VISIBLE : View.GONE);
        arrow.setRotation(mUnfolded ? 180f : 0f);
        arrow.setContentDescription(getContext().getString(mUnfolded
                ? com.android.internal.R.string.expand_button_content_description_expanded
                : com.android.internal.R.string.expand_button_content_description_collapsed));
    }

    protected int getLimitedValue(int v) {
        return v < mMinValue ? mMinValue : (v > mMaxValue ? mMaxValue : v);
    }

    protected int getSeekValue(int v) {
        return 0 - Math.floorDiv(mMinValue - v, mInterval);
    }

    protected String getTextValue(int v) {
        if (mDefaultValueTextExists && mDefaultValueExists && v == mDefaultValue) {
            return mDefaultValueText;
        }
        return (mShowSign && v > 0 ? "+" : "") + String.valueOf(v) + mUnits;
    }

    protected void updateValueViews() {
        final View row = getRow();
        if (row == null) return;
        final int value = mTrackingTouch && !mContinuousUpdates ? mTrackingValue : mValue;
        final boolean isDefault = mDefaultValueExists && value == mDefaultValue;

        final TextView valueView = row.findViewById(R.id.value);
        valueView.setText(getTextValue(value));
        valueView.setTextColor(Utils.getColorAttrDefaultColor(getContext(), isDefault
                ? android.R.attr.textColorSecondary : android.R.attr.colorAccent));

        ((TextView) row.findViewById(R.id.minimum)).setText(getTextValue(mMinValue));
        ((TextView) row.findViewById(R.id.maximum)).setText(getTextValue(mMaxValue));

        final TextView reset = row.findViewById(R.id.reset);
        final String defaultText = getTextValue(mDefaultValue);
        reset.setText(defaultText);
        reset.setContentDescription(
                getContext().getString(R.string.custom_seekbar_reset, defaultText));
        reset.setVisibility(mDefaultValueExists && !isDefault ? View.VISIBLE : View.INVISIBLE);

        setStepEnabled(row.findViewById(R.id.minus), value > mMinValue);
        setStepEnabled(row.findViewById(R.id.plus), value < mMaxValue);

        final int range = Math.max(1, getSeekValue(mMaxValue));
        mTrack.setMarks(
                mMinValue < 0 && mMaxValue > 0 ? getSeekValue(0) / (float) range : 0f,
                mDefaultValueExists ? getSeekValue(mDefaultValue) / (float) range : -1f);
    }

    private void setStepEnabled(View button, boolean enabled) {
        // A held button stays pressed at the end, so that lifting the finger is still noticed
        if (button != mRepeatButton) button.setEnabled(enabled && isEnabled());
        button.setAlpha(enabled ? 1f : 0.38f);
    }

    protected void changeValue(int newValue) {
        // for subclasses
    }

    @Override
    public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
        int newValue = getLimitedValue(mMinValue + (progress * mInterval));
        if (fromUser && newValue != (mTrackingTouch ? mTrackingValue : mValue)
                && (newValue == mMinValue || newValue == mMaxValue
                        || (mDefaultValueExists && newValue == mDefaultValue))) {
            seekBar.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
        if (mTrackingTouch && !mContinuousUpdates) {
            mTrackingValue = newValue;
            updateValueViews();
        } else if (mValue != newValue) {
            // change rejected, revert to the previous value
            if (!callChangeListener(newValue)) {
                mSeekBar.setProgress(getSeekValue(mValue));
                return;
            }
            // change accepted, store it
            changeValue(newValue);
            persistInt(newValue);

            mValue = newValue;
            mTrackingValue = newValue;
            updateValueViews();
        }
    }

    @Override
    public void onStartTrackingTouch(SeekBar seekBar) {
        mTrackingValue = mValue;
        mTrackingTouch = true;
    }

    @Override
    public void onStopTrackingTouch(SeekBar seekBar) {
        mTrackingTouch = false;
        if (!mContinuousUpdates)
            onProgressChanged(mSeekBar, getSeekValue(mTrackingValue), false);
        notifyChanged();
    }

    @Override
    protected void onSetInitialValue(boolean restoreValue, Object defaultValue) {
        if (restoreValue)
            mValue = getPersistedInt(mValue);
    }

    @Override
    public void setDefaultValue(Object defaultValue) {
        if (defaultValue instanceof Integer)
            setDefaultValue((Integer) defaultValue, mSeekBar != null);
        else
            setDefaultValue(defaultValue == null ? (String) null : defaultValue.toString(), mSeekBar != null);
    }

    public void setDefaultValue(int newValue, boolean update) {
        newValue = getLimitedValue(newValue);
        if (!mDefaultValueExists || mDefaultValue != newValue) {
            mDefaultValueExists = true;
            mDefaultValue = newValue;
            if (update)
                updateValueViews();
        }
    }

    public void setDefaultValue(String newValue, boolean update) {
        if (mDefaultValueExists && (newValue == null || newValue.isEmpty())) {
            mDefaultValueExists = false;
            if (update)
                updateValueViews();
        } else if (newValue != null && !newValue.isEmpty()) {
            setDefaultValue(Integer.parseInt(newValue), update);
        }
    }

    public void setValue(int newValue) {
        mValue = getLimitedValue(newValue);
        if (mSeekBar != null) mSeekBar.setProgress(getSeekValue(mValue));
    }

    public void setValue(int newValue, boolean update) {
        newValue = getLimitedValue(newValue);
        if (mValue != newValue) {
            if (update)
                mSeekBar.setProgress(getSeekValue(newValue));
            else
                mValue = newValue;
        }
    }

    public void setMin(int min) {
        mMinValue = min;
        if (mMaxValue < mMinValue) {
            mMaxValue = mMinValue;
        }

        mValue = getLimitedValue(mValue);

        if (mSeekBar != null) {
            mSeekBar.setMax(getSeekValue(mMaxValue));
            mSeekBar.setProgress(getSeekValue(mValue));
        }
    }

    public void setMax(int max) {
        mMaxValue = max;
        if (mMaxValue < mMinValue) {
            mMaxValue = mMinValue;
        }

        mValue = getLimitedValue(mValue);

        if (mSeekBar != null) {
            mSeekBar.setMax(getSeekValue(mMaxValue));
            mSeekBar.setProgress(getSeekValue(mValue));
       }
    }

    public void setUpdatesContinuously(boolean continuous) {
        mContinuousUpdates = continuous;
    }

    public int getValue() {
        return mValue;
    }

    public void refresh(int newValue) {
        // this will ...
        setValue(newValue, mSeekBar != null);
    }
}
