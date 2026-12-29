/*
 * Copyright (C) 2026 Lunaris
 * Copyright (C) 2026 Project Matrixx
 * SPDX-License-Identifier: Apache-2.0
 */

package com.matrixx.settings.fragments.sound

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceCategory
import androidx.preference.SwitchPreferenceCompat
import com.android.internal.logging.nano.MetricsProto.MetricsEvent
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Selects the apps that keep playing on the speaker while the rest plays to the headphones. */
@SearchIndexable
class SeparateAppSoundSettings : SettingsPreferenceFragment() {

    private class App(val packageName: String, val label: CharSequence, val icon: Drawable)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.separate_app_sound_settings)
        val category = findPreference<PreferenceCategory>(KEY_APP_LIST) ?: return
        val appContext = requireContext().applicationContext
        lifecycleScope.launch {
            val chosen = selected()
            val apps = withContext(Dispatchers.IO) { loadApps(appContext, chosen) }
            apps.forEach { category.addPreference(createSwitch(it, it.packageName in chosen)) }
        }
    }

    private fun loadApps(context: Context, chosen: Set<String>): List<App> {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { UserHandle.isApp(it.uid) }
            .map { App(it.packageName, it.loadLabel(pm), it.loadIcon(pm)) }
            .sortedWith(
                compareByDescending<App> { it.packageName in chosen }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label.toString() }
            )
    }

    private fun createSwitch(app: App, checked: Boolean) =
        SwitchPreferenceCompat(prefContext).apply {
            key = "separate_app_sound_app_" + app.packageName
            isPersistent = false
            title = app.label
            icon = app.icon
            isChecked = checked
            setOnPreferenceChangeListener { _, value ->
                save(if (value as Boolean) selected() + app.packageName
                        else selected() - app.packageName)
            }
        }

    private fun selected(): Set<String> =
        Settings.Secure.getStringForUser(contentResolver,
            Settings.Secure.SEPARATE_APP_SOUND_APPS, UserHandle.USER_CURRENT)
            .orEmpty().split(':').filter(String::isNotEmpty).toSet()

    private fun save(packages: Set<String>): Boolean =
        Settings.Secure.putStringForUser(contentResolver,
            Settings.Secure.SEPARATE_APP_SOUND_APPS, packages.sorted().joinToString(":"),
            UserHandle.USER_CURRENT)

    override fun getMetricsCategory() = MetricsEvent.MATRIXX

    companion object {
        private const val KEY_APP_LIST = "separate_app_sound_app_list"

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER =
            BaseSearchIndexProvider(R.xml.separate_app_sound_settings)
    }
}
