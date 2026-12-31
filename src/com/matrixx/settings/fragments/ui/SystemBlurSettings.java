/*
 * Copyright (C) 2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package com.matrixx.settings.fragments.ui;

import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemProperties;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.android.internal.graphics.drawable.AxBlurCustomization;
import com.android.internal.logging.nano.MetricsProto.MetricsEvent;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.Utils;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;
import com.android.settingslib.widget.LayoutPreference;

import com.matrixx.settings.preferences.CustomSeekBarPreference;
import com.matrixx.settings.preferences.colorpicker.ColorPickerPreference;

import java.util.Locale;
import java.util.Map;

@SearchIndexable
public class SystemBlurSettings extends SettingsPreferenceFragment {
    private static final String KEY_TINT = "glass_tint";
    private static final String KEY_RIM = "glass_rim";
    private static final String KEY_RIM_DETAILS = "glass_rim_details";
    private static final String STATE_RIM_DETAILS = "system_blur_rim_details";
    /** The first entry of the lists: the glass of the system, or no rim at all. */
    private static final int NOT_SET = -1;
    private static final String STATE_LIGHT_THEME = "system_blur_light_theme";
    private static final int DEFAULT_RADIUS_DP = 30;
    private static final Map<String, Integer> CLASSIC_DETAILS = Map.of(
            AxBlurCustomization.RIM_TOP_ALPHA, AxBlurCustomization.DEFAULT_RIM_TOP_ALPHA,
            AxBlurCustomization.RIM_BOTTOM_ALPHA, AxBlurCustomization.DEFAULT_RIM_BOTTOM_ALPHA,
            AxBlurCustomization.RIM_SIDE_ALPHA, AxBlurCustomization.DEFAULT_RIM_SIDE_ALPHA,
            AxBlurCustomization.RIM_GLOW_DEPTH, AxBlurCustomization.DEFAULT_RIM_GLOW_DEPTH_TENTHS,
            AxBlurCustomization.RIM_GLOW_ALPHA, AxBlurCustomization.DEFAULT_RIM_GLOW_ALPHA,
            AxBlurCustomization.RIM_CORNER_WIDTH_SCALE,
            AxBlurCustomization.DEFAULT_RIM_CORNER_WIDTH_SCALE,
            AxBlurCustomization.RIM_CORNER_ALPHA_SCALE,
            AxBlurCustomization.DEFAULT_RIM_CORNER_ALPHA_SCALE,
            AxBlurCustomization.RIM_CORNER_TAPER_POWER,
            AxBlurCustomization.DEFAULT_RIM_CORNER_TAPER_POWER_TENTHS);
    private static final Map<String, Integer> DIRECTIONAL_DETAILS = Map.of(
            AxBlurCustomization.RIM_LIGHT_INTENSITY,
            AxBlurCustomization.DEFAULT_RIM_LIGHT_INTENSITY,
            AxBlurCustomization.RIM_OPPOSITE_INTENSITY,
            AxBlurCustomization.DEFAULT_RIM_OPPOSITE_INTENSITY,
            AxBlurCustomization.RIM_LIGHT_ANGLE_RANGE,
            AxBlurCustomization.DEFAULT_RIM_LIGHT_ANGLE_RANGE,
            AxBlurCustomization.RIM_GLASS_EDGE_WIDTH,
            AxBlurCustomization.DEFAULT_RIM_GLASS_EDGE_WIDTH_TENTHS,
            AxBlurCustomization.RIM_GLASS_EDGE_POW,
            AxBlurCustomization.DEFAULT_RIM_GLASS_EDGE_POW_TENTHS);

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mCustomizationListener = this::refreshPreview;
    private final ContentObserver mExtraSettingsObserver = new ContentObserver(mHandler) {
        @Override
        public void onChange(boolean selfChange) {
            refreshPreview();
        }
    };

    private AxBlurCustomization mCustomization;
    private SystemBlurPreviewView mPreviewView;
    private TextView mHeaderSummary;
    private Button mThemeToggle;
    private AlertDialog mResetDialog;
    private boolean mLightTheme;
    private boolean mShowRimDetails;
    private boolean mObserving;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mLightTheme = !getResources().getConfiguration().isNightModeActive();
        if (savedInstanceState != null) {
            mLightTheme = savedInstanceState.getBoolean(STATE_LIGHT_THEME, mLightTheme);
            mShowRimDetails = savedInstanceState.getBoolean(STATE_RIM_DETAILS, false);
        }
        mCustomization = AxBlurCustomization.getInstance(requireContext());
        addPreferencesFromResource(R.xml.system_blur_settings);
        // The default strength is not stored, so that it can change with an update.
        findPreference(AxBlurCustomization.RADIUS_DP).setOnPreferenceChangeListener(
                (preference, value) -> putGlobal(AxBlurCustomization.RADIUS_ENABLED,
                        (Integer) value != DEFAULT_RADIUS_DP ? 1 : 0));
        showThemeOf(AxBlurCustomization.TRANSPARENCY, false);
        showThemeOf(AxBlurCustomization.DARKENING, false);
        showThemeOf(AxBlurCustomization.LIGHT_TRANSPARENCY, true);
        showThemeOf(AxBlurCustomization.LIGHT_DARKENING, true);
        findPreference(KEY_TINT).setOnPreferenceChangeListener((preference, value) -> {
            final int mode = Integer.parseInt((String) value);
            if (mode != NOT_SET) putGlobal(AxBlurCustomization.TINT_MODE, mode);
            putGlobal(AxBlurCustomization.TINT_ENABLED, mode != NOT_SET ? 1 : 0);
            updateTint(mode);
            return true;
        });
        findPreference(KEY_RIM).setOnPreferenceChangeListener((preference, value) -> {
            final int style = Integer.parseInt((String) value);
            if (style != NOT_SET) putGlobal(AxBlurCustomization.RIM_STYLE, style);
            putGlobal(AxBlurCustomization.RIM_ENABLED, style != NOT_SET ? 1 : 0);
            updateRim(style);
            return true;
        });
        findPreference(KEY_RIM_DETAILS).setOnPreferenceClickListener(preference -> {
            mShowRimDetails = !mShowRimDetails;
            updateRim(getRimStyle());
            return true;
        });
        findPreference(AxBlurCustomization.RIM_COLOR).setOnPreferenceChangeListener(
                (preference, value) -> {
                    updateRimColorSummary((Integer) value);
                    return true;
                });
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        final LayoutPreference previewContainer = findPreference("system_blur_preview");
        mPreviewView = previewContainer.findViewById(R.id.system_blur_preview_view);
        mHeaderSummary = previewContainer.findViewById(R.id.system_blur_preview_header_summary);
        mThemeToggle = previewContainer.findViewById(R.id.system_blur_preview_theme_toggle);

        showTheme(mLightTheme);
        mThemeToggle.setOnClickListener(v -> showTheme(!mLightTheme));
        previewContainer.findViewById(R.id.system_blur_preview_reset)
                .setOnClickListener(v -> showResetDialog());

        refreshPreview();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_LIGHT_THEME, mLightTheme);
        outState.putBoolean(STATE_RIM_DETAILS, mShowRimDetails);
    }

    @Override
    public void onStart() {
        super.onStart();
        if (!mObserving) {
            mObserving = true;
            mCustomization.addListener(mCustomizationListener);
            final ContentResolver resolver = requireContext().getContentResolver();
            resolver.registerContentObserver(
                    Settings.Global.getUriFor(Settings.Global.DISABLE_WINDOW_BLURS),
                    false, mExtraSettingsObserver);
        }
        refreshPreview();
    }

    @Override
    public void onStop() {
        if (mObserving) {
            mObserving = false;
            mCustomization.removeListener(mCustomizationListener);
            requireContext().getContentResolver().unregisterContentObserver(mExtraSettingsObserver);
        }
        super.onStop();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (getGlobal(AxBlurCustomization.RADIUS_ENABLED, 0) == 0) {
            final CustomSeekBarPreference radius = findPreference(AxBlurCustomization.RADIUS_DP);
            radius.setValue(DEFAULT_RADIUS_DP);
        }
        final CustomSeekBarPreference transparency =
                findPreference(AxBlurCustomization.TRANSPARENCY);
        transparency.setValue(mCustomization.getState().getTransparency());
        refreshPreview();
    }

    @Override
    public void onDestroyView() {
        if (mResetDialog != null) {
            mResetDialog.dismiss();
            mResetDialog = null;
        }
        mPreviewView = null;
        mHeaderSummary = null;
        mThemeToggle = null;
        super.onDestroyView();
    }

    private int getGlobal(String key, int fallback) {
        return Settings.Global.getInt(requireContext().getContentResolver(), key, fallback);
    }

    private boolean putGlobal(String key, int value) {
        return Settings.Global.putInt(requireContext().getContentResolver(), key, value);
    }

    private int getTint() {
        return getGlobal(AxBlurCustomization.TINT_ENABLED, 0) == 0 ? NOT_SET
                : getGlobal(AxBlurCustomization.TINT_MODE, AxBlurCustomization.TINT_ACCENT);
    }

    private int getRimStyle() {
        return getGlobal(AxBlurCustomization.RIM_ENABLED, 1) == 0 ? NOT_SET
                : getGlobal(AxBlurCustomization.RIM_STYLE, AxBlurCustomization.DEFAULT_RIM_STYLE);
    }

    private void show(String key, boolean visible) {
        findPreference(key).setVisible(visible);
    }

    private void updateTint(int mode) {
        ((ListPreference) findPreference(KEY_TINT)).setValue(String.valueOf(mode));
        show(AxBlurCustomization.TINT_COLOR, mode == AxBlurCustomization.TINT_CUSTOM);
    }

    /** Shows only what the chosen style uses. */
    private void updateRim(int style) {
        final boolean classic = style == AxBlurCustomization.RIM_STYLE_CLASSIC;
        final boolean directional = style == AxBlurCustomization.RIM_STYLE_DIRECTIONAL_GLASS;
        final boolean soft = style == AxBlurCustomization.RIM_STYLE_SOFT_GLASS;
        ((ListPreference) findPreference(KEY_RIM)).setValue(String.valueOf(style));
        show(AxBlurCustomization.RIM_COLOR, style != NOT_SET);
        show(AxBlurCustomization.RIM_STRENGTH, style != NOT_SET);
        show(AxBlurCustomization.RIM_EDGE_WIDTH, classic || soft);
        show(AxBlurCustomization.RIM_LIGHT_ANGLE, directional || soft);
        show(KEY_RIM_DETAILS, classic || directional);
        findPreference(KEY_RIM_DETAILS).setSummary(mShowRimDetails
                ? R.string.system_blur_rim_details_hide : R.string.system_blur_rim_details_summary);
        CLASSIC_DETAILS.keySet().forEach(key -> show(key, classic && mShowRimDetails));
        DIRECTIONAL_DETAILS.keySet().forEach(key -> show(key, directional && mShowRimDetails));
    }

    /** The default color stands for the accent of the wallpaper, except with the other styles. */
    private void updateRimColorSummary(int color) {
        final ColorPickerPreference pref = findPreference(AxBlurCustomization.RIM_COLOR);
        if (pref == null) return;
        final boolean accent = color == AxBlurCustomization.DEFAULT_RIM_COLOR
                && Settings.Global.getInt(requireContext().getContentResolver(),
                        AxBlurCustomization.RIM_STYLE, AxBlurCustomization.DEFAULT_RIM_STYLE)
                                == AxBlurCustomization.RIM_STYLE_SOFT_GLASS;
        if (accent) {
            pref.setSummary(R.string.system_blur_rim_color_accent);
            pref.setSampleColor(Utils.getColorAttrDefaultColor(
                    requireContext(), android.R.attr.colorAccent));
        } else {
            pref.setSummary(ColorPickerPreference.getColorName(color));
            pref.setSampleColor(null);
        }
    }

    /** The preview shows the theme whose glass is being changed. */
    private void showThemeOf(String key, boolean light) {
        findPreference(key).setOnPreferenceChangeListener((preference, value) -> {
            showTheme(light);
            return true;
        });
    }

    private void showTheme(boolean light) {
        mLightTheme = light;
        if (mPreviewView == null) return;
        mPreviewView.setLightTheme(light);
        mThemeToggle.setText(light ? R.string.system_blur_preview_dark_theme
                : R.string.system_blur_preview_light_theme);
    }

    private void refreshPreview() {
        if (!isAdded() || mPreviewView == null || mHeaderSummary == null) {
            return;
        }
        final Context context = requireContext();
        final AxBlurCustomization.State state = mCustomization.getState();
        final boolean blurDisabled = isGlobalWindowBlurDisabled(context);
        final float defaultRadiusPx = DEFAULT_RADIUS_DP
                * context.getResources().getDisplayMetrics().density;
        final float effectiveRadiusPx = blurDisabled
                ? 0f : state.resolveRadius(context, defaultRadiusPx);

        updateTint(getTint());
        updateRim(getRimStyle());
        updateRimColorSummary(Settings.Global.getInt(context.getContentResolver(),
                AxBlurCustomization.RIM_COLOR, AxBlurCustomization.DEFAULT_RIM_COLOR));
        mPreviewView.setPreviewState(state, effectiveRadiusPx);
        mHeaderSummary.setText(buildHeaderSummary(context, state, effectiveRadiusPx, blurDisabled));
    }

    private boolean isGlobalWindowBlurDisabled(Context context) {
        final int defaultDisabled =
                SystemProperties.getBoolean("ro.custom.blur.enable", true) ? 0 : 1;
        return Settings.Global.getInt(context.getContentResolver(),
                Settings.Global.DISABLE_WINDOW_BLURS, defaultDisabled) != 0;
    }

    private String buildHeaderSummary(Context context, AxBlurCustomization.State state,
            float effectiveRadiusPx, boolean blurDisabled) {
        final float density = context.getResources().getDisplayMetrics().density;
        final String blurText;
        if (blurDisabled) {
            blurText = getString(R.string.system_blur_preview_disabled_label);
        } else {
            blurText = Math.round(effectiveRadiusPx / density) + " dp";
        }
        final String tintText = formatTintSummary(context, state);
        return getString(R.string.system_blur_radius_title) + " " + blurText
                + " · " + getString(R.string.system_blur_tint_mode_title) + " " + tintText;
    }

    private String formatTintSummary(Context context, AxBlurCustomization.State state) {
        if (!state.tintEnabled) {
            return getString(R.string.system_blur_preview_default_label);
        }
        final String[] modes = context.getResources().getStringArray(R.array.system_blur_tint_modes);
        final int mode = state.getTintMode();
        // The first entry is the glass of the system
        final String modeLabel = (mode >= 0 && mode + 1 < modes.length) ? modes[mode + 1] : "";
        final String colorPart = mode == AxBlurCustomization.TINT_CUSTOM
                ? String.format(Locale.US, "#%06X", state.getTintColor() & 0x00FFFFFF)
                : modeLabel;
        return colorPart;
    }

    private void showResetDialog() {
        if (!isAdded()) return;
        if (mResetDialog != null) {
            mResetDialog.dismiss();
        }
        mResetDialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.system_blur_reset_title)
                .setMessage(R.string.system_blur_reset_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.system_blur_reset_button, (dialog, which) ->
                        resetGlass())
                .show();
    }

    private void resetGlass() {
        if (!isAdded()) return;
        final ContentResolver resolver = requireContext().getContentResolver();
        resetSeekBar(resolver, AxBlurCustomization.RADIUS_DP, DEFAULT_RADIUS_DP);
        putGlobal(AxBlurCustomization.RADIUS_ENABLED, 0);
        putGlobal(AxBlurCustomization.TINT_ENABLED, 0);
        resetSeekBar(resolver, AxBlurCustomization.TRANSPARENCY,
                AxBlurCustomization.DEFAULT_TRANSPARENCY);
        resetSeekBar(resolver, AxBlurCustomization.DARKENING,
                AxBlurCustomization.DEFAULT_DARKENING);
        resetSeekBar(resolver, AxBlurCustomization.LIGHT_TRANSPARENCY,
                AxBlurCustomization.DEFAULT_TRANSPARENCY);
        resetSeekBar(resolver, AxBlurCustomization.LIGHT_DARKENING,
                AxBlurCustomization.DEFAULT_LIGHT_DARKENING);
        putGlobal(AxBlurCustomization.RIM_ENABLED, 1);
        putGlobal(AxBlurCustomization.RIM_STYLE, AxBlurCustomization.DEFAULT_RIM_STYLE);
        putGlobal(AxBlurCustomization.RIM_COLOR, AxBlurCustomization.DEFAULT_RIM_COLOR);
        final ColorPickerPreference color = findPreference(AxBlurCustomization.RIM_COLOR);
        color.onColorChanged(AxBlurCustomization.DEFAULT_RIM_COLOR);
        resetSeekBar(resolver, AxBlurCustomization.RIM_STRENGTH,
                AxBlurCustomization.DEFAULT_RIM_STRENGTH);
        resetSeekBar(resolver, AxBlurCustomization.RIM_EDGE_WIDTH,
                AxBlurCustomization.DEFAULT_RIM_EDGE_WIDTH_TENTHS);
        resetSeekBar(resolver, AxBlurCustomization.RIM_LIGHT_ANGLE,
                AxBlurCustomization.DEFAULT_RIM_LIGHT_ANGLE);
        CLASSIC_DETAILS.forEach((key, value) -> resetSeekBar(resolver, key, value));
        DIRECTIONAL_DETAILS.forEach((key, value) -> resetSeekBar(resolver, key, value));
        mShowRimDetails = false;
        refreshPreview();
    }

    private void resetSeekBar(ContentResolver resolver, String key, int value) {
        Settings.Global.putInt(resolver, key, value);
        final CustomSeekBarPreference pref = findPreference(key);
        if (pref != null) {
            pref.setValue(value, true);
            pref.setValue(value);
        }
    }

    @Override
    public int getMetricsCategory() {
        return MetricsEvent.MATRIXX;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.system_blur_settings);
}
