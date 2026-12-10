package com.example.core.model

import androidx.compose.runtime.Immutable

enum class SettingRuleKey {
    GLASS_BLUR,
    AMBIENT_GLOW,
    LIQUID_GLASS_INTENSITY,
    MATTE_INTENSITY,
    TRANSITION_STYLE,
    ANIMATION_CURVE,
    ANIMATION_SPEED,
    ACCENT_SPECIAL_EFFECTS,
    DUAL_ALIVE_FLOW,
    HAPTIC_INTENSITY,
    RENDER_QUALITY_PROFILE,
    MAX_RENDER_MODE,
    AUTO_THERMAL,
    ICON_QUALITY_ENHANCEMENT,
    GPU_SHADERS,
    ANIMATION_EXTRAVAGANCE,
    THUMBNAIL_QUALITY,
    REFRESH_RATE,
    FRAME_RATE_MATCH,
    BUFFER_PROFILE,
    SOFTWARE_DECODER_FALLBACK,
    VIDEO_TUNNELING,
    AUDIO_OFFLOAD,
    AUDIO_OFFLOAD_SPEED_NOTE,
    PAUSE_THUMBS_PLAYBACK,
    SEEK_GESTURE_SENSITIVITY,
    SEEK_NAVIGATION_WARNING,
    CENTER_DOUBLE_TAP_PLAY_PAUSE,
    HOLD_SPEED_MULTIPLIER,
    HOLD_SPEED_OFFLOAD_NOTE,
    PINCH_ZOOM_TUNNELING_NOTE,
    GEMINI_MODEL,
    VISUAL_FRAME_FALLBACK,
    ONLINE_CATALOGS,
    METADATA_LANGUAGE_PREF,
    METADATA_NETWORK_PROFILE,
    METADATA_CONFIDENCE_THRESHOLD,
    METADATA_MAX_AI_BATCH,
    AUTO_IDENTIFY_ON_SCAN,
    AUTO_SCAN_NOTICE,
}

@Immutable
data class SettingRuleNotice(
    val isEnabled: Boolean = true,
    val isOverrideActive: Boolean = false,
    val reason: String? = null,
)

@Immutable
data class ResolvedPlayerSettings(
    val raw: UserPlayerSettings = UserPlayerSettings(),
    val effective: UserPlayerSettings = UserPlayerSettings(),
    val effectiveRenderTier: RenderQualityProfile = RenderQualityProfile.HIGH,
    val thermalStepDownReason: String? = null,
    val notices: Map<SettingRuleKey, SettingRuleNotice> = emptyMap(),
) {
    fun isEnabled(key: SettingRuleKey): Boolean = notices[key]?.isEnabled ?: true

    fun reason(key: SettingRuleKey): String? = notices[key]?.reason

    fun isOverridden(key: SettingRuleKey): Boolean = notices[key]?.isOverrideActive == true

    val activeRuleSummaries: List<String>
        get() = notices.values.mapNotNull { notice ->
            if (!notice.isEnabled || notice.isOverrideActive) notice.reason else null
        }.distinct()
}

/**
 * Pure deterministic policy resolver that audits dependencies and conflicts across
 * Calidad de renderizado (Bajo / Medio / Alto / Automático + Modo Máximo + Auto térmico),
 * Appearance, Animations, Engine/Resources, Player/Gestures, Library, and AI Metadata.
 */
object SettingsPolicyResolver {

