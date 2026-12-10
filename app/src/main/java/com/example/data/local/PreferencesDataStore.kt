package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.AccentSpecialEffectMode
import com.example.core.model.AiMetadataMode
import com.example.core.model.AmbientEffectLevel
import com.example.core.model.AnimationCurvePreset
import com.example.core.model.AnimationExtravaganceLevel
import com.example.core.model.AnimationSpeedPreset
import com.example.core.model.AppBackdropMode
import com.example.core.model.AppFontPreset
import com.example.core.model.AppFontWeightPreset
import com.example.core.model.AppThemePolarity
import com.example.core.model.AudioChannelMixMode
import com.example.core.model.BottomBarStyle
import com.example.core.model.BufferProfile
import com.example.core.model.CardDensityMode
import com.example.core.model.CardSelectionEffect
import com.example.core.model.DecoderPreference
import com.example.core.model.DeviceLiveTelemetry
import com.example.core.model.DynamicColorHarmonyMode
import com.example.core.model.EasterEggHomeFilter
import com.example.core.model.EasterEggId
import com.example.core.model.FrameRateMatchMode
import com.example.core.model.GeminiFreeModel
import com.example.core.model.GlobalAccentPreset
import com.example.core.model.HapticIntensityLevel
import com.example.core.model.HeroBannerStyle
import com.example.core.model.LoadingAnimationStyle
import com.example.core.model.MetadataLanguagePreference
import com.example.core.model.MetadataNetworkProfile
import com.example.core.model.MotionProfile
import com.example.core.model.OfflineSubtitleLanguage
import com.example.core.model.PageTransitionType
import com.example.core.model.PlayerOrientationMode
import com.example.core.model.RefreshRatePolicy
import com.example.core.model.RenderQualityProfile
import com.example.core.model.ResolvedPlayerSettings
import com.example.core.model.ResourcePowerMode
import com.example.core.model.ResumePolicy
import com.example.core.model.SeekPrecisionMode
import com.example.core.model.SettingsPolicyResolver
import com.example.core.model.SortOption
import com.example.core.model.SubtitleBackgroundMode
import com.example.core.model.SubtitleColorPreset
import com.example.core.model.SubtitleEdgeStyle
import com.example.core.model.SubtitleFontStyle
import com.example.core.model.SubtitleStylePreset
import com.example.core.model.SubtitleVerticalPosition
import com.example.core.model.TactileFeedbackMode
import com.example.core.model.ThumbnailQualityMode
import com.example.core.model.TransitionStyle
import com.example.core.model.UserPlayerSettings
import com.example.core.model.VideoAspectMode
import com.example.core.model.VisualThemePreset
import com.example.core.model.WindowOpenStyle
import com.example.core.util.ApiKeyCipher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

import java.io.File

private val Context.grafenoPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "grafeno_settings",
)

class PreferencesDataStore(private val context: Context) {
    init {
        migrateLegacyDataStoreFileIfNeeded(context)
    }
    private object Keys {
        val ACTIVE_VISUAL_PRESET = stringPreferencesKey("active_visual_preset")
        val LOCK_THEME_POLARITY = booleanPreferencesKey("lock_theme_polarity_on_preset")
        val LOCK_ACCENT = booleanPreferencesKey("lock_accent_on_preset")
        val LOCK_MOTION = booleanPreferencesKey("lock_motion_on_preset")

        val THEME_POLARITY = stringPreferencesKey("theme_polarity")
        val BACKDROP_MODE = stringPreferencesKey("backdrop_mode")
        val BACKDROP_INTENSITY = floatPreferencesKey("backdrop_intensity")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val ENABLE_DUAL_PALETTE = booleanPreferencesKey("enable_dual_palette")
        val SECONDARY_ACCENT_PRESET = stringPreferencesKey("secondary_accent_preset")
        val CUSTOM_PRIMARY_HEX = stringPreferencesKey("custom_primary_accent_hex")
        val CUSTOM_SECONDARY_HEX = stringPreferencesKey("custom_secondary_accent_hex")
        val RECENT_CUSTOM_HEX = stringPreferencesKey("recent_custom_hex_colors")
        val DYNAMIC_HARMONY_MODE = stringPreferencesKey("dynamic_harmony_mode")
        val ENABLE_DUAL_ALIVE_FLOW = booleanPreferencesKey("enable_dual_alive_flow")
        val ACCENT_SPECIAL_EFFECT_MODE = stringPreferencesKey("accent_special_effect_mode")

        val GLASS_CARD_OPACITY = floatPreferencesKey("glass_card_opacity")
        val GLASS_BLUR_DP = intPreferencesKey("glass_blur_dp")
        val GLASS_BLUR = floatPreferencesKey("glass_blur_intensity")
        val SHOW_SPECULAR_HIGHLIGHT = booleanPreferencesKey("show_glass_specular_highlight")
        val GLASS_SPECULAR_INTENSITY = floatPreferencesKey("glass_specular_intensity")
        val GLASS_BORDER_OPACITY = floatPreferencesKey("glass_border_opacity")
        val GLASS_BORDER_WIDTH_DP = floatPreferencesKey("glass_border_width_dp")
        val GLASS_SHADOW_INTENSITY = floatPreferencesKey("glass_shadow_intensity")
        val AMBIENT_GLOW_INTENSITY = floatPreferencesKey("ambient_glow_intensity")
        val HALO_ONLY_ON_SELECTED = booleanPreferencesKey("halo_only_on_selected")
        val LIQUID_GLASS_INTENSITY = floatPreferencesKey("liquid_glass_intensity")
        val MATTE_INTENSITY = floatPreferencesKey("matte_intensity")

        val POSTER_RADIUS = intPreferencesKey("poster_corner_radius_dp")
        val CARD_CORNER_RADIUS_DP = intPreferencesKey("card_corner_radius_dp")
        val BUTTON_CORNER_RADIUS_DP = intPreferencesKey("button_corner_radius_dp")
        val WINDOW_CORNER_RADIUS_DP = intPreferencesKey("window_corner_radius_dp")
        val CONTROL_CORNER_RADIUS_DP = intPreferencesKey("control_corner_radius_dp")

        val FONT_PRESET = stringPreferencesKey("font_preset")
        val FONT_WEIGHT_PRESET = stringPreferencesKey("font_weight_preset")
        val UI_TEXT_SCALE = floatPreferencesKey("ui_text_scale")

        val MOTION_PROFILE = stringPreferencesKey("motion_profile")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val ANIM_SPEED_PRESET = stringPreferencesKey("animation_speed_preset")
        val ANIMATION_SPEED_SCALE = floatPreferencesKey("animation_speed_scale")
        val PAGE_TRANSITION_TYPE = stringPreferencesKey("page_transition_type")
        val TRANSITION_STYLE = stringPreferencesKey("transition_style")
        val ANIMATION_CURVE = stringPreferencesKey("animation_curve")
        val CARD_SELECTION_EFFECT = stringPreferencesKey("card_selection_effect")
        val AMBIENT_EFFECT_LEVEL = stringPreferencesKey("ambient_effect_level")
        val TACTILE_FEEDBACK_MODE = stringPreferencesKey("tactile_feedback_mode")
        val HAPTIC_INTENSITY_LEVEL = stringPreferencesKey("haptic_intensity_level")
        val LOADING_ANIMATION_STYLE = stringPreferencesKey("loading_animation_style")
        val WINDOW_OPEN_STYLE = stringPreferencesKey("window_open_style")

        val HERO_BANNER_STYLE = stringPreferencesKey("hero_banner_style")
        val BOTTOM_BAR_STYLE = stringPreferencesKey("bottom_bar_style")
        val CARD_DENSITY = stringPreferencesKey("card_density")
        val GRID_COLUMNS = intPreferencesKey("grid_column_override")
        val SHOW_PROGRESS_BARS = booleanPreferencesKey("show_poster_progress_bars")
        val SHOW_POSTER_BADGES = booleanPreferencesKey("show_poster_badges")

        val RENDER_QUALITY_PROFILE = stringPreferencesKey("render_quality_profile")
        val ENABLE_MAX_RENDER_MODE = booleanPreferencesKey("enable_max_render_mode")
        val ENABLE_AUTO_THERMAL = booleanPreferencesKey("enable_auto_thermal")
        val ENABLE_ICON_QUALITY_ENHANCEMENT = booleanPreferencesKey("enable_icon_quality_enhancement")
        val ENABLE_GPU_SHADERS = booleanPreferencesKey("enable_gpu_shaders")
        val ANIMATION_EXTRAVAGANCE = stringPreferencesKey("animation_extravagance")

        val RESOURCE_POWER_MODE = stringPreferencesKey("resource_power_mode")
        val DECODER_PREF = stringPreferencesKey("decoder_preference")
        val SOFTWARE_DECODER_FALLBACK = booleanPreferencesKey("enable_software_decoder_fallback")
        val BUFFER_PROFILE = stringPreferencesKey("buffer_profile")
        val REFRESH_RATE_POLICY = stringPreferencesKey("refresh_rate_policy")
        val FRAME_RATE_MATCH = stringPreferencesKey("frame_rate_match_mode")
        val SEEK_PRECISION_MODE = stringPreferencesKey("seek_precision_mode")
        val VIDEO_TUNNELING = booleanPreferencesKey("enable_video_tunneling")
        val AUDIO_OFFLOAD = booleanPreferencesKey("enable_audio_offload")
        val THUMBNAIL_QUALITY_MODE = stringPreferencesKey("thumbnail_quality_mode")
        val MAX_THUMBNAIL_CACHE_MB = intPreferencesKey("max_thumbnail_cache_mb")
        val PAUSE_THUMBS_DURING_PLAYBACK = booleanPreferencesKey("pause_thumbnails_during_playback")

