/*
 * Copyright (C) 2026 Project Matrixx
 * SPDX-License-Identifier: Apache-2.0
 */

package com.matrixx.settings.preferences.colorpicker

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.systemui.monet.ColorScheme
import androidx.compose.foundation.Image
import com.android.settings.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "ColorPicker"
private const val COLUMNS = 6
private const val PICTURE_SIZE = 800
private val PageHeight = 292.dp
private val FieldShape = RoundedCornerShape(22.dp)
private val HandleRadius = 12.dp
private val HueInset = 16.dp

private val ThemeColors =
    listOf(
        android.R.color.system_accent1_200,
        android.R.color.system_accent1_400,
        android.R.color.system_accent1_600,
        android.R.color.system_accent2_300,
        android.R.color.system_accent3_200,
        android.R.color.system_accent3_400,
    )

private val AllColors =
    listOf(
        0xFFFFFFFF, 0xFF9AA3AB, 0xFF000000, 0xFFF44336, 0xFFFF5722, 0xFFFF9800,
        0xFFFFEB3B, 0xFF8BC34A, 0xFF4CAF50, 0xFF009688, 0xFF00BCD4, 0xFF2196F3,
        0xFF3F51B5, 0xFF673AB7, 0xFF9C27B0, 0xFFE91E63, 0xFF795548, 0xFF607D8B,
    ).map { it.toInt() }

private val HueColors = List(7) { Color.hsv(it * 60f % 360f, 1f, 1f) }

@Composable
internal fun ColorPickerContent(
    choice: ColorChoice,
    current: Int,
    source: ColorSource,
    onSourceChange: (ColorSource) -> Unit,
) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Comparison(choice, current)
        Sources(source, onSourceChange)
        Box(Modifier.fillMaxWidth().height(PageHeight)) {
            when (source) {
                ColorSource.PALETTE -> PalettePage(choice)
                ColorSource.SPECTRUM -> SpectrumPage(choice)
                ColorSource.PICTURE -> PicturePage(choice)
            }
        }
    }
}

/** The color in use, which a tap brings back, and the new one. */
@Composable
private fun Comparison(choice: ColorChoice, current: Int) {
    Row(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp))) {
        Sample(
            color = Color(current or 0xFF000000.toInt()),
            text = stringResource(R.string.color_picker_previous),
            modifier = Modifier.weight(1f).clickable { choice.pick(current) },
        )
        Sample(
            color = Color(choice.argb),
            text = ColorPickerPreference.getColorName(choice.argb),
            modifier = Modifier.weight(1.6f),
        )
    }
}

@Composable
private fun Sample(color: Color, text: String, modifier: Modifier) {
    Box(modifier.fillMaxHeight().background(color), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = color.readable(),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun Sources(source: ColorSource, onSourceChange: (ColorSource) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(CircleShape)
                .background(scheme.onSurface.copy(alpha = 0.08f))
                .padding(4.dp)
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (entry in ColorSource.entries) {
            val selected = entry == source
            Box(
                modifier =
                    Modifier.weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(if (selected) scheme.primary else Color.Transparent)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onSourceChange(entry) },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text =
                        stringResource(
                            when (entry) {
                                ColorSource.PALETTE -> R.string.color_picker_palette
                                ColorSource.SPECTRUM -> R.string.color_picker_spectrum
                                ColorSource.PICTURE -> R.string.color_picker_picture
                            }
                        ),
                    color = if (selected) scheme.onPrimary else scheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PalettePage(choice: ColorChoice) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Label(R.string.color_picker_theme_colors)
        Circles(ThemeColors.map { colorResource(it).toOpaque() }, choice)
        Label(R.string.color_picker_all_colors)
        AllColors.chunked(COLUMNS).forEach { Circles(it, choice) }
    }
}

@Composable
private fun Label(text: Int) {
    Text(
        text = stringResource(text),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(start = 4.dp),
    )
}

@Composable
private fun Circles(colors: List<Int>, choice: ColorChoice) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (argb in colors) {
            val color = Color(argb)
            val name = ColorPickerPreference.getColorName(argb)
            val selected = argb == choice.argb
            Box(
                modifier =
                    Modifier.weight(1f)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), CircleShape)
                        .selectable(selected, role = Role.RadioButton) { choice.pick(argb) }
                        .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(Icons.Default.Check, null, Modifier.size(22.dp), color.readable())
                }
            }
        }
        // Fewer circles keep the size of a full row
        repeat(COLUMNS - colors.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun SpectrumPage(choice: ColorChoice) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(168.dp).clip(FieldShape).onTouch { at, size ->
                choice.mix(
                    saturation = (at.x / size.width).coerceIn(0f, 1f),
                    brightness = 1f - (at.y / size.height).coerceIn(0f, 1f),
                )
            }
        ) {
            drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(choice.hue, 1f, 1f))))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            handle(
                Offset(choice.saturation * size.width, (1f - choice.brightness) * size.height),
                Color(choice.argb),
            )
        }
        Canvas(
            Modifier.fillMaxWidth().height(32.dp).clip(CircleShape).onTouch { at, size ->
                val inset = HueInset.toPx()
                val part = ((at.x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f)
                choice.mix(hue = part * 359.9f)
            }
        ) {
            val inset = HueInset.toPx()
            drawRect(Brush.horizontalGradient(HueColors, inset, size.width - inset))
            handle(
                Offset(inset + choice.hue / 360f * (size.width - 2 * inset), center.y),
                Color.hsv(choice.hue, 1f, 1f),
            )
        }
        ColorCode(choice)
    }
}

