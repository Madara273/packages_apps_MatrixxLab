/*
 * Copyright (C) 2024-2025 crDroid Android Project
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

import android.content.Context;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

import java.util.List;

@SearchIndexable
public class LayoutSettings extends SettingsPreferenceFragment {

    public static final String TAG = "LayoutSettings";
    private static final String KEY_CLASSIC_ICON_SIZE = "qs_classic_tile_icon_size";
    private static final String KEY_CLASSIC_ROW_SPACING = "qs_classic_tile_row_spacing";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.qs_layout_settings);
    }

    @Override
    public void onResume() {
        super.onResume();
        final boolean classic = usesClassicTiles(requireContext());
        findPreference(KEY_CLASSIC_ICON_SIZE).setVisible(classic);
        findPreference(KEY_CLASSIC_ROW_SPACING).setVisible(classic);
    }

    private static boolean usesClassicTiles(Context context) {
        return Settings.System.getIntForUser(context.getContentResolver(),
                "qs_panel_style", 0, UserHandle.USER_CURRENT) == 1;
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.MATRIXX;
    }

    /**
     * For search
     */
    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.qs_layout_settings) {
                @Override
                public List<String> getNonIndexableKeys(Context context) {
                    final List<String> keys = super.getNonIndexableKeys(context);
                    if (!usesClassicTiles(context)) {
                        keys.add(KEY_CLASSIC_ICON_SIZE);
                        keys.add(KEY_CLASSIC_ROW_SPACING);
                    }
                    return keys;
                }
            };
}