        val SEEK_STEP = intPreferencesKey("seek_step_seconds")
        val DOUBLE_TAP_SEEK = booleanPreferencesKey("enable_double_tap_seek")
        val CENTER_DOUBLE_TAP_PLAY_PAUSE = booleanPreferencesKey("enable_center_double_tap_play_pause")
        val HOLD_SPEED_GESTURE = booleanPreferencesKey("enable_hold_speed_gesture")
        val HOLD_SPEED_MULTIPLIER = floatPreferencesKey("hold_speed_multiplier")
        val PINCH_TO_ZOOM = booleanPreferencesKey("enable_pinch_to_zoom")
        val GESTURE_BRIGHTNESS = booleanPreferencesKey("enable_brightness_gesture")
        val GESTURE_VOLUME = booleanPreferencesKey("enable_volume_gesture")
        val GESTURE_SEEK_DRAG = booleanPreferencesKey("enable_seek_drag_gesture")
        val SEEK_SENSITIVITY = floatPreferencesKey("seek_gesture_sensitivity")
        val GESTURE_EDGE_GUARD = booleanPreferencesKey("enable_gesture_edge_guard")
        val PLAYER_HAPTICS = booleanPreferencesKey("enable_player_haptics")
        val HUD_AUTO_HIDE_MS = longPreferencesKey("hud_auto_hide_ms")
        val ORIENTATION_MODE = stringPreferencesKey("orientation_mode")
        val RESUME_POLICY = stringPreferencesKey("resume_policy")
        val DEFAULT_ASPECT_MODE = stringPreferencesKey("default_aspect_mode")
        val REMEMBER_LAST_BRIGHTNESS = booleanPreferencesKey("remember_last_brightness")
        val SAVED_PLAYER_BRIGHTNESS = floatPreferencesKey("saved_player_brightness")
        val REQUIRE_LONG_PRESS_UNLOCK = booleanPreferencesKey("require_long_press_to_unlock")
        val AUTO_HIDE_LOCK_PILL = booleanPreferencesKey("auto_hide_lock_pill")
        val USE_GLOBAL_ACCENT_PLAYER = booleanPreferencesKey("use_global_accent_in_player")
        val AUTO_PLAY_NEXT_EPISODE = booleanPreferencesKey("auto_play_next_episode")
        val REMEMBER_SPEED_PER_VIDEO = booleanPreferencesKey("remember_speed_per_video")
        val AUTO_ENTER_PIP_ON_LEAVE = booleanPreferencesKey("auto_enter_pip_on_leave")
        val ALLOW_BACKGROUND_AUDIO_PLAYBACK = booleanPreferencesKey("allow_background_audio_playback")
        val SECURE_SCREEN_IN_PRIVATE_VAULT = booleanPreferencesKey("secure_screen_in_private_vault")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val SUB_SCALE = floatPreferencesKey("subtitle_text_scale")
        val SUB_BACKDROP = floatPreferencesKey("subtitle_backdrop_opacity")
        val SUB_STYLE_PRESET = stringPreferencesKey("subtitle_style_preset")
        val SUB_COLOR_PRESET = stringPreferencesKey("subtitle_color_preset")
        val SUB_FONT_STYLE = stringPreferencesKey("subtitle_font_style")
        val SUB_BACKGROUND_MODE = stringPreferencesKey("subtitle_background_mode")
        val SUB_EDGE_STYLE = stringPreferencesKey("subtitle_edge_style")
        val SUB_VERTICAL_POSITION = stringPreferencesKey("subtitle_vertical_position")
        val SUB_BOTTOM_MARGIN_DP = intPreferencesKey("subtitle_bottom_margin_dp")
        val SUB_DUAL_LINE_MODE = booleanPreferencesKey("subtitle_dual_line_mode")
        val AUDIO_CHANNEL_MIX_MODE = stringPreferencesKey("audio_channel_mix_mode")
        val AUDIO_DIALOGUE_BOOST = booleanPreferencesKey("audio_dialogue_boost")
        val AUDIO_NIGHT_MODE_DRC = booleanPreferencesKey("audio_night_mode_drc")
        val PREFER_HDR_SURFACE_VIEW = booleanPreferencesKey("prefer_hdr_surface_view")
        val OFFLINE_SUB_SOURCE_LANG = stringPreferencesKey("offline_sub_source_lang")
        val OFFLINE_SUB_TARGET_LANG = stringPreferencesKey("offline_sub_target_lang")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")

        val ENABLE_DEMO_VIDEO = booleanPreferencesKey("enable_demo_video")
        val DEFAULT_CATALOG_SORT = stringPreferencesKey("default_catalog_sort")
        val SCAN_MEDIASTORE_VIDEOS = booleanPreferencesKey("scan_mediastore_videos")
        val MIN_VIDEO_DURATION_SEC = intPreferencesKey("min_video_duration_seconds")
        val AUTO_SCAN_ON_LAUNCH = booleanPreferencesKey("auto_scan_on_launch")

        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL_ID = stringPreferencesKey("gemini_model_id")
        val AI_METADATA_MODE = stringPreferencesKey("ai_metadata_mode")
        val VISUAL_FRAME_FALLBACK = booleanPreferencesKey("enable_visual_frame_fallback")
        val SOURCE_ANILIST = booleanPreferencesKey("enable_anilist_source")
        val SOURCE_JIKAN = booleanPreferencesKey("enable_jikan_source")
        val SOURCE_TVMAZE = booleanPreferencesKey("enable_tvmaze_source")
        val SOURCE_OPEN_MOVIE = booleanPreferencesKey("enable_open_movie_source")
        val SOURCE_WIKIPEDIA_ES = booleanPreferencesKey("enable_wikipedia_es_source")
        val METADATA_LANGUAGE_PREF = stringPreferencesKey("metadata_language_preference")
        val METADATA_MIN_CONFIDENCE = floatPreferencesKey("metadata_min_confidence")
        val METADATA_NETWORK_PROFILE = stringPreferencesKey("metadata_network_profile")
        val MAX_AI_CALLS_PER_BATCH = intPreferencesKey("max_ai_calls_per_batch")
        val PROTECT_EDITED_METADATA = booleanPreferencesKey("protect_edited_metadata")
        val SYNC_NFO_SIDECAR = booleanPreferencesKey("sync_nfo_sidecar_files")
        val AUTO_IDENTIFY_ON_SCAN = booleanPreferencesKey("auto_identify_on_scan")

        val UNLOCKED_EASTER_EGGS = stringPreferencesKey("unlocked_easter_eggs_v1")
        val EE_PROJECTOR_35MM = booleanPreferencesKey("ee_projector_35mm")
        val EE_DIRECTORS_CUT_HUD = booleanPreferencesKey("ee_directors_cut_hud")
        val EE_HOME_FILTER = stringPreferencesKey("ee_home_filter")
        val EE_PRISM_OVERDRIVE = booleanPreferencesKey("ee_prism_overdrive")

        val ERROR_LOGGING_AUTHORIZED = booleanPreferencesKey("error_logging_authorized")
        val AUTO_SELF_HEAL_ENABLED = booleanPreferencesKey("auto_self_heal_enabled")
    }

