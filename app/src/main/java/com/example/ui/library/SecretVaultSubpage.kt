package com.example.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.EasterEggHomeFilter
import com.example.core.model.EasterEggId
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GrafenoEnhancedIcon
import com.example.ui.theme.LocalGrafenoVisualConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SecretVaultSubpage(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
    onBack: () -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor
    val unlockedMap = state.settings.unlockedEasterEggs
    val totalEggs = EasterEggId.entries.size
    val unlockedCount = unlockedMap.size
    val progress = (unlockedCount.toFloat() / totalEggs.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    SubpageHeader(title = "Bóveda Secreta", onBack = onBack)

    FrostedGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(visualConfig.cardCornerRadiusDp.dp),
        containerAlpha = 0.66f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(visualConfig.amberAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        GrafenoEnhancedIcon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Bóveda Secreta",
                            tint = visualConfig.amberAccent,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Archivo de Secretos Grafeno",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = visualConfig.inkPrimary,
                        )
                        Text(
                            text = "Cada hallazgo permanece guardado y configurable aquí",
                            style = MaterialTheme.typography.labelSmall,
                            color = visualConfig.inkSecondary,
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = visualConfig.amberAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, visualConfig.amberAccent.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = "$unlockedCount / $totalEggs",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = visualConfig.amberAccent,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("vault_progress_badge"),
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = visualConfig.amberAccent,
                trackColor = visualConfig.trackSubtle,
            )
        }
    }

    EasterEggId.entries.forEach { egg ->
        val unlockedAtMs = unlockedMap[egg]
        val isUnlocked = unlockedAtMs != null
        VaultEggCard(
            egg = egg,
            isUnlocked = isUnlocked,
            unlockedAtMs = unlockedAtMs ?: 0L,
            state = state,
            viewModel = viewModel,
            accent = accent,
        )
    }
}

