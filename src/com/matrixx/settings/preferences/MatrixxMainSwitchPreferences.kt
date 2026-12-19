/*
 * Copyright (C) 2026 Project Matrixx
 * SPDX-License-Identifier: Apache-2.0
 */

package com.matrixx.settings.preferences

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.TextView
import androidx.preference.PreferenceViewHolder
import com.android.settingslib.widget.MainSwitchPreference
import com.android.settingslib.widget.mainswitch.R
import lineageos.preference.LineageSystemSettingMainSwitchPreference
import lineageos.preference.SecureSettingMainSwitchPreference
import lineageos.preference.SystemSettingMainSwitchPreference
import kotlin.math.roundToInt

class MatrixxSystemMainSwitchPreference(context: Context, attrs: AttributeSet?) :
    SystemSettingMainSwitchPreference(context, attrs) {
    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        bindSwitchIcon(holder)
    }
}

class MatrixxSecureMainSwitchPreference(context: Context, attrs: AttributeSet?) :
    SecureSettingMainSwitchPreference(context, attrs) {
    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        bindSwitchIcon(holder)
    }
}

class MatrixxLineageSystemMainSwitchPreference(context: Context, attrs: AttributeSet?) :
    LineageSystemSettingMainSwitchPreference(context, attrs) {
    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        bindSwitchIcon(holder)
    }
}

private fun MainSwitchPreference.bindSwitchIcon(holder: PreferenceViewHolder) {
    val title = holder.findViewById(R.id.switch_text) as? TextView ?: return
    val drawable = icon?.mutate()?.apply { setTintList(title.textColors) }
    val iconGap = if (drawable == null) 0 else
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 12f, context.resources.displayMetrics
        ).roundToInt()
    title.compoundDrawablePadding = iconGap
    title.setCompoundDrawablesRelativeWithIntrinsicBounds(drawable, null, null, null)
    (holder.findViewById(R.id.switch_summary) as? TextView)?.apply {
        setPaddingRelative(
            (drawable?.intrinsicWidth ?: 0) + iconGap, paddingTop, paddingEnd, paddingBottom
        )
    }
}
