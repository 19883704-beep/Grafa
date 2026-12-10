package com.example.ui.library

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.core.model.BottomBarStyle
import com.example.core.model.CardDensityMode
import com.example.core.model.FrameRateMatchMode
import com.example.core.model.HeroBannerStyle
import com.example.core.model.RefreshRatePolicy
import com.example.core.model.SettingRuleKey
import com.example.ui.theme.LocalGrafenoVisualConfig

@Composable
internal fun LayoutDisplaySubpage(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
    onBack: () -> Unit,
) {
    val resolved = state.resolvedSettings
    val raw = resolved.raw
    val effective = resolved.effective
    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor

    SubpageHeader(title = "Diseño y pantalla", onBack = onBack)

    SettingsSectionCard(title = "Distribución de inicio y navegación") {
        Text("Portada destacada en Inicio", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = HeroBannerStyle.entries,
            selected = raw.heroBannerStyle,
            labelOf = { it.label },
            onSelect = viewModel::updateHeroBannerStyle,
            tagPrefix = "hero_style",
        )

        Text("Estilo de barra de navegación", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = BottomBarStyle.entries,
            selected = raw.bottomBarStyle,
            labelOf = { it.label },
            onSelect = viewModel::updateBottomBarStyle,
            tagPrefix = "bottom_bar_style",
        )
    }

    SettingsSectionCard(title = "Rejilla y tarjetas") {
        Text("Densidad de tarjetas", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = CardDensityMode.entries,
            selected = raw.cardDensity,
            labelOf = { it.label },
            onSelect = viewModel::updateCardDensity,
            tagPrefix = "card_density",
        )

        Text("Columnas en rejilla", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = listOf(0, 2, 3, 4),
            selected = raw.gridColumnOverride,
            labelOf = { if (it == 0) "Automático" else "$it col" },
            onSelect = viewModel::updateGridColumnOverride,
            tagPrefix = "grid_cols",
        )

        SettingSwitchRow(
            title = "Barra de progreso en pósters",
            subtitle = "Muestra avance de reproducción debajo de cada tarjeta",
            checked = effective.showPosterProgressBars,
            accent = accent,
            onCheckedChange = viewModel::updateShowPosterProgressBars,
            testTag = "switch_poster_progress",
        )

        SettingSwitchRow(
            title = "Insignias de calidad y progreso",
            subtitle = "Muestra etiquetas como 4K, 1080p o episodio en las portadas",
            checked = effective.showPosterBadges,
            accent = accent,
            onCheckedChange = viewModel::updateShowPosterBadges,
            testTag = "switch_poster_badges",
        )
    }

    SettingsSectionCard(title = "Pantalla y tasa de refresco") {
        Text("Tasa de refresco", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = RefreshRatePolicy.entries,
            selected = effective.refreshRatePolicy,
            labelOf = { it.label },
            onSelect = viewModel::updateRefreshRatePolicy,
            enabled = resolved.isEnabled(SettingRuleKey.REFRESH_RATE),
            ruleReason = resolved.reason(SettingRuleKey.REFRESH_RATE),
            tagPrefix = "refresh_rate",
        )

        Text("Sincronización de Hz al contenido", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = FrameRateMatchMode.entries,
            selected = effective.frameRateMatchMode,
            labelOf = { it.label },
            onSelect = viewModel::updateFrameRateMatchMode,
            enabled = resolved.isEnabled(SettingRuleKey.FRAME_RATE_MATCH),
            ruleReason = resolved.reason(SettingRuleKey.FRAME_RATE_MATCH) ?: effective.frameRateMatchMode.subtitle,
            tagPrefix = "frame_rate_match",
        )
    }
}