@Composable
private fun VaultEggCard(
    egg: EasterEggId,
    isUnlocked: Boolean,
    unlockedAtMs: Long,
    state: LibraryUiState,
    viewModel: LibraryViewModel,
    accent: Color,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val settings = state.settings
    val dateFormatter = remember { SimpleDateFormat("dd MMM • HH:mm", Locale.getDefault()) }

    val eggIcon = when (egg) {
        EasterEggId.PROJECTOR_35MM -> Icons.Rounded.MovieFilter
        EasterEggId.DIRECTORS_CUT_HUD -> Icons.Rounded.Equalizer
        EasterEggId.TERMINAL_NOIR_MATRIX -> Icons.Rounded.Terminal
        EasterEggId.CINE_ORACLE -> Icons.Rounded.Casino
        EasterEggId.CINEPHILE_PASSPORT -> Icons.Rounded.VerifiedUser
        EasterEggId.PRISM_OVERDRIVE_VAULT -> Icons.Rounded.AutoAwesome
    }

    FrostedGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vault_egg_card_${egg.name.lowercase()}"),
        shape = RoundedCornerShape(visualConfig.cardCornerRadiusDp.dp),
        containerAlpha = if (isUnlocked) 0.62f else 0.46f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isUnlocked) accent.copy(alpha = 0.16f) else visualConfig.subtleSurfaceFill,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    GrafenoEnhancedIcon(
                        imageVector = if (isUnlocked) eggIcon else Icons.Rounded.Lock,
                        contentDescription = if (isUnlocked) egg.title else "Secreto bloqueado",
                        tint = if (isUnlocked) accent else visualConfig.inkTertiary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = egg.code,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isUnlocked) visualConfig.amberAccent else visualConfig.inkTertiary,
                        )
                        Text(
                            text = "• ${egg.areaLabel} • ${egg.category.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = visualConfig.inkTertiary,
                        )
                    }
                    Text(
                        text = if (isUnlocked) egg.title else "Secreto sin descubrir",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isUnlocked) visualConfig.inkPrimary else visualConfig.inkSecondary,
                    )
                }

                Icon(
                    imageVector = if (isUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (isUnlocked) visualConfig.emeraldAccent else visualConfig.inkTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }

            if (!isUnlocked) {
                Text(
                    text = "Pista: ${egg.crypticHint}",
                    style = MaterialTheme.typography.bodySmall,
                    color = visualConfig.inkSecondary,
                )
            } else {
                if (unlockedAtMs > 0L) {
                    Text(
                        text = "Descubierto el ${dateFormatter.format(Date(unlockedAtMs))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = visualConfig.emeraldAccent,
                    )
                }
                Text(
                    text = egg.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = visualConfig.inkPrimary,
                )
                Surface(
                    color = visualConfig.subtleSurfaceFill,
                    border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Activación: ${egg.activationRule}",
                            style = MaterialTheme.typography.labelSmall,
                            color = visualConfig.inkSecondary,
                        )
                        Text(
                            text = "Alcance: ${egg.scopeDescription}",
                            style = MaterialTheme.typography.labelSmall,
                            color = visualConfig.inkTertiary,
                        )
                    }
                }

                when (egg) {
                    EasterEggId.PROJECTOR_35MM -> {
                        SettingSwitchRow(
                            title = "Proyector 35mm en el reproductor",
                            subtitle = "Activa grano de haluro de plata, viñeta cálida y pulsos de obturador a 24 fps",
                            checked = settings.easterEggProjector35mm,
                            accent = accent,
                            onCheckedChange = viewModel::toggleProjector35mmFromVault,
                            testTag = "vault_switch_projector_35mm",
                        )
                    }

                    EasterEggId.DIRECTORS_CUT_HUD -> {
                        SettingSwitchRow(
                            title = "Monitor Director's Cut & Espectro PCM",
                            subtitle = "Muestra telemetría broadcast y 12 bandas de audio en tiempo real al reproducir",
                            checked = settings.easterEggDirectorsCutHud,
                            accent = accent,
                            onCheckedChange = viewModel::toggleDirectorsCutHudFromVault,
                            testTag = "vault_switch_directors_hud",
                        )
                    }

                    EasterEggId.TERMINAL_NOIR_MATRIX -> {
                        Text(
                            text = "Filtro visual en Inicio y Series",
                            style = MaterialTheme.typography.bodySmall,
                            color = visualConfig.inkSecondary,
                        )
                        SegmentedOptionRow(
                            options = EasterEggHomeFilter.entries,
                            selected = settings.easterEggHomeFilter,
                            labelOf = { it.label },
                            onSelect = viewModel::setHomeFilterFromVault,
                            tagPrefix = "vault_home_filter",
                        )
                    }

                    EasterEggId.CINE_ORACLE -> {
                        OutlinedButton(
                            onClick = { viewModel.triggerCineOracle(fromShake = false) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("vault_invoke_oracle_button"),
                            shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                        ) {
                            GrafenoEnhancedIcon(Icons.Rounded.Casino, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Invocar Cine-Oráculo ahora", color = accent, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    EasterEggId.CINEPHILE_PASSPORT -> {
                        Button(
                            onClick = viewModel::openCinephilePassportFromVault,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("vault_open_passport_button"),
                            shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = visualConfig.onAccentColor),
                        ) {
                            GrafenoEnhancedIcon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Abrir Pasaporte de Cineasta")
                        }
                    }

                    EasterEggId.PRISM_OVERDRIVE_VAULT -> {
                        SettingSwitchRow(
                            title = "Prism Overdrive 2K+",
                            subtitle = "Halo de dispersión cromática 120 Hz en tarjetas translúcidas y píldoras flotantes",
                            checked = settings.easterEggPrismOverdrive,
                            accent = visualConfig.amberAccent,
                            onCheckedChange = viewModel::togglePrismOverdriveFromVault,
                            testTag = "vault_switch_prism_overdrive",
                        )
                    }
                }
            }
        }
    }
}
