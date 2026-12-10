package com.example.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.core.model.MediaCategory
import com.example.core.util.UriSecurityValidator
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GrafenoEnhancedIcon
import com.example.ui.theme.LocalGrafenoVisualConfig

@Composable
internal fun HttpsStreamDialog(
    onDismiss: () -> Unit,
    onAddStream: (
        rawUrl: String,
        customTitle: String?,
        category: MediaCategory,
        onError: (String) -> Unit,
    ) -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor

    var urlText by remember { mutableStateOf("") }
    var titleText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(MediaCategory.MOVIES) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val invalidMessage = stringResource(R.string.https_stream_invalid)
    val isPreviewValid = remember(urlText) {
        urlText.isBlank() || UriSecurityValidator.sanitizeOptionalHttpsStreamUrl(urlText) != null
    }

    Dialog(onDismissRequest = onDismiss) {
        BackHandler(onBack = onDismiss)
        FrostedGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("https_stream_dialog"),
            shape = RoundedCornerShape(24.dp),
            containerAlpha = 0.88f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.16f),
                    ) {
                        GrafenoEnhancedIcon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(22.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.https_stream_dialog_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = visualConfig.inkPrimary,
                    )
                }

                OutlinedTextField(
                    value = urlText,
                    onValueChange = {
                        urlText = it
                        errorMessage = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("https_stream_url_input"),
                    label = { Text(stringResource(R.string.https_stream_url_label)) },
                    placeholder = { Text("https://ejemplo.com/video.mp4") },
                    singleLine = true,
                    isError = !isPreviewValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = visualConfig.subtleBorderColor,
                        focusedTextColor = visualConfig.inkPrimary,
                        unfocusedTextColor = visualConfig.inkPrimary,
                        focusedLabelColor = accent,
                        unfocusedLabelColor = visualConfig.inkSecondary,
                    ),
                    shape = RoundedCornerShape(14.dp),
                )

                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("https_stream_title_input"),
                    label = { Text(stringResource(R.string.https_stream_name_label)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = visualConfig.subtleBorderColor,
                        focusedTextColor = visualConfig.inkPrimary,
                        unfocusedTextColor = visualConfig.inkPrimary,
                        focusedLabelColor = accent,
                        unfocusedLabelColor = visualConfig.inkSecondary,
                    ),
                    shape = RoundedCornerShape(14.dp),
                )

                SegmentedOptionRow(
                    options = listOf(MediaCategory.MOVIES, MediaCategory.SERIES, MediaCategory.ANIME),
                    selected = selectedCategory,
                    labelOf = { it.label },
                    onSelect = { selectedCategory = it },
                    tagPrefix = "https_stream_category",
                )

                val displayError = errorMessage ?: if (!isPreviewValid) invalidMessage else null
                if (!displayError.isNullOrBlank()) {
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.labelSmall,
                        color = visualConfig.coralAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(visualConfig.coralAccent.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("https_stream_error"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp)
                            .testTag("https_stream_cancel_button"),
                        shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                        border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
                    ) {
                        Text(stringResource(R.string.cd_back), color = visualConfig.inkPrimary)
                    }
                    Button(
                        onClick = {
                            if (UriSecurityValidator.sanitizeOptionalHttpsStreamUrl(urlText) == null) {
                                errorMessage = invalidMessage
                            } else {
                                onAddStream(
                                    urlText.trim(),
                                    titleText.trim().takeIf { it.isNotBlank() },
                                    selectedCategory,
                                ) { err -> errorMessage = err }
                            }
                        },
                        enabled = urlText.isNotBlank(),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("https_stream_submit_button"),
                        shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = visualConfig.onAccentColor,
                        ),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.https_stream_add_action), maxLines = 1)
                    }
                }
            }
        }
    }
}