    val geminiKeyInvalidated: Flow<Boolean> = context.grafenoPrefsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            val raw = prefs[Keys.GEMINI_API_KEY] ?: ""
            raw.isNotBlank() && ApiKeyCipher.decryptWithStatus(raw).keystoreInvalidated
        }

    suspend fun migrateLegacyPlaintextGeminiKeyIfNeeded() {
        context.grafenoPrefsDataStore.edit { prefs ->
            val stored = prefs[Keys.GEMINI_API_KEY] ?: return@edit
            if (stored.isBlank()) return@edit
            val status = ApiKeyCipher.decryptWithStatus(stored)
            if (status.isLegacyPlaintext && status.key.isNotBlank()) {
                val reEncrypted = ApiKeyCipher.encrypt(status.key)
                if (reEncrypted.isNotBlank()) {
                    prefs[Keys.GEMINI_API_KEY] = reEncrypted
                }
            }
        }
    }

    val settings: Flow<UserPlayerSettings> = context.grafenoPrefsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            val backdrop = migrateBackdropMode(prefs[Keys.BACKDROP_MODE])
            val inferredPolarity = if (backdrop.isLight) AppThemePolarity.LIGHT else AppThemePolarity.DARK
            val blurDp = prefs[Keys.GLASS_BLUR_DP]
                ?: ((prefs[Keys.GLASS_BLUR] ?: 1.0f) * 18f).toInt().coerceIn(0, 24)
            val cardOpacity = (prefs[Keys.GLASS_CARD_OPACITY] ?: 0.84f).coerceIn(0.30f, 1.0f)
            val specular = prefs[Keys.SHOW_SPECULAR_HIGHLIGHT] ?: true
            val cardRadius = prefs[Keys.CARD_CORNER_RADIUS_DP] ?: prefs[Keys.POSTER_RADIUS] ?: 20

            UserPlayerSettings(
                activeVisualPreset = migrateVisualPreset(
                    raw = prefs[Keys.ACTIVE_VISUAL_PRESET],
                    cardOpacity = cardOpacity,
                    blurDp = blurDp,
                    specular = specular,
                ),
                lockThemePolarityOnPreset = prefs[Keys.LOCK_THEME_POLARITY] ?: false,
                lockAccentOnPreset = prefs[Keys.LOCK_ACCENT] ?: false,
                lockMotionOnPreset = prefs[Keys.LOCK_MOTION] ?: false,

                themePolarity = enumOrDefault(prefs[Keys.THEME_POLARITY], inferredPolarity),
                backdropMode = backdrop,
                backdropIntensity = (prefs[Keys.BACKDROP_INTENSITY] ?: 0.68f).coerceIn(0f, 1f),
                accentPreset = enumOrDefault(prefs[Keys.ACCENT_PRESET], GlobalAccentPreset.GLACIAL_CYAN),
                enableDualPalette = prefs[Keys.ENABLE_DUAL_PALETTE] ?: true,
                secondaryAccentPreset = when (val rawSec = prefs[Keys.SECONDARY_ACCENT_PRESET]) {
                    "AUTO_HARMONIC" -> null
                    null -> GlobalAccentPreset.ELECTRIC_VIOLET
                    else -> enumOrNull<GlobalAccentPreset>(rawSec) ?: GlobalAccentPreset.ELECTRIC_VIOLET
                },
                customPrimaryAccentHex = sanitizeHexString(prefs[Keys.CUSTOM_PRIMARY_HEX], "#35C5F4"),
                customSecondaryAccentHex = sanitizeHexString(prefs[Keys.CUSTOM_SECONDARY_HEX], "#A855F7"),
                recentCustomHexColors = parseRecentHexList(prefs[Keys.RECENT_CUSTOM_HEX]),
                dynamicHarmonyMode = enumOrDefault(
                    prefs[Keys.DYNAMIC_HARMONY_MODE],
                    DynamicColorHarmonyMode.SPLIT_COMPLEMENTARY,
                ),
                enableDualAliveFlow = prefs[Keys.ENABLE_DUAL_ALIVE_FLOW] ?: true,
                accentSpecialEffectMode = enumOrDefault(
                    prefs[Keys.ACCENT_SPECIAL_EFFECT_MODE],
                    AccentSpecialEffectMode.FULL_SUITE_2K,
                ),

                glassCardOpacity = cardOpacity,
                glassBlurDp = blurDp,
                glassBlurIntensity = prefs[Keys.GLASS_BLUR] ?: (blurDp / 18f).coerceIn(0f, 1.4f),
                showGlassSpecularHighlight = specular,
                glassSpecularIntensity = (prefs[Keys.GLASS_SPECULAR_INTENSITY] ?: if (specular) 0.65f else 0f).coerceIn(0f, 1f),
                glassBorderOpacity = (prefs[Keys.GLASS_BORDER_OPACITY] ?: 0.24f).coerceIn(0f, 0.50f),
                glassBorderWidthDp = (prefs[Keys.GLASS_BORDER_WIDTH_DP] ?: 1.0f).coerceIn(0f, 2.0f),
                glassShadowIntensity = (prefs[Keys.GLASS_SHADOW_INTENSITY] ?: 0.40f).coerceIn(0f, 1f),
                ambientGlowIntensity = (prefs[Keys.AMBIENT_GLOW_INTENSITY] ?: 0.45f).coerceIn(0f, 1.4f),
                haloOnlyOnSelected = prefs[Keys.HALO_ONLY_ON_SELECTED] ?: false,
                liquidGlassIntensity = (prefs[Keys.LIQUID_GLASS_INTENSITY] ?: 0.78f).coerceIn(0f, 1f),
                matteIntensity = (prefs[Keys.MATTE_INTENSITY] ?: 0.68f).coerceIn(0f, 1f),

                posterCornerRadiusDp = prefs[Keys.POSTER_RADIUS] ?: cardRadius,
                cardCornerRadiusDp = cardRadius,
                buttonCornerRadiusDp = (prefs[Keys.BUTTON_CORNER_RADIUS_DP] ?: 14).coerceIn(4, 28),
                windowCornerRadiusDp = (prefs[Keys.WINDOW_CORNER_RADIUS_DP] ?: 22).coerceIn(8, 32),
                controlCornerRadiusDp = (prefs[Keys.CONTROL_CORNER_RADIUS_DP] ?: 12).coerceIn(4, 24),

                fontPreset = migrateFontPreset(prefs[Keys.FONT_PRESET]),
                fontWeightPreset = enumOrDefault(prefs[Keys.FONT_WEIGHT_PRESET], AppFontWeightPreset.REGULAR),
                uiTextScale = prefs[Keys.UI_TEXT_SCALE] ?: 1.0f,

                motionProfile = enumOrDefault(prefs[Keys.MOTION_PROFILE], MotionProfile.FLUID_120HZ),
                reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
                animationSpeedPreset = enumOrDefault(prefs[Keys.ANIM_SPEED_PRESET], AnimationSpeedPreset.NORMAL_240),
                animationSpeedScale = prefs[Keys.ANIMATION_SPEED_SCALE] ?: 1.0f,
                pageTransitionType = enumOrDefault(prefs[Keys.PAGE_TRANSITION_TYPE], PageTransitionType.SLIDE),
                transitionStyle = enumOrDefault(prefs[Keys.TRANSITION_STYLE], TransitionStyle.SILK_SLIDE),
                animationCurve = migrateAnimationCurve(prefs[Keys.ANIMATION_CURVE]),
                cardSelectionEffect = enumOrDefault(prefs[Keys.CARD_SELECTION_EFFECT], CardSelectionEffect.GLOW_BORDER),
                ambientEffectLevel = enumOrDefault(prefs[Keys.AMBIENT_EFFECT_LEVEL], AmbientEffectLevel.SUBTLE),
                tactileFeedbackMode = enumOrDefault(prefs[Keys.TACTILE_FEEDBACK_MODE], TactileFeedbackMode.SYNCED),
                hapticIntensityLevel = enumOrDefault(prefs[Keys.HAPTIC_INTENSITY_LEVEL], HapticIntensityLevel.BALANCED),
                loadingAnimationStyle = enumOrDefault(prefs[Keys.LOADING_ANIMATION_STYLE], LoadingAnimationStyle.CIRCULAR),
                windowOpenStyle = enumOrDefault(prefs[Keys.WINDOW_OPEN_STYLE], WindowOpenStyle.SLIDE),

                heroBannerStyle = enumOrDefault(prefs[Keys.HERO_BANNER_STYLE], HeroBannerStyle.IMMERSIVE),
                bottomBarStyle = enumOrDefault(prefs[Keys.BOTTOM_BAR_STYLE], BottomBarStyle.FLOATING_PILL),
                cardDensity = enumOrDefault(prefs[Keys.CARD_DENSITY], CardDensityMode.BALANCED),
                gridColumnOverride = prefs[Keys.GRID_COLUMNS] ?: 0,
                showPosterProgressBars = prefs[Keys.SHOW_PROGRESS_BARS] ?: true,
                showPosterBadges = prefs[Keys.SHOW_POSTER_BADGES] ?: true,

                renderQualityProfile = enumOrDefault(prefs[Keys.RENDER_QUALITY_PROFILE], RenderQualityProfile.AUTO),
                enableMaxRenderMode = prefs[Keys.ENABLE_MAX_RENDER_MODE] ?: false,
                enableAutoThermal = prefs[Keys.ENABLE_AUTO_THERMAL] ?: true,
                enableIconQualityEnhancement = prefs[Keys.ENABLE_ICON_QUALITY_ENHANCEMENT] ?: false,
                enableGpuShaders = prefs[Keys.ENABLE_GPU_SHADERS] ?: true,
                animationExtravagance = enumOrDefault(prefs[Keys.ANIMATION_EXTRAVAGANCE], AnimationExtravaganceLevel.ELEGANT),

                resourcePowerMode = enumOrDefault(prefs[Keys.RESOURCE_POWER_MODE], ResourcePowerMode.BALANCED),
                decoderPreference = enumOrDefault(prefs[Keys.DECODER_PREF], DecoderPreference.AUTO_HARDWARE_FIRST),
                enableSoftwareDecoderFallback = prefs[Keys.SOFTWARE_DECODER_FALLBACK] ?: true,
                bufferProfile = enumOrDefault(prefs[Keys.BUFFER_PROFILE], BufferProfile.BALANCED),
                refreshRatePolicy = enumOrDefault(prefs[Keys.REFRESH_RATE_POLICY], RefreshRatePolicy.MAX_120HZ),
                frameRateMatchMode = enumOrDefault(prefs[Keys.FRAME_RATE_MATCH], FrameRateMatchMode.SEAMLESS_ONLY),
                seekPrecisionMode = enumOrDefault(prefs[Keys.SEEK_PRECISION_MODE], SeekPrecisionMode.FAST_KEYFRAME),
                enableVideoTunneling = prefs[Keys.VIDEO_TUNNELING] ?: false,
                enableAudioOffload = prefs[Keys.AUDIO_OFFLOAD] ?: false,
                thumbnailQualityMode = enumOrDefault(prefs[Keys.THUMBNAIL_QUALITY_MODE], ThumbnailQualityMode.ULTRA_1440P),
                maxThumbnailCacheMb = prefs[Keys.MAX_THUMBNAIL_CACHE_MB] ?: 250,
                pauseThumbnailsDuringPlayback = prefs[Keys.PAUSE_THUMBS_DURING_PLAYBACK] ?: true,

                seekStepSeconds = prefs[Keys.SEEK_STEP] ?: 10,
                enableDoubleTapSeek = prefs[Keys.DOUBLE_TAP_SEEK] ?: true,
                enableCenterDoubleTapPlayPause = prefs[Keys.CENTER_DOUBLE_TAP_PLAY_PAUSE] ?: true,
                enableHoldSpeedGesture = prefs[Keys.HOLD_SPEED_GESTURE] ?: true,
                holdSpeedMultiplier = (prefs[Keys.HOLD_SPEED_MULTIPLIER] ?: 2.0f).coerceIn(1.5f, 2.5f),
                enablePinchToZoom = prefs[Keys.PINCH_TO_ZOOM] ?: true,
                enableBrightnessGesture = prefs[Keys.GESTURE_BRIGHTNESS] ?: true,
                enableVolumeGesture = prefs[Keys.GESTURE_VOLUME] ?: true,
                enableSeekDragGesture = prefs[Keys.GESTURE_SEEK_DRAG] ?: true,
                seekGestureSensitivity = prefs[Keys.SEEK_SENSITIVITY] ?: 1.0f,
                enableGestureEdgeGuard = prefs[Keys.GESTURE_EDGE_GUARD] ?: true,
                enablePlayerHaptics = prefs[Keys.PLAYER_HAPTICS] ?: true,
                hudAutoHideMs = prefs[Keys.HUD_AUTO_HIDE_MS] ?: 3500L,
                orientationMode = enumOrDefault(prefs[Keys.ORIENTATION_MODE], PlayerOrientationMode.LANDSCAPE_LOCK),
                resumePolicy = enumOrDefault(prefs[Keys.RESUME_POLICY], ResumePolicy.CONTINUE_WHERE_LEFT),
                defaultAspectMode = enumOrDefault(prefs[Keys.DEFAULT_ASPECT_MODE], VideoAspectMode.FIT),
                rememberLastBrightness = prefs[Keys.REMEMBER_LAST_BRIGHTNESS] ?: true,
                savedPlayerBrightness = prefs[Keys.SAVED_PLAYER_BRIGHTNESS] ?: -1f,
                requireLongPressToUnlock = prefs[Keys.REQUIRE_LONG_PRESS_UNLOCK] ?: true,
                autoHideLockPill = prefs[Keys.AUTO_HIDE_LOCK_PILL] ?: true,
                useGlobalAccentInPlayer = prefs[Keys.USE_GLOBAL_ACCENT_PLAYER] ?: true,
                autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT_EPISODE] ?: true,
                rememberSpeedPerVideo = prefs[Keys.REMEMBER_SPEED_PER_VIDEO] ?: true,
                autoEnterPipOnLeave = prefs[Keys.AUTO_ENTER_PIP_ON_LEAVE] ?: true,
                allowBackgroundAudioPlayback = prefs[Keys.ALLOW_BACKGROUND_AUDIO_PLAYBACK] ?: true,
                secureScreenInPrivateVault = prefs[Keys.SECURE_SCREEN_IN_PRIVATE_VAULT] ?: true,
                defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
                subtitleTextScale = (prefs[Keys.SUB_SCALE] ?: 1.0f).coerceIn(0.75f, 1.55f),
                subtitleBackdropOpacity = (prefs[Keys.SUB_BACKDROP] ?: 0.58f).coerceIn(0f, 0.90f),
                subtitleStylePreset = enumOrDefault(prefs[Keys.SUB_STYLE_PRESET], SubtitleStylePreset.CINEMA_CLASSIC),
                subtitleColorPreset = enumOrDefault(prefs[Keys.SUB_COLOR_PRESET], SubtitleColorPreset.PURE_WHITE),
                subtitleFontStyle = enumOrDefault(prefs[Keys.SUB_FONT_STYLE], SubtitleFontStyle.MODERN_SANS),
                subtitleBackgroundMode = enumOrDefault(prefs[Keys.SUB_BACKGROUND_MODE], SubtitleBackgroundMode.DARK_BOX),
                subtitleEdgeStyle = enumOrDefault(prefs[Keys.SUB_EDGE_STYLE], SubtitleEdgeStyle.SHADOW_SOFT),
                subtitleVerticalPosition = enumOrDefault(prefs[Keys.SUB_VERTICAL_POSITION], SubtitleVerticalPosition.BOTTOM),
                subtitleBottomMarginDp = (prefs[Keys.SUB_BOTTOM_MARGIN_DP] ?: 24).coerceIn(8, 72),
                subtitleDualLineMode = prefs[Keys.SUB_DUAL_LINE_MODE] ?: false,
                audioChannelMixMode = enumOrDefault(
                    prefs[Keys.AUDIO_CHANNEL_MIX_MODE],
                    AudioChannelMixMode.ORIGINAL,
                ),
                audioDialogueBoost = prefs[Keys.AUDIO_DIALOGUE_BOOST] ?: false,
                audioNightModeDrc = prefs[Keys.AUDIO_NIGHT_MODE_DRC] ?: false,
                preferHdrSurfaceView = prefs[Keys.PREFER_HDR_SURFACE_VIEW] ?: true,
                offlineSubtitleSourceLang = enumOrDefault(
                    prefs[Keys.OFFLINE_SUB_SOURCE_LANG],
                    OfflineSubtitleLanguage.JAPANESE,
                ),
                offlineSubtitleTargetLang = enumOrDefault(
                    prefs[Keys.OFFLINE_SUB_TARGET_LANG],
                    OfflineSubtitleLanguage.SPANISH,
                ).let { if (it.supportsTarget) it else OfflineSubtitleLanguage.SPANISH },
                dailyGoalMinutes = prefs[Keys.DAILY_GOAL_MINUTES] ?: 60,

                enableDemoVideo = prefs[Keys.ENABLE_DEMO_VIDEO] ?: true,
                defaultCatalogSort = enumOrDefault(prefs[Keys.DEFAULT_CATALOG_SORT], SortOption.RECENT),
                scanMediaStoreVideos = prefs[Keys.SCAN_MEDIASTORE_VIDEOS] ?: true,
                minVideoDurationSeconds = prefs[Keys.MIN_VIDEO_DURATION_SEC] ?: 0,
                autoScanOnLaunch = prefs[Keys.AUTO_SCAN_ON_LAUNCH] ?: true,

                geminiApiKey = ApiKeyCipher.decrypt(prefs[Keys.GEMINI_API_KEY] ?: ""),
                geminiModelId = prefs[Keys.GEMINI_MODEL_ID]?.takeIf { it.isNotBlank() }
                    ?: GeminiFreeModel.FLASH_LITE_35.modelId,
                aiMetadataMode = enumOrDefault(prefs[Keys.AI_METADATA_MODE], AiMetadataMode.AUTO_SMART),
                enableVisualFrameFallback = prefs[Keys.VISUAL_FRAME_FALLBACK] ?: true,
                enableAniListSource = prefs[Keys.SOURCE_ANILIST] ?: true,
                enableJikanSource = prefs[Keys.SOURCE_JIKAN] ?: true,
                enableTvMazeSource = prefs[Keys.SOURCE_TVMAZE] ?: true,
                enableOpenMovieSource = prefs[Keys.SOURCE_OPEN_MOVIE] ?: true,
                enableWikipediaEsSource = prefs[Keys.SOURCE_WIKIPEDIA_ES] ?: true,
                metadataLanguagePreference = enumOrDefault(
                    prefs[Keys.METADATA_LANGUAGE_PREF],
                    MetadataLanguagePreference.SPANISH_FIRST,
                ),
                metadataMinConfidence = (prefs[Keys.METADATA_MIN_CONFIDENCE] ?: 0.70f).coerceIn(0.45f, 0.90f),
                metadataNetworkProfile = enumOrDefault(
                    prefs[Keys.METADATA_NETWORK_PROFILE],
                    MetadataNetworkProfile.BALANCED,
                ),
                maxAiCallsPerBatch = (prefs[Keys.MAX_AI_CALLS_PER_BATCH] ?: 15).coerceIn(0, 100),
                protectEditedMetadata = prefs[Keys.PROTECT_EDITED_METADATA] ?: true,
                syncNfoSidecarFiles = prefs[Keys.SYNC_NFO_SIDECAR] ?: true,
                autoIdentifyOnScan = prefs[Keys.AUTO_IDENTIFY_ON_SCAN] ?: false,

                unlockedEasterEggs = parseUnlockedEasterEggs(prefs[Keys.UNLOCKED_EASTER_EGGS]),
                easterEggProjector35mm = prefs[Keys.EE_PROJECTOR_35MM] ?: false,
                easterEggDirectorsCutHud = prefs[Keys.EE_DIRECTORS_CUT_HUD] ?: false,
                easterEggHomeFilter = enumOrDefault(prefs[Keys.EE_HOME_FILTER], EasterEggHomeFilter.NONE),
                easterEggPrismOverdrive = prefs[Keys.EE_PRISM_OVERDRIVE] ?: false,
                errorLoggingAuthorized = prefs[Keys.ERROR_LOGGING_AUTHORIZED] ?: true,
                autoSelfHealEnabled = prefs[Keys.AUTO_SELF_HEAL_ENABLED] ?: true,
            )
        }

    val resolvedSettings: Flow<ResolvedPlayerSettings> = settings.map { SettingsPolicyResolver.resolve(it) }

    fun observeResolvedSettings(
        telemetryFlow: Flow<DeviceLiveTelemetry?>,
        isSystemReduceAnimations: () -> Boolean,
    ): Flow<ResolvedPlayerSettings> {
        return combine(settings, telemetryFlow) { raw, telemetry ->
            SettingsPolicyResolver.resolve(
                raw = raw,
                telemetry = telemetry,
                systemReduceAnimations = isSystemReduceAnimations(),
            )
        }
    }

    // --- Preset locks ---
    suspend fun updateLockThemePolarityOnPreset(locked: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.LOCK_THEME_POLARITY] = locked }
    }

    suspend fun updateLockAccentOnPreset(locked: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.LOCK_ACCENT] = locked }
    }

    suspend fun updateLockMotionOnPreset(locked: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.LOCK_MOTION] = locked }
    }

    // --- Background & Palette ---
    suspend fun updateThemePolarity(polarity: AppThemePolarity) {
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_POLARITY] = polarity.name
            val currentBackdrop = migrateBackdropMode(prefs[Keys.BACKDROP_MODE])
            if (polarity == AppThemePolarity.LIGHT && !currentBackdrop.isLight) {
                prefs[Keys.BACKDROP_MODE] = AppBackdropMode.CRYSTAL_MIST.name
            } else if (polarity == AppThemePolarity.DARK && currentBackdrop == AppBackdropMode.CRYSTAL_MIST) {
                prefs[Keys.BACKDROP_MODE] = AppBackdropMode.DYNAMIC_OBSIDIAN.name
            }
        }
    }

    suspend fun updateBackdropMode(mode: AppBackdropMode) {
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.BACKDROP_MODE] = mode.name
            prefs[Keys.THEME_POLARITY] = if (mode.isLight) AppThemePolarity.LIGHT.name else AppThemePolarity.DARK.name
        }
    }

    suspend fun updateBackdropIntensity(intensity: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.BACKDROP_INTENSITY] = intensity.coerceIn(0f, 1f) }
    }

    suspend fun updateAccentPreset(preset: GlobalAccentPreset) {
        context.grafenoPrefsDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun updateEnableDualPalette(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.ENABLE_DUAL_PALETTE] = enabled }
    }

    suspend fun updateSecondaryAccentPreset(preset: GlobalAccentPreset?) {
        context.grafenoPrefsDataStore.edit { prefs ->
            if (preset == null) {
                prefs[Keys.SECONDARY_ACCENT_PRESET] = "AUTO_HARMONIC"
            } else {
                prefs[Keys.SECONDARY_ACCENT_PRESET] = preset.name
            }
        }
    }

    suspend fun updateCustomPrimaryAccentHex(hex: String) {
        val clean = sanitizeHexString(hex, "#35C5F4")
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_PRIMARY_HEX] = clean
            prefs[Keys.ACCENT_PRESET] = GlobalAccentPreset.CUSTOM_HEX.name
            val currentRecent = parseRecentHexList(prefs[Keys.RECENT_CUSTOM_HEX])
            val updatedRecent = (listOf(clean) + currentRecent.filterNot { it.equals(clean, ignoreCase = true) }).take(8)
            prefs[Keys.RECENT_CUSTOM_HEX] = updatedRecent.joinToString(",")
        }
    }

    suspend fun updateCustomSecondaryAccentHex(hex: String) {
        val clean = sanitizeHexString(hex, "#A855F7")
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_SECONDARY_HEX] = clean
            prefs[Keys.SECONDARY_ACCENT_PRESET] = GlobalAccentPreset.CUSTOM_HEX.name
            prefs[Keys.ENABLE_DUAL_PALETTE] = true
            val currentRecent = parseRecentHexList(prefs[Keys.RECENT_CUSTOM_HEX])
            val updatedRecent = (listOf(clean) + currentRecent.filterNot { it.equals(clean, ignoreCase = true) }).take(8)
            prefs[Keys.RECENT_CUSTOM_HEX] = updatedRecent.joinToString(",")
        }
    }

    suspend fun updateDynamicHarmonyMode(mode: DynamicColorHarmonyMode) {
        context.grafenoPrefsDataStore.edit { it[Keys.DYNAMIC_HARMONY_MODE] = mode.name }
    }

    suspend fun updateEnableDualAliveFlow(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.ENABLE_DUAL_ALIVE_FLOW] = enabled }
    }

    suspend fun updateAccentSpecialEffectMode(mode: AccentSpecialEffectMode) {
        context.grafenoPrefsDataStore.edit { it[Keys.ACCENT_SPECIAL_EFFECT_MODE] = mode.name }
    }

    // --- Material & Halos ---
    suspend fun updateGlassBlurDp(dp: Int) {
        val clamped = dp.coerceIn(0, 24)
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.GLASS_BLUR_DP] = clamped
            prefs[Keys.GLASS_BLUR] = (clamped / 18f).coerceIn(0f, 1.4f)
        }
    }

    suspend fun updateGlassBlurIntensity(intensity: Float) {
        val clamped = intensity.coerceIn(0f, 1.4f)
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.GLASS_BLUR] = clamped
            prefs[Keys.GLASS_BLUR_DP] = (clamped * 18f).toInt().coerceIn(0, 24)
        }
    }

    suspend fun updateGlassCardOpacity(opacity: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.GLASS_CARD_OPACITY] = opacity.coerceIn(0.30f, 1.0f) }
    }

    suspend fun updateGlassBorderOpacity(opacity: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.GLASS_BORDER_OPACITY] = opacity.coerceIn(0f, 0.50f) }
    }

    suspend fun updateGlassBorderWidthDp(widthDp: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.GLASS_BORDER_WIDTH_DP] = widthDp.coerceIn(0f, 2.0f) }
    }

    suspend fun updateGlassShadowIntensity(intensity: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.GLASS_SHADOW_INTENSITY] = intensity.coerceIn(0f, 1f) }
    }

    suspend fun updateShowGlassSpecularHighlight(show: Boolean) {
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.SHOW_SPECULAR_HIGHLIGHT] = show
            prefs[Keys.GLASS_SPECULAR_INTENSITY] = if (show) 0.70f else 0f
        }
    }

    suspend fun updateGlassSpecularIntensity(intensity: Float) {
        val clamped = intensity.coerceIn(0f, 1f)
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.GLASS_SPECULAR_INTENSITY] = clamped
            prefs[Keys.SHOW_SPECULAR_HIGHLIGHT] = clamped > 0.04f
        }
    }

    suspend fun updateAmbientGlowIntensity(intensity: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.AMBIENT_GLOW_INTENSITY] = intensity.coerceIn(0f, 1.4f) }
    }

    suspend fun updateHaloOnlyOnSelected(onlySelected: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.HALO_ONLY_ON_SELECTED] = onlySelected }
    }

    suspend fun updateLiquidGlassIntensity(intensity: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.LIQUID_GLASS_INTENSITY] = intensity.coerceIn(0f, 1f) }
    }

    suspend fun updateMatteIntensity(intensity: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.MATTE_INTENSITY] = intensity.coerceIn(0f, 1f) }
    }

    // --- Curvature & Geometry ---
    suspend fun updateAllCornerRadiiPreset(dp: Int) {
        val clamped = dp.coerceIn(6, 28)
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.CARD_CORNER_RADIUS_DP] = clamped
            prefs[Keys.POSTER_RADIUS] = clamped
            prefs[Keys.BUTTON_CORNER_RADIUS_DP] = (clamped - 4).coerceIn(6, 24)
            prefs[Keys.WINDOW_CORNER_RADIUS_DP] = (clamped + 2).coerceIn(10, 28)
            prefs[Keys.CONTROL_CORNER_RADIUS_DP] = (clamped - 6).coerceIn(6, 20)
        }
    }

    suspend fun updatePosterCornerRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(6, 28)
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.POSTER_RADIUS] = clamped
            prefs[Keys.CARD_CORNER_RADIUS_DP] = clamped
        }
    }

    suspend fun updateCardCornerRadiusDp(radiusDp: Int) {
        val clamped = radiusDp.coerceIn(6, 28)
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.CARD_CORNER_RADIUS_DP] = clamped
            prefs[Keys.POSTER_RADIUS] = clamped
        }
    }

    suspend fun updateButtonCornerRadiusDp(radiusDp: Int) {
        context.grafenoPrefsDataStore.edit { it[Keys.BUTTON_CORNER_RADIUS_DP] = radiusDp.coerceIn(4, 28) }
    }

    suspend fun updateWindowCornerRadiusDp(radiusDp: Int) {
        context.grafenoPrefsDataStore.edit { it[Keys.WINDOW_CORNER_RADIUS_DP] = radiusDp.coerceIn(8, 32) }
    }

    suspend fun updateControlCornerRadiusDp(radiusDp: Int) {
        context.grafenoPrefsDataStore.edit { it[Keys.CONTROL_CORNER_RADIUS_DP] = radiusDp.coerceIn(4, 24) }
    }

    // --- Typography ---
    suspend fun updateFontPreset(preset: AppFontPreset) {
        context.grafenoPrefsDataStore.edit { it[Keys.FONT_PRESET] = preset.name }
    }

    suspend fun updateFontWeightPreset(weight: AppFontWeightPreset) {
        context.grafenoPrefsDataStore.edit { it[Keys.FONT_WEIGHT_PRESET] = weight.name }
    }

    suspend fun updateUiTextScale(scale: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.UI_TEXT_SCALE] = scale.coerceIn(0.85f, 1.20f) }
    }

    // --- Animations & Transitions ---
    suspend fun updateMotionProfile(profile: MotionProfile) {
        context.grafenoPrefsDataStore.edit { it[Keys.MOTION_PROFILE] = profile.name }
    }

    suspend fun updateReduceMotion(reduce: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.REDUCE_MOTION] = reduce }
    }

    suspend fun updateAnimationSpeedPreset(preset: AnimationSpeedPreset) {
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.ANIM_SPEED_PRESET] = preset.name
            prefs[Keys.ANIMATION_SPEED_SCALE] = preset.speedScale
        }
    }

    suspend fun updateAnimationSpeedScale(scale: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.ANIMATION_SPEED_SCALE] = scale.coerceIn(0.5f, 1.8f) }
    }

    suspend fun updatePageTransitionType(type: PageTransitionType) {
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.PAGE_TRANSITION_TYPE] = type.name
            prefs[Keys.TRANSITION_STYLE] = when (type) {
                PageTransitionType.SLIDE -> TransitionStyle.SILK_SLIDE.name
                PageTransitionType.FADE -> TransitionStyle.CROSSFADE_PURE.name
                PageTransitionType.SCALE -> TransitionStyle.IRIS_SCALE.name
                PageTransitionType.NONE -> TransitionStyle.CROSSFADE_PURE.name
            }
        }
    }

    suspend fun updateTransitionStyle(style: TransitionStyle) {
        context.grafenoPrefsDataStore.edit { it[Keys.TRANSITION_STYLE] = style.name }
    }

    suspend fun updateAnimationCurve(curve: AnimationCurvePreset) {
        context.grafenoPrefsDataStore.edit { it[Keys.ANIMATION_CURVE] = curve.name }
    }

    suspend fun updateCardSelectionEffect(effect: CardSelectionEffect) {
        context.grafenoPrefsDataStore.edit { it[Keys.CARD_SELECTION_EFFECT] = effect.name }
    }

    suspend fun updateAmbientEffectLevel(level: AmbientEffectLevel) {
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.AMBIENT_EFFECT_LEVEL] = level.name
            prefs[Keys.AMBIENT_GLOW_INTENSITY] = level.multiplier
        }
    }

    suspend fun updateTactileFeedbackMode(mode: TactileFeedbackMode) {
        context.grafenoPrefsDataStore.edit { it[Keys.TACTILE_FEEDBACK_MODE] = mode.name }
    }

    suspend fun updateHapticIntensityLevel(level: HapticIntensityLevel) {
        context.grafenoPrefsDataStore.edit { it[Keys.HAPTIC_INTENSITY_LEVEL] = level.name }
    }

    suspend fun updateLoadingAnimationStyle(style: LoadingAnimationStyle) {
        context.grafenoPrefsDataStore.edit { it[Keys.LOADING_ANIMATION_STYLE] = style.name }
    }

    suspend fun updateWindowOpenStyle(style: WindowOpenStyle) {
        context.grafenoPrefsDataStore.edit { it[Keys.WINDOW_OPEN_STYLE] = style.name }
    }

    // --- Quick Visual Style Application (respects optional lock switches) ---
    suspend fun applyVisualThemePreset(preset: VisualThemePreset) {
        context.grafenoPrefsDataStore.edit { prefs ->
            val lockPolarity = prefs[Keys.LOCK_THEME_POLARITY] ?: false
            val lockAccent = prefs[Keys.LOCK_ACCENT] ?: false
            val lockMotion = prefs[Keys.LOCK_MOTION] ?: false

            prefs[Keys.ACTIVE_VISUAL_PRESET] = preset.name

            if (!lockPolarity) {
                if (preset.adaptivePolarity) {
                    val currentBackdrop = migrateBackdropMode(prefs[Keys.BACKDROP_MODE])
                    val inferredPolarity = if (currentBackdrop.isLight) AppThemePolarity.LIGHT else AppThemePolarity.DARK
                    val activePolarity = enumOrDefault(prefs[Keys.THEME_POLARITY], inferredPolarity)
                    prefs[Keys.THEME_POLARITY] = activePolarity.name
                    prefs[Keys.BACKDROP_MODE] = if (activePolarity.isLight) {
                        AppBackdropMode.CRYSTAL_MIST.name
                    } else {
                        AppBackdropMode.DYNAMIC_OBSIDIAN.name
                    }
                } else {
                    prefs[Keys.THEME_POLARITY] = preset.themePolarity.name
                    prefs[Keys.BACKDROP_MODE] = preset.backdropMode.name
                }
            }

            if (!lockAccent) {
                prefs[Keys.ACCENT_PRESET] = preset.primaryAccent.name
                prefs[Keys.ENABLE_DUAL_PALETTE] = preset.enableDualPalette
                val secondary = preset.secondaryAccent
                if (secondary != null) {
                    prefs[Keys.SECONDARY_ACCENT_PRESET] = secondary.name
                } else {
                    prefs.remove(Keys.SECONDARY_ACCENT_PRESET)
                }
            }

            // Material & geometry
            prefs[Keys.GLASS_CARD_OPACITY] = preset.cardOpacity
            prefs[Keys.GLASS_BLUR_DP] = preset.blurDp
            prefs[Keys.GLASS_BLUR] = (preset.blurDp / 18f).coerceIn(0f, 1.4f)
            prefs[Keys.GLASS_BORDER_OPACITY] = preset.borderOpacity
            prefs[Keys.GLASS_BORDER_WIDTH_DP] = preset.borderThicknessDp
            prefs[Keys.GLASS_SHADOW_INTENSITY] = preset.shadowIntensity
            prefs[Keys.SHOW_SPECULAR_HIGHLIGHT] = preset.specularHighlight
            prefs[Keys.GLASS_SPECULAR_INTENSITY] = if (preset.specularHighlight) 0.70f else 0f
            prefs[Keys.AMBIENT_GLOW_INTENSITY] = preset.ambientGlow
            prefs[Keys.HALO_ONLY_ON_SELECTED] = preset.haloOnlyOnSelected
            prefs[Keys.AMBIENT_EFFECT_LEVEL] = preset.ambientEffectLevel.name

            // Curvature & Typography
            prefs[Keys.CARD_CORNER_RADIUS_DP] = preset.cornerRadiusDp
            prefs[Keys.POSTER_RADIUS] = preset.cornerRadiusDp
            prefs[Keys.BUTTON_CORNER_RADIUS_DP] = (preset.cornerRadiusDp - 4).coerceIn(6, 24)
            prefs[Keys.WINDOW_CORNER_RADIUS_DP] = (preset.cornerRadiusDp + 2).coerceIn(10, 28)
            prefs[Keys.CONTROL_CORNER_RADIUS_DP] = (preset.cornerRadiusDp - 6).coerceIn(6, 20)
            prefs[Keys.FONT_PRESET] = preset.fontPreset.name
            prefs[Keys.FONT_WEIGHT_PRESET] = preset.fontWeightPreset.name

            if (!lockMotion) {
                prefs[Keys.REDUCE_MOTION] = false
                prefs[Keys.MOTION_PROFILE] = MotionProfile.FLUID_120HZ.name
                prefs[Keys.ANIM_SPEED_PRESET] = preset.animSpeedPreset.name
                prefs[Keys.ANIMATION_SPEED_SCALE] = preset.animSpeedPreset.speedScale
                prefs[Keys.PAGE_TRANSITION_TYPE] = preset.pageTransitionType.name
                prefs[Keys.TRANSITION_STYLE] = preset.transitionStyle.name
                prefs[Keys.ANIMATION_CURVE] = preset.animationCurve.name
                prefs[Keys.CARD_SELECTION_EFFECT] = preset.cardSelectionEffect.name
                prefs[Keys.WINDOW_OPEN_STYLE] = preset.windowOpenStyle.name
            }
        }
    }

    // --- Layout & Display ---
    suspend fun updateHeroBannerStyle(style: HeroBannerStyle) {
        context.grafenoPrefsDataStore.edit { it[Keys.HERO_BANNER_STYLE] = style.name }
    }

    suspend fun updateBottomBarStyle(style: BottomBarStyle) {
        context.grafenoPrefsDataStore.edit { it[Keys.BOTTOM_BAR_STYLE] = style.name }
    }

    suspend fun updateCardDensity(density: CardDensityMode) {
        context.grafenoPrefsDataStore.edit { it[Keys.CARD_DENSITY] = density.name }
    }

    suspend fun updateGridColumnOverride(columns: Int) {
        context.grafenoPrefsDataStore.edit { it[Keys.GRID_COLUMNS] = columns.coerceIn(0, 4) }
    }

    suspend fun updateShowPosterProgressBars(show: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.SHOW_PROGRESS_BARS] = show }
    }

    suspend fun updateShowPosterBadges(show: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.SHOW_POSTER_BADGES] = show }
    }

    // --- Engine & Render Quality ---
    suspend fun updateRenderQualityProfile(profile: RenderQualityProfile) {
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.RENDER_QUALITY_PROFILE] = profile.name
            when (profile) {
                RenderQualityProfile.AUTO -> {
                    prefs[Keys.THUMBNAIL_QUALITY_MODE] = ThumbnailQualityMode.ULTRA_1440P.name
                    prefs[Keys.ANIMATION_EXTRAVAGANCE] = AnimationExtravaganceLevel.ELEGANT.name
                    prefs[Keys.ENABLE_GPU_SHADERS] = true
                }
                RenderQualityProfile.HIGH -> {
                    prefs[Keys.ENABLE_MAX_RENDER_MODE] = false
                    prefs[Keys.THUMBNAIL_QUALITY_MODE] = ThumbnailQualityMode.ULTRA_1440P.name
                    prefs[Keys.ANIMATION_EXTRAVAGANCE] = AnimationExtravaganceLevel.ELEGANT.name
                    prefs[Keys.ENABLE_GPU_SHADERS] = true
                    prefs[Keys.MOTION_PROFILE] = MotionProfile.FLUID_120HZ.name
                    prefs[Keys.REFRESH_RATE_POLICY] = RefreshRatePolicy.MAX_120HZ.name
                    prefs[Keys.RESOURCE_POWER_MODE] = ResourcePowerMode.HIGH_PERFORMANCE.name
                }
                RenderQualityProfile.MEDIUM -> {
                    prefs[Keys.ENABLE_MAX_RENDER_MODE] = false
                    prefs[Keys.THUMBNAIL_QUALITY_MODE] = ThumbnailQualityMode.HIGH_960P.name
                    prefs[Keys.ANIMATION_EXTRAVAGANCE] = AnimationExtravaganceLevel.SUBTLE.name
                    prefs[Keys.RESOURCE_POWER_MODE] = ResourcePowerMode.BALANCED.name
                    prefs[Keys.REFRESH_RATE_POLICY] = RefreshRatePolicy.SYSTEM_AUTO.name
                }
                RenderQualityProfile.LOW -> {
                    prefs[Keys.ENABLE_MAX_RENDER_MODE] = false
                    prefs[Keys.THUMBNAIL_QUALITY_MODE] = ThumbnailQualityMode.STANDARD_720P.name
                    prefs[Keys.ANIMATION_EXTRAVAGANCE] = AnimationExtravaganceLevel.MINIMAL.name
                    prefs[Keys.ENABLE_GPU_SHADERS] = false
                    prefs[Keys.ENABLE_ICON_QUALITY_ENHANCEMENT] = false
                    prefs[Keys.MOTION_PROFILE] = MotionProfile.REDUCED.name
                    prefs[Keys.REFRESH_RATE_POLICY] = RefreshRatePolicy.BATTERY_60HZ.name
                    prefs[Keys.RESOURCE_POWER_MODE] = ResourcePowerMode.BATTERY_SAVER.name
                }
            }
        }
    }

    suspend fun updateEnableMaxRenderMode(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.ENABLE_MAX_RENDER_MODE] = enabled
            if (enabled) {
                prefs[Keys.ENABLE_ICON_QUALITY_ENHANCEMENT] = true
                prefs[Keys.ENABLE_GPU_SHADERS] = true
                prefs[Keys.ANIMATION_EXTRAVAGANCE] = AnimationExtravaganceLevel.EXTRAVAGANT.name
                prefs[Keys.THUMBNAIL_QUALITY_MODE] = ThumbnailQualityMode.NATIVE_2160P.name
                prefs[Keys.MOTION_PROFILE] = MotionProfile.FLUID_120HZ.name
                prefs[Keys.REFRESH_RATE_POLICY] = RefreshRatePolicy.MAX_120HZ.name
                prefs[Keys.RESOURCE_POWER_MODE] = ResourcePowerMode.HIGH_PERFORMANCE.name
            }
        }
    }

    suspend fun updateEnableAutoThermal(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.ENABLE_AUTO_THERMAL] = enabled }
    }

    suspend fun updateEnableIconQualityEnhancement(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.ENABLE_ICON_QUALITY_ENHANCEMENT] = enabled }
    }

    suspend fun updateEnableGpuShaders(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.ENABLE_GPU_SHADERS] = enabled }
    }

    suspend fun updateAnimationExtravagance(level: AnimationExtravaganceLevel) {
        context.grafenoPrefsDataStore.edit { it[Keys.ANIMATION_EXTRAVAGANCE] = level.name }
    }

    suspend fun updateResourcePowerMode(mode: ResourcePowerMode) {
        context.grafenoPrefsDataStore.edit { it[Keys.RESOURCE_POWER_MODE] = mode.name }
    }

    suspend fun updateDecoderPreference(preference: DecoderPreference) {
        context.grafenoPrefsDataStore.edit { it[Keys.DECODER_PREF] = preference.name }
    }

    suspend fun updateSoftwareDecoderFallback(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.SOFTWARE_DECODER_FALLBACK] = enabled }
    }

    suspend fun updateBufferProfile(profile: BufferProfile) {
        context.grafenoPrefsDataStore.edit { it[Keys.BUFFER_PROFILE] = profile.name }
    }

    suspend fun updateRefreshRatePolicy(policy: RefreshRatePolicy) {
        context.grafenoPrefsDataStore.edit { it[Keys.REFRESH_RATE_POLICY] = policy.name }
    }

    suspend fun updateFrameRateMatchMode(mode: FrameRateMatchMode) {
        context.grafenoPrefsDataStore.edit { it[Keys.FRAME_RATE_MATCH] = mode.name }
    }

    suspend fun updateSeekPrecisionMode(mode: SeekPrecisionMode) {
        context.grafenoPrefsDataStore.edit { it[Keys.SEEK_PRECISION_MODE] = mode.name }
    }

    suspend fun updateVideoTunneling(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.VIDEO_TUNNELING] = enabled }
    }

    suspend fun updateAudioOffload(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.AUDIO_OFFLOAD] = enabled }
    }

    suspend fun updateThumbnailQualityMode(mode: ThumbnailQualityMode) {
        context.grafenoPrefsDataStore.edit { it[Keys.THUMBNAIL_QUALITY_MODE] = mode.name }
    }

    suspend fun updateMaxThumbnailCacheMb(limitMb: Int) {
        context.grafenoPrefsDataStore.edit { it[Keys.MAX_THUMBNAIL_CACHE_MB] = limitMb.coerceAtLeast(0) }
    }

    suspend fun updatePauseThumbnailsDuringPlayback(paused: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.PAUSE_THUMBS_DURING_PLAYBACK] = paused }
    }

    // --- Player & Gestures ---
    suspend fun updateSeekStepSeconds(seconds: Int) {
        context.grafenoPrefsDataStore.edit { it[Keys.SEEK_STEP] = seconds.coerceIn(5, 60) }
    }

    suspend fun updateDoubleTapSeek(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.DOUBLE_TAP_SEEK] = enabled }
    }

    suspend fun updateCenterDoubleTapPlayPause(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.CENTER_DOUBLE_TAP_PLAY_PAUSE] = enabled }
    }

    suspend fun updateHoldSpeedGesture(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.HOLD_SPEED_GESTURE] = enabled }
    }

    suspend fun updateHoldSpeedMultiplier(multiplier: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.HOLD_SPEED_MULTIPLIER] = multiplier.coerceIn(1.5f, 2.5f) }
    }

    suspend fun updatePinchToZoom(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.PINCH_TO_ZOOM] = enabled }
    }

    suspend fun updateBrightnessGesture(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.GESTURE_BRIGHTNESS] = enabled }
    }

    suspend fun updateVolumeGesture(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.GESTURE_VOLUME] = enabled }
    }

    suspend fun updateSeekDragGesture(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.GESTURE_SEEK_DRAG] = enabled }
    }

    suspend fun updateSeekGestureSensitivity(sensitivity: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.SEEK_SENSITIVITY] = sensitivity.coerceIn(0.5f, 2.0f) }
    }

    suspend fun updateGestureEdgeGuard(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.GESTURE_EDGE_GUARD] = enabled }
    }

    suspend fun updatePlayerHaptics(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.PLAYER_HAPTICS] = enabled }
    }

    suspend fun updateHudAutoHideMs(ms: Long) {
        context.grafenoPrefsDataStore.edit { it[Keys.HUD_AUTO_HIDE_MS] = ms.coerceIn(1500L, 8000L) }
    }

    suspend fun updateOrientationMode(mode: PlayerOrientationMode) {
        context.grafenoPrefsDataStore.edit { it[Keys.ORIENTATION_MODE] = mode.name }
    }

    suspend fun updateResumePolicy(policy: ResumePolicy) {
        context.grafenoPrefsDataStore.edit { it[Keys.RESUME_POLICY] = policy.name }
    }

    suspend fun updateDefaultAspectMode(mode: VideoAspectMode) {
        context.grafenoPrefsDataStore.edit { it[Keys.DEFAULT_ASPECT_MODE] = mode.name }
    }

    suspend fun updateRememberLastBrightness(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.REMEMBER_LAST_BRIGHTNESS] = enabled }
    }

    suspend fun updateSavedPlayerBrightness(level: Float) {
        val sanitized = if (level < 0f) -1f else level.coerceIn(0.02f, 1.0f)
        context.grafenoPrefsDataStore.edit { it[Keys.SAVED_PLAYER_BRIGHTNESS] = sanitized }
    }

    suspend fun updateRequireLongPressToUnlock(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.REQUIRE_LONG_PRESS_UNLOCK] = enabled }
    }

    suspend fun updateAutoHideLockPill(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.AUTO_HIDE_LOCK_PILL] = enabled }
    }

    suspend fun updateUseGlobalAccentInPlayer(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.USE_GLOBAL_ACCENT_PLAYER] = enabled }
    }

    suspend fun updateAutoPlayNextEpisode(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.AUTO_PLAY_NEXT_EPISODE] = enabled }
    }

    suspend fun updateRememberSpeedPerVideo(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.REMEMBER_SPEED_PER_VIDEO] = enabled }
    }

    suspend fun updateAutoEnterPipOnLeave(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.AUTO_ENTER_PIP_ON_LEAVE] = enabled }
    }

    suspend fun updateAllowBackgroundAudioPlayback(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.ALLOW_BACKGROUND_AUDIO_PLAYBACK] = enabled }
    }

    suspend fun updateSecureScreenInPrivateVault(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.SECURE_SCREEN_IN_PRIVATE_VAULT] = enabled }
    }

    suspend fun updateDefaultSpeed(speed: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.25f, 3.0f) }
    }

    suspend fun updateSubtitleScale(scale: Float) {
        context.grafenoPrefsDataStore.edit {
            it[Keys.SUB_SCALE] = scale.coerceIn(0.75f, 1.55f)
            it[Keys.SUB_STYLE_PRESET] = SubtitleStylePreset.CUSTOM.name
        }
    }

    suspend fun updateSubtitleBackdropOpacity(opacity: Float) {
        context.grafenoPrefsDataStore.edit {
            it[Keys.SUB_BACKDROP] = opacity.coerceIn(0f, 0.9f)
            it[Keys.SUB_STYLE_PRESET] = SubtitleStylePreset.CUSTOM.name
        }
    }

    suspend fun applySubtitleStylePreset(preset: SubtitleStylePreset) {
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs[Keys.SUB_STYLE_PRESET] = preset.name
            if (preset != SubtitleStylePreset.CUSTOM) {
                prefs[Keys.SUB_COLOR_PRESET] = preset.color.name
                prefs[Keys.SUB_FONT_STYLE] = preset.font.name
                prefs[Keys.SUB_BACKGROUND_MODE] = preset.backgroundMode.name
                prefs[Keys.SUB_EDGE_STYLE] = preset.edgeStyle.name
                prefs[Keys.SUB_BACKDROP] = preset.backdropOpacity
                prefs[Keys.SUB_SCALE] = preset.textScale
                prefs[Keys.SUB_DUAL_LINE_MODE] = preset.dualLineRecommended
            }
        }
    }

    suspend fun updateSubtitleColorPreset(color: SubtitleColorPreset) {
        context.grafenoPrefsDataStore.edit {
            it[Keys.SUB_COLOR_PRESET] = color.name
            it[Keys.SUB_STYLE_PRESET] = SubtitleStylePreset.CUSTOM.name
        }
    }

    suspend fun updateSubtitleFontStyle(font: SubtitleFontStyle) {
        context.grafenoPrefsDataStore.edit {
            it[Keys.SUB_FONT_STYLE] = font.name
            it[Keys.SUB_STYLE_PRESET] = SubtitleStylePreset.CUSTOM.name
        }
    }

    suspend fun updateSubtitleBackgroundMode(mode: SubtitleBackgroundMode) {
        context.grafenoPrefsDataStore.edit {
            it[Keys.SUB_BACKGROUND_MODE] = mode.name
            if (mode == SubtitleBackgroundMode.NONE) {
                it[Keys.SUB_BACKDROP] = 0f
            } else if ((it[Keys.SUB_BACKDROP] ?: 0f) < 0.25f) {
                it[Keys.SUB_BACKDROP] = 0.56f
            }
            it[Keys.SUB_STYLE_PRESET] = SubtitleStylePreset.CUSTOM.name
        }
    }

    suspend fun updateSubtitleEdgeStyle(edge: SubtitleEdgeStyle) {
        context.grafenoPrefsDataStore.edit {
            it[Keys.SUB_EDGE_STYLE] = edge.name
            it[Keys.SUB_STYLE_PRESET] = SubtitleStylePreset.CUSTOM.name
        }
    }

    suspend fun updateSubtitleVerticalPosition(position: SubtitleVerticalPosition) {
        context.grafenoPrefsDataStore.edit {
            it[Keys.SUB_VERTICAL_POSITION] = position.name
        }
    }

    suspend fun updateSubtitleBottomMarginDp(marginDp: Int) {
        context.grafenoPrefsDataStore.edit {
            it[Keys.SUB_BOTTOM_MARGIN_DP] = marginDp.coerceIn(8, 72)
        }
    }

    suspend fun updateSubtitleDualLineMode(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit {
            it[Keys.SUB_DUAL_LINE_MODE] = enabled
        }
    }

    suspend fun updateAudioChannelMixMode(mode: AudioChannelMixMode) {
        context.grafenoPrefsDataStore.edit { it[Keys.AUDIO_CHANNEL_MIX_MODE] = mode.name }
    }

    suspend fun updateAudioDialogueBoost(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.AUDIO_DIALOGUE_BOOST] = enabled }
    }

    suspend fun updateAudioNightModeDrc(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.AUDIO_NIGHT_MODE_DRC] = enabled }
    }

    suspend fun updatePreferHdrSurfaceView(prefer: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.PREFER_HDR_SURFACE_VIEW] = prefer }
    }

    suspend fun updateOfflineSubtitleSourceLang(lang: OfflineSubtitleLanguage) {
        context.grafenoPrefsDataStore.edit { it[Keys.OFFLINE_SUB_SOURCE_LANG] = lang.name }
    }

    suspend fun updateOfflineSubtitleTargetLang(lang: OfflineSubtitleLanguage) {
        val safe = if (lang.supportsTarget) lang else OfflineSubtitleLanguage.SPANISH
        context.grafenoPrefsDataStore.edit { it[Keys.OFFLINE_SUB_TARGET_LANG] = safe.name }
    }

    suspend fun updateDailyGoalMinutes(minutes: Int) {
        context.grafenoPrefsDataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = minutes.coerceIn(15, 480) }
    }

    // --- Library & AI ---
    suspend fun updateEnableDemoVideo(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.ENABLE_DEMO_VIDEO] = enabled }
    }

    suspend fun updateDefaultCatalogSort(sort: SortOption) {
        context.grafenoPrefsDataStore.edit { it[Keys.DEFAULT_CATALOG_SORT] = sort.name }
    }

    suspend fun updateScanMediaStoreVideos(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.SCAN_MEDIASTORE_VIDEOS] = enabled }
    }

    suspend fun updateMinVideoDurationSeconds(seconds: Int) {
        context.grafenoPrefsDataStore.edit { it[Keys.MIN_VIDEO_DURATION_SEC] = seconds.coerceIn(0, 300) }
    }

    suspend fun updateAutoScanOnLaunch(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.AUTO_SCAN_ON_LAUNCH] = enabled }
    }

    suspend fun updateGeminiApiKey(apiKey: String) {
        val clean = apiKey.trim()
        val stored = if (clean.isBlank()) "" else ApiKeyCipher.encrypt(clean)
        context.grafenoPrefsDataStore.edit { it[Keys.GEMINI_API_KEY] = stored }
    }

    suspend fun updateGeminiModelId(modelId: String) {
        val cleaned = modelId.trim().ifBlank { GeminiFreeModel.FLASH_LITE_35.modelId }
        context.grafenoPrefsDataStore.edit { it[Keys.GEMINI_MODEL_ID] = cleaned }
    }

    suspend fun updateAiMetadataMode(mode: AiMetadataMode) {
        context.grafenoPrefsDataStore.edit { it[Keys.AI_METADATA_MODE] = mode.name }
    }

    suspend fun updateVisualFrameFallback(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.VISUAL_FRAME_FALLBACK] = enabled }
    }

    suspend fun updateAniListSource(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.SOURCE_ANILIST] = enabled }
    }

    suspend fun updateJikanSource(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.SOURCE_JIKAN] = enabled }
    }

    suspend fun updateTvMazeSource(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.SOURCE_TVMAZE] = enabled }
    }

    suspend fun updateOpenMovieSource(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.SOURCE_OPEN_MOVIE] = enabled }
    }

    suspend fun updateWikipediaEsSource(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.SOURCE_WIKIPEDIA_ES] = enabled }
    }

    suspend fun updateMetadataLanguagePreference(pref: MetadataLanguagePreference) {
        context.grafenoPrefsDataStore.edit { it[Keys.METADATA_LANGUAGE_PREF] = pref.name }
    }

    suspend fun updateMetadataMinConfidence(confidence: Float) {
        context.grafenoPrefsDataStore.edit { it[Keys.METADATA_MIN_CONFIDENCE] = confidence.coerceIn(0.45f, 0.90f) }
    }

    suspend fun updateMetadataNetworkProfile(profile: MetadataNetworkProfile) {
        context.grafenoPrefsDataStore.edit { it[Keys.METADATA_NETWORK_PROFILE] = profile.name }
    }

    suspend fun updateMaxAiCallsPerBatch(maxCalls: Int) {
        context.grafenoPrefsDataStore.edit { it[Keys.MAX_AI_CALLS_PER_BATCH] = maxCalls.coerceIn(0, 100) }
    }

    suspend fun updateProtectEditedMetadata(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.PROTECT_EDITED_METADATA] = enabled }
    }

    suspend fun updateSyncNfoSidecarFiles(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.SYNC_NFO_SIDECAR] = enabled }
    }

    suspend fun updateAutoIdentifyOnScan(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.AUTO_IDENTIFY_ON_SCAN] = enabled }
    }

    // --- Bóveda Secreta & Easter Eggs ---
    suspend fun unlockEasterEgg(id: EasterEggId, unlockedAtMs: Long = System.currentTimeMillis()): Boolean {
        var newlyUnlocked = false
        context.grafenoPrefsDataStore.edit { prefs ->
            val current = parseUnlockedEasterEggs(prefs[Keys.UNLOCKED_EASTER_EGGS]).toMutableMap()
            if (!current.containsKey(id)) {
                current[id] = unlockedAtMs
                newlyUnlocked = true
                prefs[Keys.UNLOCKED_EASTER_EGGS] = serializeUnlockedEasterEggs(current)
            }
        }
        return newlyUnlocked
    }

    suspend fun updateEasterEggProjector35mm(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.EE_PROJECTOR_35MM] = enabled }
    }

    suspend fun updateEasterEggDirectorsCutHud(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.EE_DIRECTORS_CUT_HUD] = enabled }
    }

    suspend fun updateEasterEggHomeFilter(filter: EasterEggHomeFilter) {
        context.grafenoPrefsDataStore.edit { it[Keys.EE_HOME_FILTER] = filter.name }
    }

    suspend fun updateEasterEggPrismOverdrive(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.EE_PRISM_OVERDRIVE] = enabled }
    }

    suspend fun resetAppearanceToDefaults() {
        context.grafenoPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_VISUAL_PRESET)
            prefs.remove(Keys.LOCK_THEME_POLARITY)
            prefs.remove(Keys.LOCK_ACCENT)
            prefs.remove(Keys.LOCK_MOTION)
            prefs.remove(Keys.THEME_POLARITY)
            prefs.remove(Keys.BACKDROP_MODE)
            prefs.remove(Keys.BACKDROP_INTENSITY)
            prefs.remove(Keys.ACCENT_PRESET)
            prefs.remove(Keys.ENABLE_DUAL_PALETTE)
            prefs.remove(Keys.SECONDARY_ACCENT_PRESET)
            prefs.remove(Keys.CUSTOM_PRIMARY_HEX)
            prefs.remove(Keys.CUSTOM_SECONDARY_HEX)
            prefs.remove(Keys.RECENT_CUSTOM_HEX)
            prefs.remove(Keys.DYNAMIC_HARMONY_MODE)
            prefs.remove(Keys.ENABLE_DUAL_ALIVE_FLOW)
            prefs.remove(Keys.ACCENT_SPECIAL_EFFECT_MODE)
            prefs.remove(Keys.GLASS_CARD_OPACITY)
            prefs.remove(Keys.GLASS_BLUR_DP)
            prefs.remove(Keys.GLASS_BLUR)
            prefs.remove(Keys.SHOW_SPECULAR_HIGHLIGHT)
            prefs.remove(Keys.GLASS_SPECULAR_INTENSITY)
            prefs.remove(Keys.GLASS_BORDER_OPACITY)
            prefs.remove(Keys.GLASS_BORDER_WIDTH_DP)
            prefs.remove(Keys.GLASS_SHADOW_INTENSITY)
            prefs.remove(Keys.AMBIENT_GLOW_INTENSITY)
            prefs.remove(Keys.HALO_ONLY_ON_SELECTED)
            prefs.remove(Keys.LIQUID_GLASS_INTENSITY)
            prefs.remove(Keys.MATTE_INTENSITY)
            prefs.remove(Keys.POSTER_RADIUS)
            prefs.remove(Keys.CARD_CORNER_RADIUS_DP)
            prefs.remove(Keys.BUTTON_CORNER_RADIUS_DP)
            prefs.remove(Keys.WINDOW_CORNER_RADIUS_DP)
            prefs.remove(Keys.CONTROL_CORNER_RADIUS_DP)
            prefs.remove(Keys.FONT_PRESET)
            prefs.remove(Keys.FONT_WEIGHT_PRESET)
            prefs.remove(Keys.UI_TEXT_SCALE)
            prefs.remove(Keys.MOTION_PROFILE)
            prefs.remove(Keys.REDUCE_MOTION)
            prefs.remove(Keys.ANIM_SPEED_PRESET)
            prefs.remove(Keys.ANIMATION_SPEED_SCALE)
            prefs.remove(Keys.PAGE_TRANSITION_TYPE)
            prefs.remove(Keys.TRANSITION_STYLE)
            prefs.remove(Keys.ANIMATION_CURVE)
            prefs.remove(Keys.CARD_SELECTION_EFFECT)
            prefs.remove(Keys.AMBIENT_EFFECT_LEVEL)
            prefs.remove(Keys.TACTILE_FEEDBACK_MODE)
            prefs.remove(Keys.HAPTIC_INTENSITY_LEVEL)
            prefs.remove(Keys.LOADING_ANIMATION_STYLE)
            prefs.remove(Keys.WINDOW_OPEN_STYLE)
        }
    }

    suspend fun resetToDefaults() {
        context.grafenoPrefsDataStore.edit { it.clear() }
    }

    private fun migrateBackdropMode(raw: String?): AppBackdropMode {
        return when (raw) {
            null -> AppBackdropMode.DYNAMIC_OBSIDIAN
            "PEARL_LIGHT" -> AppBackdropMode.CRYSTAL_MIST
            else -> enumOrDefault(raw, AppBackdropMode.DYNAMIC_OBSIDIAN)
        }
    }

    private fun migrateFontPreset(raw: String?): AppFontPreset {
        return when (raw) {
            null -> AppFontPreset.SPACE_INTER
            "SPACE_JAKARTA" -> AppFontPreset.SPACE_INTER
            else -> enumOrDefault(raw, AppFontPreset.SPACE_INTER)
        }
    }

    private fun migrateAnimationCurve(raw: String?): AnimationCurvePreset {
        return when (raw) {
            null -> AnimationCurvePreset.EASE_OUT
            "EASE_CINEMATIC" -> AnimationCurvePreset.EASE_IN_OUT
            "SNAPPY_LINEAR" -> AnimationCurvePreset.EASE_OUT
            else -> enumOrDefault(raw, AnimationCurvePreset.EASE_OUT)
        }
    }

    private fun migrateVisualPreset(
        raw: String?,
        cardOpacity: Float,
        blurDp: Int,
        specular: Boolean,
    ): VisualThemePreset {
        return when (raw) {
            "CRYSTAL_LIQUID" -> VisualThemePreset.LIQUID_GLASS
            "CINEMA_NOIR" -> VisualThemePreset.CINE_NOIR
            "FROST_MINIMAL" -> VisualThemePreset.MATTE_MINIMAL
            "NEON_GLOW" -> VisualThemePreset.VIOLET_NEON
            "STUDIO_TERMINAL", "FRACTURED_GRAPHITE" -> VisualThemePreset.CINE_NOIR
            "EMERALD_FOREST" -> VisualThemePreset.DEEP_OCEAN
            "NEBULA_ROSE" -> VisualThemePreset.VIOLET_NEON
            "ZEN_GALLERY" -> VisualThemePreset.DIGITAL_AURORA
            null -> inferVisualPreset(cardOpacity, blurDp, specular)
            else -> enumOrDefault(raw, VisualThemePreset.ARCTIC_CRYSTAL)
        }
    }

    private fun inferVisualPreset(
        cardOpacity: Float,
        blurDp: Int,
        specular: Boolean,
    ): VisualThemePreset {
        return VisualThemePreset.entries.firstOrNull { preset ->
            kotlin.math.abs(cardOpacity - preset.cardOpacity) < 0.04f &&
                kotlin.math.abs(blurDp - preset.blurDp) <= 2 &&
                specular == preset.specularHighlight
        } ?: VisualThemePreset.ARCTIC_CRYSTAL
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
        if (raw == null) return fallback
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }

    private inline fun <reified T : Enum<T>> enumOrNull(raw: String?): T? {
        if (raw == null) return null
        return enumValues<T>().firstOrNull { it.name == raw }
    }

    private fun sanitizeHexString(raw: String?, fallback: String): String {
        val cleaned = raw.orEmpty().trim().removePrefix("#").uppercase()
        return if (cleaned.length == 6 && cleaned.all { it in '0'..'9' || it in 'A'..'F' }) {
            "#$cleaned"
        } else {
            fallback
        }
    }

    private fun parseRecentHexList(raw: String?): List<String> {
        val defaults = listOf("#35C5F4", "#A855F7", "#F04452", "#10B981", "#FFB020", "#FF4ED8")
        if (raw.isNullOrBlank()) return defaults
        val parsed = raw.split(",")
            .mapNotNull { token ->
                val clean = token.trim().removePrefix("#").uppercase()
                if (clean.length == 6 && clean.all { it in '0'..'9' || it in 'A'..'F' }) "#$clean" else null
            }
            .distinct()
        return if (parsed.isEmpty()) defaults else parsed.take(8)
    }

    private fun parseUnlockedEasterEggs(raw: String?): Map<EasterEggId, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<EasterEggId, Long>()
        raw.split(",").forEach { entry ->
            val parts = entry.trim().split(":")
            if (parts.isNotEmpty()) {
                val id = enumOrNull<EasterEggId>(parts[0])
                if (id != null) {
                    val ts = parts.getOrNull(1)?.toLongOrNull() ?: 0L
                    result[id] = ts
                }
            }
        }
        return result
    }

    suspend fun updateErrorLoggingAuthorized(authorized: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.ERROR_LOGGING_AUTHORIZED] = authorized }
    }

    suspend fun updateAutoSelfHealEnabled(enabled: Boolean) {
        context.grafenoPrefsDataStore.edit { it[Keys.AUTO_SELF_HEAL_ENABLED] = enabled }
    }

    private fun serializeUnlockedEasterEggs(map: Map<EasterEggId, Long>): String {
        return map.entries.joinToString(",") { (id, ts) -> "${id.name}:$ts" }
    }

    companion object {
        private fun migrateLegacyDataStoreFileIfNeeded(context: Context) {
            runCatching {
                val dsDir = File(context.applicationContext.filesDir, "datastore")
                val legacy = File(dsDir, "lumacine_settings.preferences_pb")
                val target = File(dsDir, "grafeno_settings.preferences_pb")
                if (legacy.exists() && !target.exists()) {
                    dsDir.mkdirs()
                    legacy.copyTo(target, overwrite = false)
                }
            }
        }
    }
}
