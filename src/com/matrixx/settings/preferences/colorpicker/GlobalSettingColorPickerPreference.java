/*
 * Copyright (C) 2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package com.matrixx.settings.preferences.colorpicker;

import android.content.Context;
import android.util.AttributeSet;

import com.matrixx.settings.preferences.GlobalSettingsStore;

public class GlobalSettingColorPickerPreference extends ColorPickerPreference {
    public GlobalSettingColorPickerPreference(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        setPreferenceDataStore(new GlobalSettingsStore(context.getContentResolver()));
    }

    public GlobalSettingColorPickerPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPreferenceDataStore(new GlobalSettingsStore(context.getContentResolver()));
    }

    public GlobalSettingColorPickerPreference(Context context) {
        super(context, null);
        setPreferenceDataStore(new GlobalSettingsStore(context.getContentResolver()));
    }
}
