/*
 * Copyright (C) 2024-2026 Lunaris AOSP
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
package com.matrixx.settings.fragments.ui.fonts;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;

import com.android.internal.util.matrixx.ThemeUtils;

import org.json.JSONException;
import org.json.JSONObject;

public class FontOverlayManager {

    private static final String TAG = "FontOverlayManager";

    public static final String OVERLAY_CATEGORY_FONT = "android.theme.customization.font";
    private static final String EXTERNAL_FONT_PACKAGE = "com.android.theme.font.extfont";

    private static final String PROP_OVERLAY_FONTS = "persist.sys.ax_overlay_fonts";

    private static final String CONFIG_BODY = "config_bodyFontFamily";
    private static final String CONFIG_BODY_MEDIUM = "config_bodyFontFamilyMedium";
    private static final String CONFIG_HEADLINE = "config_headlineFontFamily";
    private static final String CONFIG_HEADLINE_MEDIUM = "config_headlineFontFamilyMedium";

    private final Context mContext;
    private final ThemeUtils mThemeUtils;
    private final PackageManager mPm;

    public FontOverlayManager(Context context) {
        mContext = context;
        mThemeUtils = ThemeUtils.getInstance(context);
        mPm = context.getPackageManager();
    }

    public String getActiveOverlayPackage() {
        try {
            String raw = Settings.Secure.getStringForUser(
                    mContext.getContentResolver(),
                    Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES,
                    UserHandle.USER_CURRENT);
            if (raw == null || raw.isEmpty()) return null;
            JSONObject json = new JSONObject(raw);
            String pkg = json.optString(OVERLAY_CATEGORY_FONT, null);
            return ("android".equals(pkg) || "".equals(pkg)) ? null : pkg;
        } catch (JSONException e) {
            Log.e(TAG, "getActiveOverlayPackage: JSON parse error", e);
            return null;
        }
    }

    public boolean applyOverlay(String overlayPackage) {
        final boolean isDefault = (overlayPackage == null || "android".equals(overlayPackage));
        final String pkg = isDefault ? "android" : overlayPackage;

        try {
            final String config = isDefault ? "" : readOverlayFontConfig(pkg);
            mThemeUtils.setOverlayEnabled(OVERLAY_CATEGORY_FONT, pkg, "android");
            final String active = getActiveOverlayPackage();
            if (isDefault ? active != null : !pkg.equals(active)) {
                return false;
            }
            SystemProperties.set(PROP_OVERLAY_FONTS, config);

            if (!EXTERNAL_FONT_PACKAGE.equals(pkg)) {
                Settings.Secure.putStringForUser(mContext.getContentResolver(),
                        "custom_font_name", "", UserHandle.USER_CURRENT);
            }

            return true;
        } catch (Exception e) {
            Log.e(TAG, "applyOverlay failed for: " + overlayPackage, e);
            return false;
        }
    }

    public boolean resetToDefault() {
        return applyOverlay(null);
    }

    private String readOverlayFontConfig(String overlayPackage)
            throws PackageManager.NameNotFoundException {
        final Resources res = mPm.getResourcesForApplication(overlayPackage);
        return String.join(":", readResString(res, overlayPackage, CONFIG_BODY),
                readResString(res, overlayPackage, CONFIG_BODY_MEDIUM),
                readResString(res, overlayPackage, CONFIG_HEADLINE),
                readResString(res, overlayPackage, CONFIG_HEADLINE_MEDIUM));
    }

    private String readResString(Resources overlayRes, String overlayPackage, String configName) {
        final int resId = overlayRes.getIdentifier(configName, "string", overlayPackage);
        return resId == 0 ? "" : overlayRes.getString(resId);
    }
}
