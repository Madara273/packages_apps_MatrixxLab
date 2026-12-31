/*
 * Copyright (C) 2026 Project Matrixx
 * SPDX-License-Identifier: Apache-2.0
 */

package com.matrixx.settings.preferences.colorpicker

import android.app.AlertDialog
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.android.settings.R
import com.matrixx.settings.utils.MatrixxTheme

/** The pages of the dialog. */
enum class ColorSource {
    PALETTE,
    SPECTRUM,
    PICTURE,
}

/** The color that is being chosen. The hue survives black, white and the grays. */
@Stable
class ColorChoice(initial: Int) {
    var argb by mutableIntStateOf(initial)
        private set

    var hue by mutableFloatStateOf(0f)
        private set

    var saturation by mutableFloatStateOf(0f)
        private set

    var brightness by mutableFloatStateOf(0f)
        private set

    init {
        pick(initial)
    }

    fun pick(color: Int) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(color, hsv)
        if (hsv[1] > 0f && hsv[2] > 0f) hue = hsv[0]
        saturation = hsv[1]
        brightness = hsv[2]
        argb = color or OPAQUE
    }

    fun mix(
        hue: Float = this.hue,
        saturation: Float = this.saturation,
        brightness: Float = this.brightness,
    ) {
        this.hue = hue
        this.saturation = saturation
        this.brightness = brightness
        argb = AndroidColor.HSVToColor(floatArrayOf(hue, saturation, brightness))
    }

    private companion object {
        const val OPAQUE = 0xFF000000.toInt()
    }
}

/**
 * Chooses a color from a palette, from the whole spectrum or from a picture. The window and the
 * buttons are those of every other dialog.
 */
class ColorPickerDialog(
    context: Context,
    title: CharSequence?,
    current: Int,
    default: Int?,
    choice: Int,
    source: ColorSource,
    onPicked: OnColorPicked,
) : AlertDialog(context) {

    fun interface OnColorPicked {
        fun onColorPicked(color: Int)
    }

    private val chosen = ColorChoice(choice)

    val color: Int
        get() = chosen.argb

    var source by mutableStateOf(source)
        private set

    init {
        setTitle(title)
        setView(
            ComposeView(context).apply {
                setContent {
                    MatrixxTheme {
                        ColorPickerContent(
                            choice = chosen,
                            current = current,
                            source = this@ColorPickerDialog.source,
                            onSourceChange = { this@ColorPickerDialog.source = it },
                        )
                    }
                }
            }
        )
        setButton(BUTTON_POSITIVE, context.getText(R.string.apply)) { _, _ ->
            onPicked.onColorPicked(chosen.argb)
        }
        setButton(BUTTON_NEGATIVE, context.getText(android.R.string.cancel)) { _, _ -> }
        if (default != null && default != current) {
            setButton(BUTTON_NEUTRAL, context.getText(R.string.reset)) { _, _ ->
                onPicked.onColorPicked(default)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val window = window ?: return
        // The dialog only looks for text fields among the views, so it turned the keyboard off
        window.clearFlags(LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        window.setSoftInputMode(
            LayoutParams.SOFT_INPUT_STATE_HIDDEN or LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val activity =
            generateSequence(context) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<ComponentActivity>()
                .firstOrNull() ?: return
        window.decorView.setViewTreeLifecycleOwner(activity)
        window.decorView.setViewTreeViewModelStoreOwner(activity)
        window.decorView.setViewTreeSavedStateRegistryOwner(activity)
    }
}