    fun resolve(
        raw: UserPlayerSettings,
        telemetry: DeviceLiveTelemetry? = null,
        systemReduceAnimations: Boolean = false,
    ): ResolvedPlayerSettings {
        val notices = mutableMapOf<SettingRuleKey, SettingRuleNotice>()
        var effective = raw
        var effectiveTier = raw.renderQualityProfile
        var thermalReason: String? = null

        // 0. Calidad de renderizado hierarchy:
        //    Modo Máximo (explicit toggle) > Manual (Alto/Medio/Bajo) > Automático (+ Auto térmico gated strictly on AUTO)
        if (raw.enableMaxRenderMode) {
            effectiveTier = RenderQualityProfile.HIGH
            effective = effective.copy(
                enableAutoThermal = false,
                enableIconQualityEnhancement = true,
                enableGpuShaders = true,
                showGlassSpecularHighlight = true,
                animationExtravagance = AnimationExtravaganceLevel.EXTRAVAGANT,
                motionProfile = MotionProfile.FLUID_120HZ,
                thumbnailQualityMode = ThumbnailQualityMode.NATIVE_2160P,
                refreshRatePolicy = RefreshRatePolicy.MAX_120HZ,
                resourcePowerMode = ResourcePowerMode.HIGH_PERFORMANCE,
                glassBlurIntensity = maxOf(raw.glassBlurIntensity, 1.25f),
                ambientGlowIntensity = maxOf(raw.ambientGlowIntensity, 1.25f),
            )
            notices[SettingRuleKey.MAX_RENDER_MODE] = SettingRuleNotice(
                isEnabled = true,
                isOverrideActive = true,
                reason = "Modo Máximo activo: iconos >2K+ con post-procesado de nitidez, shaders completos y animaciones al 100%",
            )
            notices[SettingRuleKey.AUTO_THERMAL] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = raw.enableAutoThermal,
                reason = "Desactivado mientras Modo Máximo esté activo (sin recortes térmicos)",
            )
            notices[SettingRuleKey.ICON_QUALITY_ENHANCEMENT] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = !raw.enableIconQualityEnhancement,
                reason = "Forzado al máximo con post-procesado activo en Modo Máximo",
            )
            notices[SettingRuleKey.GPU_SHADERS] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = !raw.enableGpuShaders,
                reason = "Forzado al máximo en Modo Máximo",
            )
            notices[SettingRuleKey.ANIMATION_EXTRAVAGANCE] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = raw.animationExtravagance != AnimationExtravaganceLevel.EXTRAVAGANT,
                reason = "Animaciones extravagantes liberadas en Modo Máximo",
            )
        } else {
            val isAutoSelected = raw.renderQualityProfile == RenderQualityProfile.AUTO
            if (!isAutoSelected) {
                if (raw.enableAutoThermal) {
                    effective = effective.copy(enableAutoThermal = false)
                }
                notices[SettingRuleKey.AUTO_THERMAL] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = raw.enableAutoThermal,
                    reason = "Disponible únicamente si seleccionas Automático en Calidad de renderizado",
                )
                effectiveTier = raw.renderQualityProfile
            } else {
                // Automático is selected -> Auto térmico is unlocked and configurable
                notices[SettingRuleKey.AUTO_THERMAL] = SettingRuleNotice(
                    isEnabled = true,
                    isOverrideActive = false,
                    reason = if (raw.enableAutoThermal) {
                        "Vigilando temperatura, batería y RAM en tiempo real"
                    } else {
                        "Auto térmico disponible (actualmente desactivado)"
                    },
                )

                val baselineAutoTier = if (telemetry != null && telemetry.displaySupportedMaxHz < 90 && telemetry.systemRamTotalMb in 1..4096) {
                    RenderQualityProfile.MEDIUM
                } else {
                    RenderQualityProfile.HIGH
                }

                effectiveTier = if (raw.enableAutoThermal && telemetry != null) {
                    val tempC = telemetry.batteryTempCelsius ?: 0f
                    val severeThermal = telemetry.thermalLevel == ThermalStateLevel.SEVERE ||
                        telemetry.thermalLevel == ThermalStateLevel.CRITICAL ||
                        tempC >= 43.0f ||
                        telemetry.isLowMemory ||
                        (!telemetry.isCharging && (telemetry.batteryPercent ?: 100) <= 12)
                    val moderateThermal = telemetry.thermalLevel == ThermalStateLevel.MODERATE ||
                        tempC >= 39.5f ||
                        telemetry.systemRamFraction >= 0.88f

                    when {
                        severeThermal -> {
                            thermalReason = "Auto térmico: escalado temporal a Bajo por temperatura/batería"
                            RenderQualityProfile.LOW
                        }
                        moderateThermal -> {
                            thermalReason = "Auto térmico: ajustado temporalmente a Medio para proteger temperatura"
                            RenderQualityProfile.MEDIUM
                        }
                        else -> baselineAutoTier
                    }
                } else {
                    baselineAutoTier
                }
            }

            if (thermalReason != null) {
                notices[SettingRuleKey.RENDER_QUALITY_PROFILE] = SettingRuleNotice(
                    isEnabled = true,
                    isOverrideActive = true,
                    reason = thermalReason,
                )
            }

            when (effectiveTier) {
                RenderQualityProfile.LOW -> {
                    effective = effective.copy(
                        thumbnailQualityMode = ThumbnailQualityMode.ECO_480P,
                        enableGpuShaders = false,
                        showGlassSpecularHighlight = false,
                        enableIconQualityEnhancement = false,
                        glassBlurIntensity = minOf(effective.glassBlurIntensity, 0.45f),
                        ambientGlowIntensity = minOf(effective.ambientGlowIntensity, 0.35f),
                        animationExtravagance = AnimationExtravaganceLevel.MINIMAL,
                        motionProfile = if (raw.motionProfile == MotionProfile.INSTANT) MotionProfile.INSTANT else MotionProfile.REDUCED,
                        refreshRatePolicy = RefreshRatePolicy.BATTERY_60HZ,
                        resourcePowerMode = ResourcePowerMode.BATTERY_SAVER,
                        enableDualAliveFlow = false,
                        accentSpecialEffectMode = AccentSpecialEffectMode.NONE,
                    )
                    notices[SettingRuleKey.ACCENT_SPECIAL_EFFECTS] = SettingRuleNotice(
                        isEnabled = false,
                        isOverrideActive = raw.accentSpecialEffectMode != AccentSpecialEffectMode.NONE,
                        reason = "Desactivado en calidad Baja para proteger GPU y batería",
                    )
                    notices[SettingRuleKey.DUAL_ALIVE_FLOW] = SettingRuleNotice(
                        isEnabled = false,
                        isOverrideActive = raw.enableDualAliveFlow,
                        reason = "Pausado en calidad Baja",
                    )
                }

                RenderQualityProfile.MEDIUM -> {
                    effective = effective.copy(
                        thumbnailQualityMode = if (raw.thumbnailQualityMode.maxWidthPx > 1080) {
                            ThumbnailQualityMode.HIGH_960P
                        } else {
                            raw.thumbnailQualityMode
                        },
                        glassBlurIntensity = minOf(effective.glassBlurIntensity, 0.85f),
                        ambientGlowIntensity = minOf(effective.ambientGlowIntensity, 0.80f),
                        animationExtravagance = if (raw.animationExtravagance == AnimationExtravaganceLevel.EXTRAVAGANT) {
                            AnimationExtravaganceLevel.ELEGANT
                        } else {
                            raw.animationExtravagance
                        },
                        resourcePowerMode = if (raw.resourcePowerMode == ResourcePowerMode.HIGH_PERFORMANCE) {
                            ResourcePowerMode.BALANCED
                        } else {
                            raw.resourcePowerMode
                        },
                    )
                }

                RenderQualityProfile.HIGH, RenderQualityProfile.AUTO -> {
                    effective = effective.copy(
                        thumbnailQualityMode = if (raw.thumbnailQualityMode == ThumbnailQualityMode.ECO_480P) {
                            ThumbnailQualityMode.ULTRA_1440P
                        } else {
                            raw.thumbnailQualityMode
                        },
                    )
                }
            }
        }

        // 1. AMOLED Pure vs Blur & Ambient Halo (never breaks Modo Máximo icons or >2K textures)
        if (effective.backdropMode == AppBackdropMode.AMOLED_PURE) {
            effective = effective.copy(
                glassBlurIntensity = if (effective.haloOnlyOnSelected) effective.glassBlurIntensity else 0.3f,
                ambientGlowIntensity = if (effective.haloOnlyOnSelected) minOf(effective.ambientGlowIntensity, 0.7f) else 0f,
            )
            if (!effective.haloOnlyOnSelected) {
                notices[SettingRuleKey.GLASS_BLUR] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = true,
                    reason = "Desactivado en LED Puro para conservar negro absoluto y ahorrar OLED",
                )
                notices[SettingRuleKey.AMBIENT_GLOW] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = true,
                    reason = "Sin halo cromático ambiental en modo LED Puro",
                )
            } else {
                notices[SettingRuleKey.AMBIENT_GLOW] = SettingRuleNotice(
                    isEnabled = true,
                    isOverrideActive = false,
                    reason = "Halo activo solo en elementos seleccionados para conservar negros OLED",
                )
            }
        } else if (effective.ambientEffectLevel == AmbientEffectLevel.OFF) {
            effective = effective.copy(ambientGlowIntensity = 0f)
        } else if (effective.resourcePowerMode == ResourcePowerMode.BATTERY_SAVER && !raw.enableMaxRenderMode) {
            val cappedBlur = minOf(effective.glassBlurIntensity, 0.55f)
            val cappedGlow = minOf(effective.ambientGlowIntensity, 0.50f)
            if (cappedBlur < effective.glassBlurIntensity) {
                effective = effective.copy(glassBlurIntensity = cappedBlur)
                notices[SettingRuleKey.GLASS_BLUR] = SettingRuleNotice(
                    isEnabled = true,
                    isOverrideActive = true,
                    reason = "Limitado al ${(cappedBlur * 100).toInt()}% por Ahorro / Perfil Bajo",
                )
            }
            if (cappedGlow < effective.ambientGlowIntensity) {
                effective = effective.copy(ambientGlowIntensity = cappedGlow)
                notices[SettingRuleKey.AMBIENT_GLOW] = SettingRuleNotice(
                    isEnabled = true,
                    isOverrideActive = true,
                    reason = "Atenuado al ${(cappedGlow * 100).toInt()}% por Ahorro / Perfil Bajo",
                )
            }
            if (effective.enableDualAliveFlow) {
                effective = effective.copy(enableDualAliveFlow = false)
                notices[SettingRuleKey.DUAL_ALIVE_FLOW] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = true,
                    reason = "Pausado automáticamente en modo Ahorro de Batería",
                )
            }
            if (effective.accentSpecialEffectMode == AccentSpecialEffectMode.FULL_SUITE_2K) {
                effective = effective.copy(accentSpecialEffectMode = AccentSpecialEffectMode.PRISMATIC_RIPPLE)
                notices[SettingRuleKey.ACCENT_SPECIAL_EFFECTS] = SettingRuleNotice(
                    isEnabled = true,
                    isOverrideActive = true,
                    reason = "Suite 2K+ simplificada a Onda Prismática en Ahorro de Batería",
                )
            }
        }

        // 1b. Preset material policies: Ceramic Matte & Liquid Glass
        if (effective.activeVisualPreset == VisualThemePreset.MATTE_MINIMAL) {
            effective = effective.copy(
                glassBlurDp = 0,
                glassBlurIntensity = 0f,
                showGlassSpecularHighlight = false,
                glassSpecularIntensity = 0f,
                ambientGlowIntensity = 0f,
            )
            if (!notices.containsKey(SettingRuleKey.GLASS_BLUR)) {
                notices[SettingRuleKey.GLASS_BLUR] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = raw.glassBlurDp > 0,
                    reason = "Desactivado en Minimal Mate para conservar acabado cerámico opaco",
                )
            }
            if (!notices.containsKey(SettingRuleKey.AMBIENT_GLOW)) {
                notices[SettingRuleKey.AMBIENT_GLOW] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = raw.ambientGlowIntensity > 0f,
                    reason = "Acabado cerámico mate sin reflejos vítreos ni halos luminosos",
                )
            }
        } else if (effective.activeVisualPreset == VisualThemePreset.LIQUID_GLASS) {
            if (effective.backdropMode == AppBackdropMode.AMOLED_PURE && !effective.haloOnlyOnSelected) {
                val cappedLiquid = minOf(effective.liquidGlassIntensity, 0.55f)
                effective = effective.copy(liquidGlassIntensity = cappedLiquid)
                notices[SettingRuleKey.LIQUID_GLASS_INTENSITY] = SettingRuleNotice(
                    isEnabled = true,
                    isOverrideActive = cappedLiquid < raw.liquidGlassIntensity,
                    reason = "Lente prismática moderada en LED Puro para conservar negro OLED",
                )
            } else if (effective.resourcePowerMode == ResourcePowerMode.BATTERY_SAVER && !raw.enableMaxRenderMode) {
                val cappedLiquid = minOf(effective.liquidGlassIntensity, 0.60f)
                effective = effective.copy(liquidGlassIntensity = cappedLiquid)
                notices[SettingRuleKey.LIQUID_GLASS_INTENSITY] = SettingRuleNotice(
                    isEnabled = true,
                    isOverrideActive = cappedLiquid < raw.liquidGlassIntensity,
                    reason = "Intensidad líquida limitada al 60% por Ahorro / Perfil Bajo",
                )
            }
        }

        // 2. MotionProfile, reduceMotion & System Reduce-Animations Accessibility invariance
        if (systemReduceAnimations) {
            effective = effective.copy(
                reduceMotion = true,
                motionProfile = MotionProfile.INSTANT,
                animationExtravagance = AnimationExtravaganceLevel.MINIMAL,
                animationSpeedScale = 0f,
                pageTransitionType = PageTransitionType.NONE,
                ambientEffectLevel = AmbientEffectLevel.OFF,
            )
            val a11yMsg = "Animaciones desactivadas automáticamente por accesibilidad del sistema"
            notices[SettingRuleKey.ANIMATION_EXTRAVAGANCE] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = true,
                reason = a11yMsg,
            )
            notices[SettingRuleKey.ANIMATION_SPEED] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = true,
                reason = a11yMsg,
            )
        } else if (effective.reduceMotion) {
            effective = effective.copy(
                motionProfile = if (effective.motionProfile == MotionProfile.INSTANT) MotionProfile.INSTANT else MotionProfile.REDUCED,
                animationSpeedScale = minOf(effective.animationSpeedScale, 0.70f),
                ambientEffectLevel = AmbientEffectLevel.OFF,
                ambientGlowIntensity = if (effective.haloOnlyOnSelected) effective.ambientGlowIntensity else 0f,
            )
            notices[SettingRuleKey.ANIMATION_SPEED] = SettingRuleNotice(
                isEnabled = true,
                isOverrideActive = true,
                reason = "Movimiento suavizado y efectos ambientales pausados por Reducir movimiento",
            )
        } else {
            when (effective.motionProfile) {
                MotionProfile.INSTANT -> {
                    effective = effective.copy(
                        animationSpeedScale = 0f,
                        animationExtravagance = AnimationExtravaganceLevel.MINIMAL,
                    )
                    val msg = "Omitido en cadencia Instantánea (sin animaciones)"
                    notices[SettingRuleKey.TRANSITION_STYLE] = SettingRuleNotice(
                        isEnabled = false,
                        isOverrideActive = true,
                        reason = msg,
                    )
                    notices[SettingRuleKey.ANIMATION_CURVE] = SettingRuleNotice(
                        isEnabled = false,
                        isOverrideActive = true,
                        reason = msg,
                    )
                    notices[SettingRuleKey.ANIMATION_SPEED] = SettingRuleNotice(
                        isEnabled = false,
                        isOverrideActive = true,
                        reason = msg,
                    )
                }

                MotionProfile.REDUCED -> {
                    val cappedSpeed = minOf(effective.animationSpeedScale, 0.75f)
                    effective = effective.copy(animationSpeedScale = cappedSpeed)
                    notices[SettingRuleKey.ANIMATION_SPEED] = SettingRuleNotice(
                        isEnabled = true,
                        isOverrideActive = cappedSpeed < raw.animationSpeedScale,
                        reason = "Ritmo suavizado automáticamente por modo Reducido",
                    )
                }

                MotionProfile.FLUID_120HZ -> Unit
            }
        }

        // 2b. Sync dual alive flow & 2K special effects with motion/reduceMotion/instant + haptic intensity gate
        if (effective.reduceMotion || effective.motionProfile == MotionProfile.INSTANT) {
            effective = effective.copy(
                enableDualAliveFlow = false,
                accentSpecialEffectMode = AccentSpecialEffectMode.NONE,
            )
            val motionOffMsg = "Pausado automáticamente en modo Instantáneo o Reducir movimiento"
            if (!notices.containsKey(SettingRuleKey.DUAL_ALIVE_FLOW)) {
                notices[SettingRuleKey.DUAL_ALIVE_FLOW] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = raw.enableDualAliveFlow,
                    reason = motionOffMsg,
                )
            }
            if (!notices.containsKey(SettingRuleKey.ACCENT_SPECIAL_EFFECTS)) {
                notices[SettingRuleKey.ACCENT_SPECIAL_EFFECTS] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = raw.accentSpecialEffectMode != AccentSpecialEffectMode.NONE,
                    reason = motionOffMsg,
                )
            }
        }

        if (effective.tactileFeedbackMode == TactileFeedbackMode.OFF ||
            effective.tactileFeedbackMode == TactileFeedbackMode.VISUAL
        ) {
            notices[SettingRuleKey.HAPTIC_INTENSITY] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = false,
                reason = "Selecciona «Vibración» o «Sincronizado» para calibrar el vibrador",
            )
        }

        // 3. ResourcePowerMode.BATTERY_SAVER vs RefreshRate, FrameRateMatch, BufferProfile & Thumbs Pause
        if (effective.resourcePowerMode == ResourcePowerMode.BATTERY_SAVER) {
            if (effective.refreshRatePolicy != RefreshRatePolicy.BATTERY_60HZ) {
                effective = effective.copy(refreshRatePolicy = RefreshRatePolicy.BATTERY_60HZ)
            }
            notices[SettingRuleKey.REFRESH_RATE] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = true,
                reason = "Fijado en 60 Hz por Ahorro / Calidad Baja",
            )
            effective = effective.copy(frameRateMatchMode = FrameRateMatchMode.OFF)
            notices[SettingRuleKey.FRAME_RATE_MATCH] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = raw.frameRateMatchMode != FrameRateMatchMode.OFF,
                reason = "Desactivado en Ahorro de Batería (frecuencia fija en 60 Hz)",
            )
            if (effective.bufferProfile == BufferProfile.CINEMA_4K) {
                effective = effective.copy(bufferProfile = BufferProfile.BALANCED)
                notices[SettingRuleKey.BUFFER_PROFILE] = SettingRuleNotice(
                    isEnabled = true,
                    isOverrideActive = true,
                    reason = "Cine 4K reducido a Equilibrado por Ahorro de Batería",
                )
            }
            if (!effective.pauseThumbnailsDuringPlayback) {
                effective = effective.copy(pauseThumbnailsDuringPlayback = true)
            }
            notices[SettingRuleKey.PAUSE_THUMBS_PLAYBACK] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = !raw.pauseThumbnailsDuringPlayback,
                reason = "Activado automáticamente para proteger batería y temperatura al reproducir",
            )
        } else if (effective.refreshRatePolicy == RefreshRatePolicy.BATTERY_60HZ) {
            effective = effective.copy(frameRateMatchMode = FrameRateMatchMode.OFF)
            notices[SettingRuleKey.FRAME_RATE_MATCH] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = raw.frameRateMatchMode != FrameRateMatchMode.OFF,
                reason = "Requiere tasa 120 Hz o Nativa para adaptar Hz al flujo de video",
            )
        }

        // 4. DecoderPreference vs Software Fallback, Hardware Tunneling & DSP Audio Offload
        when (effective.decoderPreference) {
            DecoderPreference.FFMPEG_PREFER -> {
                effective = effective.copy(
                    enableSoftwareDecoderFallback = true,
                    enableVideoTunneling = false,
                    enableAudioOffload = false,
                )
                notices[SettingRuleKey.SOFTWARE_DECODER_FALLBACK] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = !raw.enableSoftwareDecoderFallback,
                    reason = "Siempre activo cuando se prioriza software FFmpeg",
                )
                notices[SettingRuleKey.VIDEO_TUNNELING] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = raw.enableVideoTunneling,
                    reason = "Incompatible con decodificación por software FFmpeg",
                )
                notices[SettingRuleKey.AUDIO_OFFLOAD] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = raw.enableAudioOffload,
                    reason = "Requiere decodificador hardware MediaCodec",
                )
            }

            DecoderPreference.AUTO_HARDWARE_FIRST -> {
                if (!effective.enableSoftwareDecoderFallback) {
                    effective = effective.copy(enableSoftwareDecoderFallback = true)
                }
                notices[SettingRuleKey.SOFTWARE_DECODER_FALLBACK] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = !raw.enableSoftwareDecoderFallback,
                    reason = "Habilitado automáticamente en modo Automático; cambia a Solo Hardware si deseas desactivarlo",
                )
            }

            DecoderPreference.HARDWARE_ONLY -> {
                if (!effective.enableSoftwareDecoderFallback) {
                    notices[SettingRuleKey.SOFTWARE_DECODER_FALLBACK] = SettingRuleNotice(
                        isEnabled = true,
                        isOverrideActive = false,
                        reason = "Modo estricto hardware: menor CPU y consumo, aunque códecs no nativos requerirán reintento manual",
                    )
                }
            }
        }

        if (effective.enableAudioOffload && kotlin.math.abs(raw.defaultSpeed - 1.0f) > 0.05f) {
            notices[SettingRuleKey.AUDIO_OFFLOAD_SPEED_NOTE] = SettingRuleNotice(
                isEnabled = true,
                isOverrideActive = false,
                reason = "Tu velocidad por defecto (${raw.defaultSpeed}x) es distinta de 1.0x: la descarga DSP opera de forma óptima a velocidad normal",
            )
        }

        // 5. Player gestures coherence
        if (!raw.enableSeekDragGesture) {
            notices[SettingRuleKey.SEEK_GESTURE_SENSITIVITY] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = true,
                reason = "Activa el arrastre horizontal para calibrar la sensibilidad",
            )
        }
        if (!raw.enableSeekDragGesture && !raw.enableDoubleTapSeek) {
            notices[SettingRuleKey.SEEK_NAVIGATION_WARNING] = SettingRuleNotice(
                isEnabled = true,
                isOverrideActive = true,
                reason = "Doble toque y arrastre desactivados: la búsqueda en pantalla usará solo botones y barra inferior",
            )
        }
        if (!raw.enableDoubleTapSeek) {
            effective = effective.copy(enableCenterDoubleTapPlayPause = false)
            notices[SettingRuleKey.CENTER_DOUBLE_TAP_PLAY_PAUSE] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = raw.enableCenterDoubleTapPlayPause,
                reason = "Activa el doble toque en pantalla para pausar/reproducir en el centro",
            )
        }
        if (!raw.enableHoldSpeedGesture) {
            notices[SettingRuleKey.HOLD_SPEED_MULTIPLIER] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = true,
                reason = "Activa mantener pulsado para elegir el multiplicador 1.5x o 2.0x",
            )
        } else if (effective.enableAudioOffload) {
            notices[SettingRuleKey.HOLD_SPEED_OFFLOAD_NOTE] = SettingRuleNotice(
                isEnabled = true,
                isOverrideActive = false,
                reason = "Con Audio Offload DSP activo, cambiar a ${raw.holdSpeedMultiplier}x al mantener pulsado puede provocar un breve ajuste de audio",
            )
        }
        if (effective.enablePinchToZoom && effective.enableVideoTunneling) {
            notices[SettingRuleKey.PINCH_ZOOM_TUNNELING_NOTE] = SettingRuleNotice(
                isEnabled = true,
                isOverrideActive = false,
                reason = "Video Tunneling usa plano hardware fijo; el pellizco libre requiere desactivar Tunneling en Motor",
            )
        }

        // 6. Library scanning rule
        if (!raw.scanMediaStoreVideos && !raw.autoScanOnLaunch) {
            notices[SettingRuleKey.AUTO_SCAN_NOTICE] = SettingRuleNotice(
                isEnabled = true,
                isOverrideActive = true,
                reason = "Sin MediaStore ni escaneo al iniciar: solo se actualizarán carpetas SAF manualmente",
            )
        }

        // 7. AI & Metadata rules
        if (raw.aiMetadataMode == AiMetadataMode.OFFLINE_ONLY) {
            effective = effective.copy(
                enableAniListSource = false,
                enableJikanSource = false,
                enableTvMazeSource = false,
                enableOpenMovieSource = false,
                enableWikipediaEsSource = false,
                enableVisualFrameFallback = false,
                autoIdentifyOnScan = false,
            )
            notices[SettingRuleKey.ONLINE_CATALOGS] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = true,
                reason = "Suspendido mientras el modo esté en Solo offline",
            )
            notices[SettingRuleKey.METADATA_NETWORK_PROFILE] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = true,
                reason = "Sin consultas de red en modo Solo offline",
            )
            notices[SettingRuleKey.GEMINI_MODEL] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = true,
                reason = "Desactivado en modo Solo offline",
            )
            notices[SettingRuleKey.METADATA_MAX_AI_BATCH] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = true,
                reason = "Desactivado en modo Solo offline",
            )
            notices[SettingRuleKey.VISUAL_FRAME_FALLBACK] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = true,
                reason = "Desactivado en modo Solo offline",
            )
            notices[SettingRuleKey.AUTO_IDENTIFY_ON_SCAN] = SettingRuleNotice(
                isEnabled = false,
                isOverrideActive = true,
                reason = "No disponible en modo Solo offline",
            )
        } else {
            val hasKey = raw.geminiApiKey.isNotBlank()
            if (!hasKey) {
                effective = effective.copy(enableVisualFrameFallback = false)
                notices[SettingRuleKey.GEMINI_MODEL] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = false,
                    reason = "Guarda una Gemini API Key para habilitar modelos IA",
                )
                notices[SettingRuleKey.METADATA_MAX_AI_BATCH] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = false,
                    reason = "El tope IA por lote aplicará al configurar tu Gemini API Key",
                )
                notices[SettingRuleKey.VISUAL_FRAME_FALLBACK] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = raw.enableVisualFrameFallback,
                    reason = "Requiere una Gemini API Key guardada",
                )
            } else if (raw.aiMetadataMode == AiMetadataMode.ON_DEMAND_ONLY && raw.maxAiCallsPerBatch > 0) {
                notices[SettingRuleKey.METADATA_MAX_AI_BATCH] = SettingRuleNotice(
                    isEnabled = true,
                    isOverrideActive = false,
                    reason = "En «Solo bajo demanda», los lotes usan únicamente bases gratuitas; Gemini solo responde al pulsar «Buscar con IA»",
                )
            }
            if (raw.metadataMinConfidence >= 0.85f && raw.autoIdentifyOnScan) {
                notices[SettingRuleKey.METADATA_CONFIDENCE_THRESHOLD] = SettingRuleNotice(
                    isEnabled = true,
                    isOverrideActive = false,
                    reason = "Umbral estricto (85%): máxima precisión en español, aunque omitirá nombres muy abreviados",
                )
            }
            val anyPublicCatalog = raw.enableAniListSource ||
                raw.enableJikanSource ||
                raw.enableTvMazeSource ||
                raw.enableOpenMovieSource ||
                raw.enableWikipediaEsSource
            if (!anyPublicCatalog && !hasKey) {
                effective = effective.copy(autoIdentifyOnScan = false)
                notices[SettingRuleKey.AUTO_IDENTIFY_ON_SCAN] = SettingRuleNotice(
                    isEnabled = false,
                    isOverrideActive = raw.autoIdentifyOnScan,
                    reason = "Activa un catálogo gratuito o guarda tu Gemini API Key",
                )
            }
        }

        return ResolvedPlayerSettings(
            raw = raw,
            effective = effective,
            effectiveRenderTier = effectiveTier,
            thermalStepDownReason = thermalReason,
            notices = notices,
        )
    }
}