@Composable
private fun ColorCode(choice: ColorChoice) {
    // What is being typed stays until it is a color, or until another color is picked
    var text by
        remember(choice.argb) { mutableStateOf(String.format("%06X", choice.argb and 0xFFFFFF)) }
    OutlinedTextField(
        value = text,
        onValueChange = { typed ->
            text = typed.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
            if (text.length == 6) choice.pick(text.toInt(16) or 0xFF000000.toInt())
        },
        prefix = { Text("#") },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
            ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PicturePage(choice: ColorChoice) {
    val context = LocalContext.current
    var uri by remember { mutableStateOf<Uri?>(null) }
    var picture by remember { mutableStateOf<Bitmap?>(null) }
    var best by remember { mutableStateOf(emptyList<Int>()) }
    var loading by remember { mutableStateOf(true) }
    var touched by remember { mutableStateOf<Offset?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        if (it != null) uri = it
    }
    LaunchedEffect(uri) {
        loading = true
        touched = null
        val (loaded, colors) =
            withContext(Dispatchers.IO) { loadPicture(context, uri).let { it to bestColors(it) } }
        picture = loaded
        best = colors
        loading = false
        // The best color is chosen at once, a touch is only needed for another one
        colors.firstOrNull()?.let(choice::pick)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.fillMaxWidth()
                .weight(1f)
                .clip(FieldShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            val bitmap = picture
            when {
                loading -> CircularProgressIndicator()
                bitmap == null ->
                    Text(
                        text = stringResource(R.string.color_picker_no_picture),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp),
                    )
                else -> {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.color_picker_hint),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Canvas(
                        Modifier.fillMaxSize().onTouch { at, size ->
                            val inside =
                                Offset(at.x.coerceIn(0f, size.width), at.y.coerceIn(0f, size.height))
                            touched = inside
                            choice.pick(bitmap.colorAt(inside, size))
                        }
                    ) {
                        touched?.let { handle(it, Color(choice.argb), 1.6f) }
                    }
                    if (touched == null) {
                        Text(
                            text = stringResource(R.string.color_picker_hint),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            modifier =
                                Modifier.align(Alignment.BottomCenter)
                                    .padding(12.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
        if (best.isNotEmpty()) Circles(best, choice)
        FilledTonalButton(onClick = { picker.launch("image/*") }, Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.color_picker_other_picture))
        }
    }
}

/** The still wallpaper without [uri], or null when it has none. It is small enough to be read. */
private fun loadPicture(context: Context, uri: Uri?): Bitmap? =
    try {
        if (uri != null) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) {
                decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = PICTURE_SIZE / maxOf(info.size.width, info.size.height).toFloat()
                if (scale < 1f) {
                    decoder.setTargetSize(
                        maxOf(1, (info.size.width * scale).toInt()),
                        maxOf(1, (info.size.height * scale).toInt()),
                    )
                }
            }
        } else {
            (WallpaperManager.getInstance(context).drawable as? BitmapDrawable)?.bitmap?.let {
                val scale = minOf(1f, PICTURE_SIZE / maxOf(it.width, it.height).toFloat())
                Bitmap.createScaledBitmap(
                    it.copy(Bitmap.Config.ARGB_8888, false),
                    maxOf(1, (it.width * scale).toInt()),
                    maxOf(1, (it.height * scale).toInt()),
                    true,
                )
            }
        }
    } catch (e: Exception) {
        Log.w(TAG, "No picture to pick a color from", e)
        null
    }

/** The colors that the theme would take from [bitmap], the best one first. */
private fun bestColors(bitmap: Bitmap?): List<Int> =
    try {
        bitmap?.let {
            ColorScheme.getSeedColors(WallpaperColors.fromBitmap(it))
                .map { color -> color or 0xFF000000.toInt() }
                .distinct()
                .take(COLUMNS)
        } ?: emptyList()
    } catch (e: Exception) {
        Log.w(TAG, "No colors in the picture", e)
        emptyList()
    }

/** The color below a point of an area that the bitmap fills, cropped around its center. */
private fun Bitmap.colorAt(at: Offset, area: Size): Int {
    val scale = maxOf(area.width / width, area.height / height)
    val x = (at.x - area.width / 2f) / scale + width / 2f
    val y = (at.y - area.height / 2f) / scale + height / 2f
    return getPixel(x.toInt().coerceIn(0, width - 1), y.toInt().coerceIn(0, height - 1))
}

private fun DrawScope.handle(at: Offset, color: Color, scale: Float = 1f) {
    val radius = HandleRadius.toPx() * scale
    val inside =
        Offset(
            at.x.coerceIn(radius, maxOf(radius, size.width - radius)),
            at.y.coerceIn(radius, maxOf(radius, size.height - radius)),
        )
    drawCircle(color, radius, inside)
    drawCircle(Color.Black.copy(alpha = 0.35f), radius, inside, style = Stroke(4.5.dp.toPx()))
    drawCircle(Color.White, radius, inside, style = Stroke(3.dp.toPx()))
}

/** Reports every point of a touch from the first contact, so that the page does not scroll. */
@Composable
private fun Modifier.onTouch(
    report: androidx.compose.ui.unit.Density.(Offset, Size) -> Unit
): Modifier {
    val latest by rememberUpdatedState(report)
    return pointerInput(Unit) {
        awaitEachGesture {
            val area = Size(size.width.toFloat(), size.height.toFloat())
            val down = awaitFirstDown()
            down.consume()
            latest(down.position, area)
            drag(down.id) {
                it.consume()
                latest(it.position, area)
            }
        }
    }
}

private fun Color.readable(): Color = if (luminance() > 0.4f) Color.Black else Color.White

private fun Color.toOpaque(): Int =
    android.graphics.Color.rgb(
        (red * 255 + 0.5f).toInt(), (green * 255 + 0.5f).toInt(), (blue * 255 + 0.5f).toInt())
