/*
 * Copyright (C) 2024-2025 Lunaris AOSP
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

package com.matrixx.settings.fragments.lockscreen;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.res.ThemeEngine;
import android.net.Uri;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import androidx.preference.Preference;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;

import com.matrixx.settings.utils.UDFPSUtils;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;

/** Icons and animations come from AX Theme Store; only what the store cannot do is here. */
public class UdfpsCust extends SettingsPreferenceFragment {

    private static final String TAG = "UdfpsCust";

    private static final String UDFPS_CUSTOM_ICON_SELECT = "udfps_custom_icon_select";
    private static final String UDFPS_RESET = "udfps_reset";

    private static final String STORE_ICON = "android.theme.customization.udfps_icon";
    private static final String STORE_ANIMATION = "android.theme.customization.udfps_animation";

    private static final int REQUEST_PICK_UDFPS_ICON = 10003;
    private static final int ICON_TYPE_PREBUILT = 0;
    private static final int ICON_TYPE_CUSTOM = 1;

    private Preference mUdfpsCustomIconSelect;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.matrixx_settings_udfps_custom);
        mUdfpsCustomIconSelect = findPreference(UDFPS_CUSTOM_ICON_SELECT);
    }

    @Override
    public void onResume() {
        super.onResume();
        updateCustomIconSummary();
    }

    private void updateCustomIconSummary() {
        final ContentResolver resolver = getActivity().getContentResolver();
        final boolean custom = Settings.System.getIntForUser(resolver,
                Settings.System.UDFPS_ICON_TYPE, ICON_TYPE_PREBUILT,
                UserHandle.USER_CURRENT) == ICON_TYPE_CUSTOM;
        final boolean fromStore = getStoreThemes(resolver).has(STORE_ICON);
        mUdfpsCustomIconSelect.setSummary(custom && !fromStore
                ? R.string.udfps_custom_icon_selected
                : R.string.udfps_custom_icon_select_summary);
    }

    private static JSONObject getStoreThemes(ContentResolver resolver) {
        try {
            final JSONObject themes = readThemeEngineData(resolver).optJSONObject("categoryThemes");
            return themes != null ? themes : new JSONObject();
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    private static JSONObject readThemeEngineData(ContentResolver resolver) throws JSONException {
        final String data = Settings.Secure.getStringForUser(resolver,
                ThemeEngine.SETTINGS_THEME_ENGINE_DATA, UserHandle.USER_CURRENT);
        return data == null || data.isEmpty() ? new JSONObject() : new JSONObject(data);
    }

    /** What the store has set wins over the settings here, so it has to be taken back. */
    private static void clearStoreThemes(ContentResolver resolver, String... categories) {
        try {
            final JSONObject data = readThemeEngineData(resolver);
            final JSONObject themes = data.optJSONObject("categoryThemes");
            if (themes == null) return;
            boolean changed = false;
            for (String category : categories) {
                changed |= themes.remove(category) != null;
            }
            if (changed) {
                Settings.Secure.putStringForUser(resolver, ThemeEngine.SETTINGS_THEME_ENGINE_DATA,
                        data.toString(), UserHandle.USER_CURRENT);
            }
        } catch (JSONException e) {
            Log.e(TAG, "Failed to update the theme engine data", e);
        }
    }

    @Override
    public boolean onPreferenceTreeClick(Preference preference) {
        if (UDFPS_CUSTOM_ICON_SELECT.equals(preference.getKey())) {
            return handleUdfpsCustomIconSelect();
        }
        if (UDFPS_RESET.equals(preference.getKey())) {
            final ContentResolver resolver = getActivity().getContentResolver();
            Settings.System.putIntForUser(resolver, Settings.System.UDFPS_ICON, 0,
                    UserHandle.USER_CURRENT);
            Settings.System.putIntForUser(resolver, Settings.System.UDFPS_ANIM_STYLE, 0,
                    UserHandle.USER_CURRENT);
            Settings.System.putIntForUser(resolver, Settings.System.UDFPS_ICON_TYPE,
                    ICON_TYPE_PREBUILT, UserHandle.USER_CURRENT);
            clearStoreThemes(resolver, STORE_ICON, STORE_ANIMATION);
            updateCustomIconSummary();
            Toast.makeText(getActivity(), R.string.udfps_reset_done, Toast.LENGTH_SHORT).show();
            return true;
        }
        return super.onPreferenceTreeClick(preference);
    }

    private boolean handleUdfpsCustomIconSelect() {
        try {
            Intent intent = new Intent(Intent.ACTION_PICK);
            intent.setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
            intent.putExtra(Intent.EXTRA_MIME_TYPES,
                    new String[]{"image/gif", "image/webp", "image/png", "image/jpeg"});
            startActivityForResult(intent, REQUEST_PICK_UDFPS_ICON);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to open image picker", e);
            Toast.makeText(getActivity(),
                    R.string.udfps_custom_icon_picker_error, Toast.LENGTH_LONG).show();
            return false;
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent result) {
        super.onActivityResult(requestCode, resultCode, result);
        if (requestCode != REQUEST_PICK_UDFPS_ICON) return;

        if (resultCode != Activity.RESULT_OK || result == null || result.getData() == null) {
            Toast.makeText(getActivity(), R.string.udfps_custom_icon_error, Toast.LENGTH_SHORT).show();
            return;
        }

        final Uri imageUri = result.getData();
        new Thread(() -> {
            String savedPath = UDFPSUtils.saveUDFPSIconToInternalStorage(getActivity(), imageUri);
            getActivity().runOnUiThread(() -> {
                if (savedPath != null) {
                    File checkFile = new File(savedPath);
                    if (!checkFile.exists() || !checkFile.canRead()) {
                        Log.w(TAG, "Saved file not accessible: " + savedPath);
                        Toast.makeText(getActivity(), R.string.udfps_custom_icon_file_not_accessible,
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    final ContentResolver resolver = getActivity().getContentResolver();
                    Settings.System.putStringForUser(resolver,
                            Settings.System.UDFPS_CUSTOM_FP_ICON_PATH, savedPath, UserHandle.USER_CURRENT);
                    Settings.System.putIntForUser(resolver, Settings.System.UDFPS_ICON_TYPE,
                            ICON_TYPE_CUSTOM, UserHandle.USER_CURRENT);
                    clearStoreThemes(resolver, STORE_ICON);
                    updateCustomIconSummary();

                    Toast.makeText(getActivity(), R.string.udfps_custom_icon_success, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(getActivity(), R.string.udfps_custom_icon_error, Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.MATRIXX;
    }
}
