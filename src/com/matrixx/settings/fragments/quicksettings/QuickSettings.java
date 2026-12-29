/*
 * Copyright (C) 2022-2026 Project Matrixx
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
package com.matrixx.settings.fragments.quicksettings;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.Resources;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.Preference.OnPreferenceChangeListener;
import androidx.preference.SwitchPreferenceCompat;

import com.android.internal.logging.nano.MetricsProto;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

import com.matrixx.settings.fragments.quicksettings.LayoutSettings;
import com.matrixx.settings.fragments.quicksettings.QsHeaderImageSettings;
import com.matrixx.settings.utils.DeviceUtils;
import com.matrixx.settings.utils.SystemUtils;
import com.matrixx.settings.preferences.SystemSettingSwitchPreference;
import com.matrixx.settings.preferences.SystemSettingListPreference;

import lineageos.providers.LineageSettings;

import com.android.internal.util.matrixx.VibrationUtils;

import java.util.List;
import java.util.ArrayList;

@SearchIndexable
public class QuickSettings extends SettingsPreferenceFragment implements
        Preference.OnPreferenceChangeListener {

    public static final String TAG = "QuickSettings";

    private static final String KEY_QS_COMPACT_PLAYER = "qs_compact_media_player_mode";
    private static final String KEY_QS_DATA_USAGE_TILE = "qs_show_data_usage_tile";
    private static final String QS_BRIGHTNESS_CATEGORY = "qs_brightness_slider_category";
    private static final String QS_LAYOUT_CATEGORY = "qs_layout_category";
    private static final String KEY_SHOW_BRIGHTNESS_SLIDER = "qs_show_brightness_slider";
    private static final String KEY_MATRIXX_SHOW_BRIGHTNESS = "qs_matrixx_show_brightness_slider";
    private static final String KEY_MATRIXX_CONTROL_CENTER = "qs_split_shade";
    private static final String KEY_BRIGHTNESS_SLIDER_POSITION = "qs_brightness_slider_position";
    private static final String KEY_BRIGHTNESS_SLIDER_SHAPE = "qs_brightness_slider_shape";
    private static final String KEY_BRIGHTNESS_SLIDER_HAPTIC = "qs_brightness_slider_haptic";
    private static final String KEY_SHOW_AUTO_BRIGHTNESS = "qs_show_auto_brightness";
    private static final String KEY_SINGLE_QS_TONE = "single_qs_tone_enabled";
    private static final String KEY_DUAL_TARGET_TILE_STYLE = "dual_target_tile_style";
    private static final String KEY_QS_TILE_ALTERNATE_COLOR = "qs_tile_alternate_color";
    private static final String KEY_QS_TILE_STYLE_MINIMAL = "qs_tile_style_minimal";
    private static final String KEY_QS_TILE_STYLE_MINIMAL_INVERT = "qs_tile_style_minimal_invert";
    private static final String KEY_QS_USE_MODIFIED_TILE_SPACING = "qs_use_modified_tile_spacing";
    private static final String KEY_QS_PANEL_STYLE = "qs_panel_style";
    private static final String KEY_QS_TILE_ICON_SHAPE = "qs_tile_icon_shape";
    private static final String KEY_QS_CARD_TILE_ICON_SHAPE = "qs_card_tile_icon_shape";
    private static final String KEY_QS_TILE_LABEL_HIDE = "qs_tile_label_hide";

    private Preference mQsCompactPlayer;
    private SystemSettingSwitchPreference mMatrixxControlCenter;
    private ListPreference mShowBrightnessSlider;
    private SwitchPreferenceCompat mMatrixxShowBrightness;
    private ListPreference mBrightnessSliderPosition;
    private Preference mBrightnessSliderShape;
    private SwitchPreferenceCompat mBrightnessSliderHaptic;
    private SwitchPreferenceCompat mShowAutoBrightness;
    private SwitchPreferenceCompat mSingleQsTone;
    private Preference mDualTargetTileStyle;
    private SwitchPreferenceCompat mQsTileAlternateColor;
    private SystemSettingSwitchPreference mQsTileStyleMinimal;
    private SystemSettingSwitchPreference mQsTileStyleMinimalInvert;
    private SystemSettingSwitchPreference mQsUseModifiedTileSpacing;
    private SystemSettingListPreference mQsPanelStyle;
    private Preference mQsTileIconShape;
    private Preference mQsCardTileIconShape;
    private SystemSettingSwitchPreference mQsTileLabelHide;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final Context context = getContext();
        final ContentResolver resolver = context.getContentResolver();
        // Earlier versions saved this preference in Secure while the tiles read System.
        if (Settings.System.getStringForUser(resolver, KEY_QS_DATA_USAGE_TILE,
                UserHandle.USER_CURRENT) == null) {
            final String previousValue = Settings.Secure.getStringForUser(resolver,
                    KEY_QS_DATA_USAGE_TILE, UserHandle.USER_CURRENT);
            if ("0".equals(previousValue) || "1".equals(previousValue)) {
                Settings.System.putStringForUser(resolver, KEY_QS_DATA_USAGE_TILE,
                        previousValue, UserHandle.USER_CURRENT);
            }
        }
        addPreferencesFromResource(R.xml.matrixx_settings_quicksettings);

        PreferenceCategory brightnessCategory = (PreferenceCategory) findPreference(QS_BRIGHTNESS_CATEGORY);
        PreferenceCategory tileCategory = (PreferenceCategory) findPreference(QS_LAYOUT_CATEGORY);

        mShowBrightnessSlider = findPreference(KEY_SHOW_BRIGHTNESS_SLIDER);
        mShowBrightnessSlider.setOnPreferenceChangeListener(this);
        mMatrixxControlCenter = findPreference(KEY_MATRIXX_CONTROL_CENTER);
        mMatrixxControlCenter.setOnPreferenceChangeListener(this);
        mMatrixxShowBrightness = findPreference(KEY_MATRIXX_SHOW_BRIGHTNESS);
        mMatrixxShowBrightness.setOnPreferenceChangeListener(this);

        mBrightnessSliderPosition = findPreference(KEY_BRIGHTNESS_SLIDER_POSITION);
        mBrightnessSliderShape = findPreference(KEY_BRIGHTNESS_SLIDER_SHAPE);

        mSingleQsTone = findPreference(KEY_SINGLE_QS_TONE);
        if (mSingleQsTone != null) {
            mSingleQsTone.setOnPreferenceChangeListener(this);
        }

        mDualTargetTileStyle = findPreference(KEY_DUAL_TARGET_TILE_STYLE);
        if (mDualTargetTileStyle != null) {
            mDualTargetTileStyle.setOnPreferenceChangeListener(this);
        }

        mQsTileAlternateColor = findPreference(KEY_QS_TILE_ALTERNATE_COLOR);
        if (mQsTileAlternateColor != null) {
            mQsTileAlternateColor.setOnPreferenceChangeListener(this);
        }

        mQsUseModifiedTileSpacing = findPreference(KEY_QS_USE_MODIFIED_TILE_SPACING);
        if (mQsUseModifiedTileSpacing != null) {
            mQsUseModifiedTileSpacing.setOnPreferenceChangeListener(this);
        }

        mQsTileStyleMinimal = findPreference(KEY_QS_TILE_STYLE_MINIMAL);
        mQsTileStyleMinimalInvert = findPreference(KEY_QS_TILE_STYLE_MINIMAL_INVERT);

        if (mQsTileStyleMinimal != null) {
            mQsTileStyleMinimal.setOnPreferenceChangeListener(this);
        }

        mQsPanelStyle = findPreference(KEY_QS_PANEL_STYLE);
        if (mQsPanelStyle != null) {
            mQsPanelStyle.setOnPreferenceChangeListener(this);
        }

        mQsTileIconShape = findPreference(KEY_QS_TILE_ICON_SHAPE);
        mQsCardTileIconShape = findPreference(KEY_QS_CARD_TILE_ICON_SHAPE);
        mQsTileLabelHide = findPreference(KEY_QS_TILE_LABEL_HIDE);

        updatePanelStyleDependencies(isPanelStyleClassic());

        mBrightnessSliderHaptic = findPreference(KEY_BRIGHTNESS_SLIDER_HAPTIC);
        boolean hapticAvailable = DeviceUtils.hasVibrator(context);

        if (!hapticAvailable) {
            brightnessCategory.removePreference(mBrightnessSliderHaptic);
            mBrightnessSliderHaptic = null;
        }

        mShowAutoBrightness = findPreference(KEY_SHOW_AUTO_BRIGHTNESS);
        boolean automaticAvailable = context.getResources().getBoolean(
                com.android.internal.R.bool.config_automatic_brightness_available);

        if (!automaticAvailable) {
            brightnessCategory.removePreference(mShowAutoBrightness);
            mShowAutoBrightness = null;
        }
        updateBrightnessMode(mMatrixxControlCenter.isChecked());

        mQsCompactPlayer = (Preference) findPreference(KEY_QS_COMPACT_PLAYER);
        mQsCompactPlayer.setOnPreferenceChangeListener(this);
    }

    private boolean isPanelStyleClassic() {
        ContentResolver resolver = getContext().getContentResolver();
        return Settings.System.getInt(resolver, KEY_QS_PANEL_STYLE, 0) == 1;
    }

    private void updatePanelStyleDependencies(boolean isClassic) {
        boolean showClassicOffOptions = !isClassic;

        if (mQsTileStyleMinimal != null)
            mQsTileStyleMinimal.setVisible(showClassicOffOptions);
        if (mQsUseModifiedTileSpacing != null)
            mQsUseModifiedTileSpacing.setVisible(showClassicOffOptions);
        if (mDualTargetTileStyle != null)
            mDualTargetTileStyle.setVisible(showClassicOffOptions);

        if (mQsTileIconShape != null)
            mQsTileIconShape.setVisible(isClassic);
        if (mQsCardTileIconShape != null)
            mQsCardTileIconShape.setVisible(!isClassic);
        if (mQsTileLabelHide != null)
            mQsTileLabelHide.setVisible(isClassic);

        updateMinimalStyleDependencies(isClassic, mQsTileStyleMinimal != null
                && mQsTileStyleMinimal.isChecked());
    }

    private void updateMinimalStyleDependencies(boolean isClassic, boolean minimal) {
        boolean isMinimalEnabled = !isClassic && minimal;

        if (mQsTileStyleMinimalInvert != null) {
            mQsTileStyleMinimalInvert.setVisible(isMinimalEnabled);
        }

    }

    private void updateBrightnessMode(boolean matrixxCenter) {
        boolean showSlider = !"0".equals(mShowBrightnessSlider.getValue());
        mMatrixxShowBrightness.setVisible(matrixxCenter);
        mMatrixxShowBrightness.setChecked(showSlider);
        mShowBrightnessSlider.setVisible(!matrixxCenter);
        updateBrightnessControls(showSlider);
    }

    private void updateBrightnessControls(boolean showSlider) {
        mBrightnessSliderPosition.setEnabled(showSlider);
        mBrightnessSliderShape.setEnabled(showSlider);
        if (mBrightnessSliderHaptic != null) mBrightnessSliderHaptic.setEnabled(showSlider);
        if (mShowAutoBrightness != null) mShowAutoBrightness.setEnabled(showSlider);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference == mMatrixxControlCenter) {
            updateBrightnessMode((Boolean) newValue);
            return true;
        } else if (preference == mMatrixxShowBrightness) {
            boolean show = (Boolean) newValue;
            mShowBrightnessSlider.setValue(show ? "1" : "0");
            updateBrightnessControls(show);
            return true;
        } else if (preference == mShowBrightnessSlider) {
            updateBrightnessControls(!"0".equals(newValue));
            return true;
        } else if (preference == mQsPanelStyle) {
            updatePanelStyleDependencies("1".equals(newValue));
            return true;
        } else if (preference == mSingleQsTone) {
            SystemUtils.showSystemUiRestartDialog(getActivity());
            return true;
        } else if (preference == mDualTargetTileStyle) {
            SystemUtils.showSystemUiRestartDialog(getActivity());
            return true;
        } else if (preference == mQsTileAlternateColor) {
            SystemUtils.showSystemUiRestartDialog(getActivity());
            return true;
        } else if (preference == mQsCompactPlayer) {
            SystemUtils.showSystemUiRestartDialog(getActivity());
            return true;
        } else if (preference == mQsUseModifiedTileSpacing) {
            return true;
        } else if (preference == mQsTileStyleMinimal) {
            updateMinimalStyleDependencies(isPanelStyleClassic(), (Boolean) newValue);
            return true;
        }
        return false;
    }

    public static void reset(Context context) {
        ContentResolver resolver = context.getContentResolver();
    }

    @Override
    public boolean onPreferenceTreeClick(Preference preference) {
        if (preference != null && preference.getKey() != null) {
            VibrationUtils.triggerVibration(getContext(), 3);
        }
        return super.onPreferenceTreeClick(preference);
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.MATRIXX;
    }

    /**
     * For search
     */
    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.matrixx_settings_quicksettings) {

                @Override
                public List<String> getNonIndexableKeys(Context context) {
                    List<String> keys = super.getNonIndexableKeys(context);
                    final Resources res = context.getResources();
                    final ContentResolver resolver = context.getContentResolver();

                    boolean automaticAvailable = res.getBoolean(
                            com.android.internal.R.bool.config_automatic_brightness_available);
                    if (!automaticAvailable) {
                        keys.add(KEY_SHOW_AUTO_BRIGHTNESS);
                    }

                    boolean hapticAvailable = DeviceUtils.hasVibrator(context);
                    if (!hapticAvailable) {
                        keys.add(KEY_BRIGHTNESS_SLIDER_HAPTIC);
                    }

                    boolean isClassic = Settings.System.getInt(resolver,
                            KEY_QS_PANEL_STYLE, 0) == 1;
                    boolean matrixxCenter = Settings.System.getIntForUser(resolver,
                            KEY_MATRIXX_CONTROL_CENTER, 1, UserHandle.USER_CURRENT) != 0;
                    keys.add(matrixxCenter ? KEY_SHOW_BRIGHTNESS_SLIDER
                            : KEY_MATRIXX_SHOW_BRIGHTNESS);

                    if (isClassic) {
                        keys.add(KEY_QS_TILE_STYLE_MINIMAL);
                        keys.add(KEY_QS_TILE_STYLE_MINIMAL_INVERT);
                        keys.add(KEY_QS_USE_MODIFIED_TILE_SPACING);
                        keys.add(KEY_DUAL_TARGET_TILE_STYLE);
                    } else {
                        keys.add(KEY_QS_TILE_ICON_SHAPE);
                        keys.add(KEY_QS_TILE_LABEL_HIDE);
                        boolean isMinimalEnabled = Settings.System.getInt(resolver,
                                KEY_QS_TILE_STYLE_MINIMAL, 0) == 1;

                        if (!isMinimalEnabled) {
                            keys.add(KEY_QS_TILE_STYLE_MINIMAL_INVERT);
                        }

                    }

                    return keys;
                }
            };
}
