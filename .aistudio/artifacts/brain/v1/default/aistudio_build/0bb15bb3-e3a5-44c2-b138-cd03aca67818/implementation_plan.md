# LumaCine Secret Vault & Easter Eggs System

A cohesive suite of **6 hidden Easter eggs and pro cinephile utilities** distributed across **Home, Video Player, Stats, and Settings**, backed by a persistent **LumaVault (Bóveda Secreta)** that records every discovery and lets users toggle, inspect, and enjoy unlocked features anytime.

---

### User Review & Critical Decisions

> [!IMPORTANT]
> All three product-direction preferences from clarification have been locked into this design. Please review the proposed triggers and mechanics below and click **Proceed** to start implementation.

- **Confirmed Decision 1 — Balanced Pro Tools & Visual Effects**: Combines hardware-grade cinema utilities (live Media3 PCM audio spectrum + Director's Cut codec/HDR telemetry, Cinephile Passport analytics) with high-DPI visual spectacles (35mm Film Projector AGSL shader, Cinema Noir & Matrix terminal modes, 120Hz Shake-to-Shuffle Oracle, and Prism Overdrive Lab).
- **Confirmed Decision 2 — Full-App Footprint**: Triggers are hidden organically across all four pillars of LumaCine: **Home** (2 eggs), **Video Player** (2 eggs), **Stats** (1 egg), and **Settings** (1 master egg + Secret Vault hub).
- **Confirmed Decision 3 — Persistent Secret Vault**: Discovered Easter eggs are permanently persisted in DataStore, surfacing a dedicated **Bóveda Secreta** subpage inside Settings (and via secret search command) with cryptic hints for locked eggs and direct activation toggles + documentation for unlocked ones.

---

### 1. Overview & Core Concept

- **What It Does**: Adds an invisible layer of discoverable depth to LumaCine without cluttering the everyday interface. Each Easter egg has strict activation rules, zero interference with normal gestures or searches, and real underlying logic powered by the app's existing Media3 audio/video pipeline, Room statistics, device accelerometer, and AGSL GPU shaders.
- **Target Audience / Persona**: Cinephiles, anime/series enthusiasts, and flagship mobile power users who love discovering hidden pro-grade monitors, optical film emulation, and playful surprises.
- **Key Value**:
  - **Zero Bloat**: Hidden triggers stay completely invisible until discovered.
  - **Real Telemetry & DSP**: The Director's Cut HUD reads real Media3 decoded PCM audio energy (zero microphone permission) and live decoder/HDR metadata; the Cinephile Passport computes real Room watch-history metrics.
  - **Flagship >2K Performance**: All shaders run via Android 13+ AGSL `RuntimeShader` (with lightweight Canvas fallbacks on older APIs) and strictly respect `reduceMotion`, `MotionProfile.INSTANT`, and `Lifecycle.State`.

#### Catalog of the 6 Easter Eggs

| ID | Name | Area | Hidden Activation Method | Category | What It Unlocks / Does |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **EE-01** | **Proyector 35mm** | Player | **7 rapid taps** on the video title in the Player top bar | Visual Spectacle | GPU-accelerated 35mm film grain, warm optical gate vignette, 24fps micro-shutter pulse, and periodic reel-changeover cue dot in the corner. |
| **EE-02** | **Director's Cut & Espectro PCM** | Player | **Long-press (~700ms)** on the Speed button (`1.0x`) in the Player bottom deck | Pro Cinephile Tool | Floating studio broadcast monitor showing real-time video codec, resolution, HDR/color space, FPS, decoder mode, buffer health, and a **12-band live PCM audio spectrum** tapped directly from Media3. |
| **EE-03** | **Protocolo Terminal (`//matrix`, `//noir`, `//vault`)** | Home | Type `//noir`, `//matrix`, `//clear`, or `//vault` into the Home search bar | Visual & Utility | `//noir` applies a high-contrast monochrome Cinema Noir render pass over Home; `//matrix` triggers a GPU/Canvas digital phosphor cascade backdrop; `//vault` opens the Secret Vault; `//clear` resets filters. Prefix `//` ensures normal searches like `"The Matrix"` are never hijacked. |
| **EE-04** | **Cine-Oráculo (Shake-to-Shuffle)** | Home | **Physical device shake** (accelerometer > 2.4G) on Home/Series, *or* **long-press (1s)** on the `"Todo"` category chip | Utility + Motion | Launches a 120Hz spring-physics poster roulette synced with haptic ticks that picks an unwatched or in-progress title from your real library and lets you launch it immediately. |
| **EE-05** | **Pasaporte de Cineasta** | Stats | **5 rapid taps** on the `"Auto IA"` badge in the Stats header | Pro Collector Tool | Unlocks a hidden Cinephile Passport sheet/card computing your real Watch Archetype (e.g., *Búho Nocturno*, *Maratonista*, *Purista 1.0x*), equivalent meters of 35mm celluloid watched, time saved via speed-watching, and a 4-axis Canvas constellation chart. |
| **EE-06** | **Bóveda Secreta & Prism Overdrive** | Settings | **7 rapid taps** on the `"Estado de módulos aislados"` section header in *Sistema y caché* | Hub + Visual Lab | Reveals a classic Android-style countdown (*"Estás a X pasos..."*), unlocks **Bóveda Secreta** in Settings Hub, and grants **Prism Overdrive 2K+** (a chromatic liquid-prism halo shader across cards and floating pills). |

---

### 2. User Experience & Visual Design

- **Key User Flows**:
  1. **Discovery Moment**: When a trigger condition is met, `LumaHapticEngine` fires a celebratory haptic pattern and `LumaFloatingNotificationPill` slides down with a distinct golden/prismatic badge (`"Secreto desbloqueado (X/6): ..."`), automatically recording the discovery in the persistent Vault.
  2. **In-Context Toggle**: Visual/tool eggs (35mm Projector, Director's Cut HUD, Noir/Matrix filter, Prism Overdrive) activate immediately upon first discovery and can be toggled on/off either via their secret trigger or inside the Vault.
  3. **Bóveda Secreta (LumaVault)**: Once at least 1 secret (or EE-06) is discovered, a sleek **"Bóveda Secreta"** entry row appears at the bottom of the Settings Hub showing `X / 6 descubiertos`. Inside, a two-tier glass card grid displays:
     - **Unlocked Cards**: Full title, custom vector emblem, discovery timestamp, detailed summary of activation + capabilities, and an interactive switch or launch button.
     - **Locked Cards**: Frosted silhouette with encrypted label and a subtle poetic clue so users can hunt for the remaining eggs.
- **Visual Identity & Theme**:
  - Inherits LumaCine's `LocalLumaVisualConfig` (Liquid Glass, Ceramic Matte, Arctic Crystal, AMOLED Pure) so every secret overlay feels native to the user's active theme.
  - **Director's Cut Monitor**: Uses a translucent dark obsidian glass bezel (`0.78f` alpha) with crisp monospaced tabular figures, `emeraldAccent` / `amberAccent` health indicators, and smooth `60/120Hz` animated spectrum bars.
  - **35mm Projector Overlay**: Sub-pixel AGSL noise grain (`ShaderBrush`), subtle radial optical vignette, and a crisp white/amber reel-change cue ring at 20-second intervals (`BlendMode.Screen` / soft alpha so subtitles and HUD remain 100% legible).
  - **Cine-Oráculo Roulette**: Centered frosted modal with spring-decelerating horizontal card strip, radial spotlight glow behind the winning poster, and 48dp+ accessible Play / Re-spin actions.
- **Interactive Feedback & Motion**:
  - **Accelerometer Guard**: Shake detection only runs while Home or Series tab is visible (`Lifecycle.State.RESUMED`) with a 2.5-second cooldown to prevent accidental double triggers.
  - **Accessibility & Motion Safety**: When `reduceMotion` or `MotionProfile.INSTANT` is active, 35mm shutter flicker, Matrix rain, and roulette spin animations automatically step down to calm static/instant states.

---

### 3. Key Product Decisions & Trade-Offs

- **Decision 1 — Prefix `//` for Search Terminal Commands**
  - *Chosen Approach*: Require `//noir`, `//matrix`, `//prism`, `//vault`, `//clear` (case-insensitive) in `HomeTopSearchBar`.
  - *Why*: Guarantees zero collision with legitimate library searches (e.g., searching for the movie *"The Matrix"* or *"Pinocchio Noir"* still searches normally).
  - *Alternatives Considered*: Matching bare words like `"matrix"`; rejected because it breaks normal catalog search.

- **Decision 2 — Zero-Permission Media3 PCM Tap for Live Audio Spectrum**
  - *Chosen Approach*: Compute a lightweight 12-band peak/RMS audio envelope directly inside the existing Media3 audio processor pipeline whenever the Director's Cut HUD is visible, updating a lock-free `FloatArray` snapshot at ~30–60Hz.
  - *Why*: Android's `Visualizer` API requires `RECORD_AUDIO` permission and often fails on tunneled/offloaded hardware tracks. Tapping Media3's PCM buffer requires **zero runtime permissions**, respects Google Play least-privilege policies, and works reliably for all software/PCM-decoded streams (with a clean fallback indicator if hardware audio offload is active).

- **Decision 3 — Dual Discovery Path for Sensor Egg (Shake + Long-Press)**
  - *Chosen Approach*: Support both accelerometer shake (`Sensor.TYPE_ACCELEROMETER`) and a 1-second long-press on the `"Todo"` category chip in Home.
  - *Why*: Devices without accelerometers (or desktop/streaming emulator setups) can still discover and test all 6 Easter eggs effortlessly.

---

### 4. Technical Architecture & Data Strategy *(Technical Reference)*

- **Architecture & Component Diagram**:

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         PreferencesDataStore                            │
│  unlockedEasterEggs (Set<String> + timestamps)                          │
│  projector35mmEnabled | directorsCutHudEnabled | homeFilter | prismLab  │
└───────────────┬─────────────────────────────────────┬───────────────────┘
                │                                     │
                ▼                                     ▼
┌───────────────────────────────┐     ┌───────────────────────────────────┐
│       LibraryViewModel        │     │          PlayerViewModel          │
│ • Terminal command parser     │     │ • Title 7-tap & Speed long-press  │
│ • Vault state & unlock action │     │ • Live PCM spectrum subscription  │
│ • Cine-Oráculo selector       │     │ • Telemetry snapshot aggregation  │
│ • Cinephile Passport metrics  │     └─────────────────┬─────────────────┘
└───────┬───────────────────────┘                       │
        │                                               ▼
        ▼                               ┌─────────────────────────────────┐
┌───────────────────────────────┐       │         PlayerSandbox           │
│     Home / Stats / Vault      │       │  LumaChannelMixAudioProcessor   │
│ • ShakeDetector (Lifecycle)   │       │  └─▶ 12-band PCM Envelope       │
│ • Noir / Matrix / Prism FX    │       └─────────────────────────────────┘
│ • CinephilePassportSheet      │
│ • SecretVaultSubpage (Hub)    │
└───────────────────────────────┘
```

- **Data Model & State**:
  - **EasterEggRegistry / Enum (`EasterEggId`)**: Defines the 6 canonical IDs (`PROJECTOR_35MM`, `DIRECTORS_CUT_HUD`, `TERMINAL_NOIR_MATRIX`, `CINE_ORACLE`, `CINEPHILE_PASSPORT`, `PRISM_OVERDRIVE_VAULT`), their Spanish titles, categories (Pro Tool vs. Visual Spectacle), cryptic locked hints, and full unlocked documentation.
  - **EasterEggState**: Included in `UserPlayerSettings` / `LibraryUiState` / `PlayerScreenUiState` with `unlockedIds`, `unlockTimestamps`, and active runtime toggles (`projector35mmEnabled`, `directorsCutHudEnabled`, `homeVisualFilter`, `prismOverdriveEnabled`).
  - **CinephilePassportMetrics**: Pure derived model calculated from `WatchStatistics` and `CatalogTitle`s (archetype title, 35mm film meters at 24fps/0.019m per frame = `~27.36m/min`, hours saved at >1.0x speed, and 4 normalized axis scores for the Canvas radar chart).

- **Interactive Component & State Mapping**:
  - **Tap Counter Helper**: Reusable stateful multi-tap detector with configurable tap threshold and reset window (used for 7-tap Video Title in Player, 5-tap Auto IA badge in Stats, and 7-tap Module Health header in System Diagnostics with countdown toast starting at tap 4).
  - **Terminal Interceptor**: `LibraryViewModel.updateHomeSearchQuery` detects exact `//...` commands, dispatches the corresponding state mutation + unlock event, clears the search query cleanly, and posts a notification pill.
  - **GPU Shader & Render Modifiers**:
    - `Modifier.lumaFilmProjector35mm(enabled)` (AGSL `RuntimeShader` on API 33+ with time uniform + Canvas vignette/cue-dot fallback).
    - `Modifier.lumaMatrixCascadeBackdrop(enabled)` (efficient pre-allocated column state in Canvas `onDraw`, lifecycle-gated).
    - `Modifier.lumaCinemaNoirFilter(enabled)` (`ColorMatrix` saturation `0f` + contrast curve via `RenderEffect` on API 31+ or subtle tonal overlay fallback).
    - `Modifier.lumaPrismOverdrive(enabled)` (chromatic dispersion edge glow synced with `LocalDualChromaticPhase`).

- **Verification Plan**:
  - Build verification via `compile_applet` after completing all files.
  - Local JVM unit / Robolectric tests covering Easter egg registry completeness, `Settings` persistence round-trip in `PreferencesDataStore`, terminal command parsing (`//noir`, `//matrix`, `//vault`, normal `"matrix"` search non-interference), `CinephilePassport` calculation logic, and `LumaChannelMixAudioProcessor` PCM spectrum energy calculation.
