package com.example.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.ui.components.grafenoPrismaticTapRipple
import com.example.ui.theme.DynamicColorEngine
import com.example.ui.theme.LocalGrafenoHapticEngine
import com.example.ui.theme.LocalGrafenoVisualConfig
import com.example.ui.theme.GrafenoHapticEvent
import kotlin.math.roundToInt

internal enum class HexPickerTarget(val title: String, val subtitle: String) {
    PRIMARY("Acento principal (#HEX)", "Color protagonista en controles, iconos y focos"),
    SECONDARY("Acento secundario (#HEX)", "Color compañero para halos, reflejos y flujo dual"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HexColorPickerSheet(
    target: HexPickerTarget,
    initialHex: String,
    companionColor: Color,
    recentHexColors: List<String>,
    onDismiss: () -> Unit,
    onApplyHex: (String) -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val hapticEngine = LocalGrafenoHapticEngine.current
    val focusManager = LocalFocusManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialColor = remember(initialHex) {
        DynamicColorEngine.parseHexColor(initialHex, visualConfig.accentColor)
    }
    val initialHsv = remember(initialColor) { DynamicColorEngine.rgbToHsv(initialColor) }

    var hue by remember(initialColor) { mutableFloatStateOf(initialHsv.first) }
    var sat by remember(initialColor) { mutableFloatStateOf(initialHsv.second) }
    var value by remember(initialColor) { mutableFloatStateOf(initialHsv.third) }
    var hexInput by remember(initialHex) {
        mutableStateOf(DynamicColorEngine.colorToHex(initialColor).removePrefix("#"))
    }
    var lastDetentBucket by remember { mutableIntStateOf(-1) }

    val selectedColor = remember(hue, sat, value) {
        DynamicColorEngine.hsvToColor(hue, sat, value)
    }
    val resolvedHex = remember(selectedColor) {
        DynamicColorEngine.colorToHex(selectedColor)
    }
    val surfaceContrast = remember(selectedColor, visualConfig.canvasColor) {
        DynamicColorEngine.contrastRatio(selectedColor, visualConfig.canvasColor)
    }
    val isLowContrast = surfaceContrast < 3.0f
    val onSelected = if (DynamicColorEngine.contrastRatio(Color.White, selectedColor) >= 3.2f) {
        Color.White
    } else {
        Color(0xFF0A111A)
    }

    fun updateFromHsv(newH: Float, newS: Float, newV: Float) {
        hue = newH.coerceIn(0f, 360f)
        sat = newS.coerceIn(0f, 1f)
        value = newV.coerceIn(0f, 1f)
        val c = DynamicColorEngine.hsvToColor(hue, sat, value)
        hexInput = DynamicColorEngine.colorToHex(c).removePrefix("#")
        val bucket = (hue / 14f).roundToInt() + (sat * 8f).roundToInt() * 30 + (value * 8f).roundToInt() * 300
        if (bucket != lastDetentBucket) {
            lastDetentBucket = bucket
            hapticEngine?.perform(GrafenoHapticEvent.SLIDER_DETENT, visualConfig)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = visualConfig.glassSurfaceTint,
        contentColor = visualConfig.inkPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(selectedColor, companionColor)))
                            .border(1.5.dp, visualConfig.inkPrimary.copy(alpha = 0.25f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = onSelected,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column {
                        Text(
                            text = target.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = visualConfig.inkPrimary,
                        )
                        Text(
                            text = target.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = visualConfig.inkSecondary,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar selector de color",
                        tint = visualConfig.inkSecondary,
                    )
                }
            }

            // Dual preview + WCAG contrast badge
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = visualConfig.subtleSurfaceFill,
                border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 58.dp, height = 30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (target == HexPickerTarget.PRIMARY) {
                                        Brush.linearGradient(listOf(selectedColor, companionColor))
                                    } else {
                                        Brush.linearGradient(listOf(companionColor, selectedColor))
                                    },
                                ),
                        )
                        Column {
                            Text(
                                text = resolvedHex,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = selectedColor,
                            )
                            Text(
                                text = if (isLowContrast) {
                                    "Contraste bajo (${String.format(java.util.Locale.US, "%.1f", surfaceContrast)}:1)"
                                } else {
                                    "Contraste óptimo (${String.format(java.util.Locale.US, "%.1f", surfaceContrast)}:1)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLowContrast) visualConfig.amberAccent else visualConfig.emeraldAccent,
                            )
                        }
                    }

                    if (isLowContrast) {
                        OutlinedButton(
                            onClick = {
                                val adjusted = DynamicColorEngine.suggestReadableContrast(
                                    color = selectedColor,
                                    isLight = visualConfig.isLight,
                                )
                                val adjHsv = DynamicColorEngine.rgbToHsv(adjusted)
                                updateFromHsv(adjHsv.first, adjHsv.second, adjHsv.third)
                            },
                            border = BorderStroke(1.dp, visualConfig.amberAccent.copy(alpha = 0.55f)),
                            modifier = Modifier.sizeIn(minHeight = 40.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = visualConfig.amberAccent,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Mejorar",
                                style = MaterialTheme.typography.labelSmall,
                                color = visualConfig.amberAccent,
                            )
                        }
                    }
                }
            }

            // 2K GPU Saturation/Value spectrum pad
            val pureHueColor = remember(hue) { DynamicColorEngine.hsvToColor(hue, 1f, 1f) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, visualConfig.subtleBorderColor, RoundedCornerShape(16.dp))
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val newS = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val newV = 1f - (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                            updateFromHsv(hue, newS, newV)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val newS = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val newV = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                            updateFromHsv(hue, newS, newV)
                        }
                    }
                    .testTag("hex_picker_sv_pad"),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.White, pureHueColor),
                        ),
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black),
                        ),
                    )
                    val cx = sat * size.width
                    val cy = (1f - value) * size.height
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.55f),
                        radius = 11.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 3.dp.toPx()),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 9.5.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }

            // Hue rainbow bar
            val rainbowColors = remember {
                listOf(
                    Color(0xFFFF0000),
                    Color(0xFFFFFF00),
                    Color(0xFF00FF00),
                    Color(0xFF00FFFF),
                    Color(0xFF0000FF),
                    Color(0xFFFF00FF),
                    Color(0xFFFF0000),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .clip(CircleShape)
                    .border(1.dp, visualConfig.subtleBorderColor, CircleShape)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val newH = ((offset.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
                            updateFromHsv(newH, sat, value)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val newH = ((change.position.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
                            updateFromHsv(newH, sat, value)
                        }
                    }
                    .testTag("hex_picker_hue_bar"),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(rainbowColors),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    )
                    val thumbX = ((hue / 360f).coerceIn(0f, 1f) * size.width)
                        .coerceIn(12.dp.toPx(), (size.width - 12.dp.toPx()).coerceAtLeast(12.dp.toPx()))
                    drawCircle(
                        color = Color.White,
                        radius = 11.dp.toPx(),
                        center = Offset(thumbX, size.height / 2f),
                    )
                    drawCircle(
                        color = pureHueColor,
                        radius = 7.dp.toPx(),
                        center = Offset(thumbX, size.height / 2f),
                    )
                }
            }

            // Direct #RRGGBB code field
            val isHexValid = hexInput.length == 6 && hexInput.all { it in '0'..'9' || it in 'A'..'F' }
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    val filtered = raw.uppercase()
                        .removePrefix("#")
                        .filter { it in '0'..'9' || it in 'A'..'F' }
                        .take(6)
                    hexInput = filtered
                    if (filtered.length == 6) {
                        DynamicColorEngine.parseHexColorOrNull("#$filtered")?.let { parsed ->
                            val hsv = DynamicColorEngine.rgbToHsv(parsed)
                            hue = hsv.first
                            sat = hsv.second
                            value = hsv.third
                            hapticEngine?.perform(GrafenoHapticEvent.SLIDER_DETENT, visualConfig)
                        }
                    }
                },
                label = { Text("Código hexadecimal (#RRGGBB)") },
                prefix = {
                    Text(
                        text = "#",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = selectedColor,
                    )
                },
                singleLine = true,
                isError = hexInput.isNotEmpty() && !isHexValid,
                supportingText = {
                    Text(
                        text = if (isHexValid) {
                            "Código válido • Vista previa lista para aplicar"
                        } else {
                            "Ingresa 6 caracteres hexadecimales (ej. 35C5F4 o FF2E93)"
                        },
                    )
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        if (isHexValid) {
                            hapticEngine?.perform(GrafenoHapticEvent.ACCENT_APPLY, visualConfig)
                            onApplyHex("#$hexInput")
                        }
                    },
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = selectedColor,
                    unfocusedBorderColor = visualConfig.subtleBorderColor,
                    focusedLabelColor = selectedColor,
                    cursorColor = selectedColor,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hex_color_input_field"),
            )

            // Recent / curated HEX swatches
            if (recentHexColors.isNotEmpty()) {
                Text(
                    text = "Códigos recientes",
                    style = MaterialTheme.typography.labelMedium,
                    color = visualConfig.inkSecondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    recentHexColors.forEach { recentHex ->
                        val swatchColor = DynamicColorEngine.parseHexColor(recentHex, selectedColor)
                        val isMatch = recentHex.equals(resolvedHex, ignoreCase = true)
                        Surface(
                            modifier = Modifier
                                .sizeIn(minHeight = 40.dp)
                                .clip(CircleShape)
                                .clickable {
                                    val hsv = DynamicColorEngine.rgbToHsv(swatchColor)
                                    updateFromHsv(hsv.first, hsv.second, hsv.third)
                                },
                            shape = CircleShape,
                            color = if (isMatch) swatchColor.copy(alpha = 0.18f) else visualConfig.subtleSurfaceFill,
                            border = BorderStroke(
                                width = if (isMatch) 1.5.dp else 1.dp,
                                color = if (isMatch) swatchColor else visualConfig.subtleBorderColor,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor),
                                )
                                Text(
                                    text = recentHex,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = visualConfig.inkPrimary,
                                )
                            }
                        }
                    }
                }
            }

            // Confirm CTA
            Button(
                onClick = {
                    val finalHex = if (isHexValid) "#$hexInput" else resolvedHex
                    hapticEngine?.perform(GrafenoHapticEvent.ACCENT_APPLY, visualConfig)
                    onApplyHex(finalHex)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = selectedColor,
                    contentColor = onSelected,
                ),
                shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp)
                    .grafenoPrismaticTapRipple(cornerRadius = visualConfig.buttonCornerRadiusDp.dp)
                    .testTag("apply_custom_hex_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Aplicar color $resolvedHex",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}
