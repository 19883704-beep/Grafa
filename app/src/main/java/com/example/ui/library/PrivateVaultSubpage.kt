package com.example.ui.library

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.core.model.VideoItem
import com.example.core.util.FormatUtils
import com.example.core.util.PrivateVaultAuthenticator
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GrafenoEnhancedIcon
import com.example.ui.theme.LocalGrafenoVisualConfig

@Composable
internal fun PrivateVaultSubpage(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
    onPlayVideo: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor
    val availability = remember(context) { PrivateVaultAuthenticator.checkAvailability(context) }
    var authFeedback by remember { mutableStateOf<String?>(null) }

    val unlockTitle = stringResource(R.string.vault_unlock_title)
    val unlockSubtitle = stringResource(R.string.vault_unlock_subtitle)
    val unavailableMsg = stringResource(R.string.vault_unavailable_error)
    val noCredentialMsg = stringResource(R.string.vault_no_credential_error)

    SubpageHeader(title = stringResource(R.string.vault_title), onBack = onBack)

    SettingsSectionCard(title = stringResource(R.string.vault_subtitle)) {
        SettingSwitchRow(
            title = stringResource(R.string.vault_secure_screen_title),
            subtitle = stringResource(R.string.vault_secure_screen_subtitle),
            checked = state.settings.secureScreenInPrivateVault,
            accent = accent,
            onCheckedChange = viewModel::updateSecureScreenInPrivateVault,
            testTag = "switch_vault_secure_screen",
        )
    }

    if (!state.isPrivateVaultUnlocked) {
        FrostedGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vault_locked_card"),
            shape = RoundedCornerShape(visualConfig.cardCornerRadiusDp.dp),
            containerAlpha = 0.64f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    GrafenoEnhancedIcon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Text(
                    text = unlockTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = visualConfig.inkPrimary,
                )
                Text(
                    text = unlockSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = visualConfig.inkSecondary,
                )

                val statusWarning = when {
                    !authFeedback.isNullOrBlank() -> authFeedback
                    availability == PrivateVaultAuthenticator.CredentialAvailability.NONE_ENROLLED -> noCredentialMsg
                    availability == PrivateVaultAuthenticator.CredentialAvailability.UNAVAILABLE -> unavailableMsg
                    else -> null
                }
                if (!statusWarning.isNullOrBlank()) {
                    RuleNoticeBanner(
                        text = statusWarning,
                        isLockNotice = true,
                        modifier = Modifier.testTag("vault_auth_warning"),
                    )
                }

                Button(
                    onClick = {
                        authFeedback = null
                        if (activity == null) {
                            authFeedback = unavailableMsg
                        } else {
                            PrivateVaultAuthenticator.authenticate(
                                activity = activity,
                                title = unlockTitle,
                                subtitle = unlockSubtitle,
                                unavailableMessage = unavailableMsg,
                                noCredentialMessage = noCredentialMsg,
                                onSuccess = { viewModel.setPrivateVaultUnlocked(true) },
                                onError = { message -> authFeedback = message },
                            )
                        }
                    },
                    enabled = availability == PrivateVaultAuthenticator.CredentialAvailability.AVAILABLE,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("vault_unlock_button"),
                    shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = visualConfig.onAccentColor,
                    ),
                ) {
                    GrafenoEnhancedIcon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.vault_unlock_button),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    } else {
        SettingsSectionCard(
            title = "Contenido protegido (${state.privateVaultVideos.size})",
        ) {
            OutlinedButton(
                onClick = { viewModel.setPrivateVaultUnlocked(false) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("vault_lock_now_button"),
                shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
            ) {
                GrafenoEnhancedIcon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Bloquear bóveda ahora", color = visualConfig.inkPrimary)
            }

            if (state.privateVaultVideos.isEmpty()) {
                Text(
                    text = stringResource(R.string.vault_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = visualConfig.inkSecondary,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .testTag("vault_empty_text"),
                )
            } else {
                state.privateVaultVideos.forEachIndexed { index, item ->
                    PrivateVaultVideoRow(
                        item = item,
                        index = index,
                        accent = accent,
                        onPlay = { onPlayVideo(item.uri) },
                        onRemoveFromVault = { viewModel.setVideoPrivateVault(item.uri, false) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivateVaultVideoRow(
    item: VideoItem,
    index: Int,
    accent: androidx.compose.ui.graphics.Color,
    onPlay: () -> Unit,
    onRemoveFromVault: () -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    FrostedGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vault_item_card_$index"),
        shape = RoundedCornerShape(14.dp),
        containerAlpha = 0.56f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(100.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp)),
                ) {
                    PosterArtwork(
                        thumbnailPath = item.thumbnailPath,
                        posterRemoteUrl = item.posterRemoteUrl,
                        accentColorArgb = item.accentColorArgb,
                        contentDescription = item.title,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = visualConfig.inkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildList {
                        add(item.resolutionLabel)
                        if (item.durationMs > 0L) add(FormatUtils.formatDuration(item.durationMs))
                        add(item.containerFormat)
                    }.joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = visualConfig.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onPlay,
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = 48.dp)
                        .testTag("vault_play_$index"),
                    shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = visualConfig.onAccentColor,
                    ),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reproducir", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRemoveFromVault,
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = 48.dp)
                        .testTag("vault_remove_$index"),
                    shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                    border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = visualConfig.inkPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.vault_move_out),
                        color = visualConfig.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? {
    return when (this) {
        is FragmentActivity -> this
        is ContextWrapper -> baseContext.findFragmentActivity()
        else -> null
    }
}
