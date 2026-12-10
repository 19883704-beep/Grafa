# Grafeno — Lanzamiento Oficial, Identidad Visual y Sistema Inteligente de Diagnósticos, Caché y Auto-Recuperación

Plan maestro para consolidar la versión de lanzamiento de **Grafeno**: migración total de marca desde LumaCine (UI, código interno y metadatos sin pérdida de datos), adaptación del nuevo emblema **G** a las especificaciones oficiales de iconos adaptativos Android, y evolución del módulo *Sistema y caché* hacia un motor real de **auto-recuperación de errores, historial local persistente y caché inteligente**.

---

## User Review & Critical Decisions

> [!IMPORTANT] Todas las decisiones clave de producto quedaron confirmadas en la entrevista inicial y se aplicarán íntegramente durante la ejecución.

- **Gestión de errores, diagnósticos y caché (Confirmado)**: Motor de **auto-recuperación de errores, historial local persistente y caché inteligente** con controles granulares y reporte técnico sanitizado.
- **Alcance del cambio de nombre a Grafeno (Confirmado)**: **"Grafeno"** en todos los textos visibles de la interfaz, recursos y manifiesto, y **`grafeno`** en identificadores internos de código, base de datos, caché y esquema de aplicación (`applicationId`), migrando datos previos para no afectar el comportamiento ni el progreso del usuario.
- **Icono adaptativo de Android (Confirmado)**: Adaptar la **"G"** luminosa del arte adjunto al centro dentro de la zona segura de Android (`66 dp`) sobre un **fondo negro puro (`#000000`)** adaptativo, acompañado de iconos raster y circulares completos en todas las densidades (`mdpi` a `xxxhdpi`).

---

## 1. Overview & Core Concept

- **What It Does**:
  1. **Rebrand integral a Grafeno**: Elimina cualquier referencia residual a LumaCine en pantallas, ajustes, video demo, bóveda de secretos, agentes de red, Room, DataStore, temas y configuración de compilación, manteniendo compatibilidad de migración con datos y archivos NFO existentes.
  2. **Icono oficial Grafeno (Android Adaptive & Legacy)**: Transforma el emblema adjunto en un icono adaptativo nativo que luce nítido en máscaras circulares, cuadradas redondeadas y *squircles* de gama alta, sin bordes recortados ni artefactos de compresión.
  3. **Sistema de Diagnósticos, Caché Inteligente y Auto-Recuperación**: Convierte el panel pasivo de módulos aislados en un centro operativo en vivo que detecta fallos de códecs, miniaturas corruptas, permisos SAF revocados, bloqueos de red y cierres inesperados; aplica recuperación automática cuando es seguro, conserva un historial local auditado y gestiona múltiples cachés con presupuesto inteligente.
- **Target Audience / Persona**: Usuarios de smartphones Android de gama alta (pantallas 120 Hz / AMOLED / >2K) que buscan un reproductor multimedia cinematográfico listo para distribución oficial, resiliente ante archivos complejos y libre de mantenimiento manual tedioso.
- **Key Value**: Cero fricción en reproducción y mantenimiento (el sistema repara fallos recuperables por sí solo, mantiene la caché saludable y protege los datos del usuario bajo la identidad final de **Grafeno**).

---

## 2. User Experience & Visual Design

- **Key User Flows**:
  1. **Lanzador e identidad global**: El usuario ve el nuevo icono adaptativo de **Grafeno** (G cristalina con brillo azul eléctrico sobre negro `#000000`) y el nombre `Grafeno` en el launcher, selector de apps, cabecera de Bóveda Secreta, video de referencia 2K y ajustes de escaneo.
  2. **Auto-recuperación transparente en reproducción y biblioteca**:
     - Si un video falla con decodificación por hardware durante la reproducción, el motor intenta automáticamente la recuperación por software FFmpeg (con guarda anti-bucle de un intento por archivo), notifica brevemente mediante la píldora flotante y registra el evento como *Recuperado automáticamente*.
     - Si la extracción de una miniatura expira o genera un archivo corrupto de 0 bytes, la caché inteligente lo purga en el acto y registra la incidencia sin bloquear la interfaz.
     - Si ocurre una excepción no capturada en un hilo secundario o cierre previo, queda registrada en el historial local antes de cerrar para mostrarse en el próximo diagnóstico.
  3. **Panel "Sistema y caché" renovado (Ajustes → Sistema y caché)**:
     - **Tarjeta de Salud Global e Índice de Caché**: Indicador visual de estado del sistema (Óptimo / Atención / Recuperado) con métricas en tiempo real de almacenamiento SAF, códecs HW/FFmpeg, uso combinado de caché (Miniaturas 2K, Pósters Coil, Metadatos IA y temporales) y botón principal **"Optimización inteligente"**.
     - **Controles de Auto-Recuperación y Caché Inteligente**: Interruptores dedicados para activar/desactivar la auto-recuperación de errores de reproducción/extracción, la limpieza automática inteligente de caché y la captura local de fallos.
     - **Historial Local de Errores y Recuperaciones**: Lista cronológica filtrable (Todos / Recuperados / Alertas) con código de módulo, hora, causa legible, acción automática ejecutada y botón para limpiar historial o copiar un **reporte diagnóstico sanitizado** (sin claves API ni rutas sensibles).
     - **Estado de Módulos Aislados**: Conserva el toque séxtuple/séptimo en el encabezado para el secreto de la Bóveda, ahora enriquecido con el último tiempo de recuperación y botón de restablecimiento de *circuit breakers* de proveedores.

- **Visual Identity & Theme**:
  - *Aesthetic Direction*: Cinematográfico de precisión ("Grafeno Cristal"), coherente con los 10 presets visuales de la app (por defecto *Cristal Ártico* sobre obsidiana dinámica a 120 Hz).
  - *Color Palette & Mood*: Mantiene el sistema semántico existente (`GrafenoVisualConfig` / `MaterialTheme.colorScheme`), destacando el estado saludable en esmeralda (`emeraldAccent`), auto-recuperación en cian/acento activo (`accentColor`), advertencias en ámbar (`amberAccent`) y fallos críticos en coral (`coralAccent`). Para el icono adaptativo: fondo `#000000` absoluto para integración total en pantallas AMOLED y launchers oscuros.
  - *Typography & Hierarchy*: Conserva las tipografías locales Bundled (`Space Grotesk`, `Inter`, `JetBrains Mono` para códigos de error, telemetría de caché y marcas temporales) respetando `sp` y escalado accesible.
  - *Component Styling & Layout*: Superficies `FrostedGlassSurface`, mosaicos de métricas compactos con `minimumInteractiveComponentSize()` (`>= 48.dp`), `AnimatedVisibility` / `spring()` bajo 300 ms, `WindowInsets.safeDrawing` y adaptabilidad `Compact / Medium / Expanded`.

- **Interactive Feedback & Motion**:
  - Píldora flotante sincronizada con hápticos al completar una optimización inteligente, copiar reporte técnico o ejecutar una auto-recuperación de códec en el reproductor.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1 — Migración segura de nombres internos (`lumacine` → `grafeno`)**:
  - *Chosen Approach*: Renombrar clases, propiedades de tema, canal PiP, carpeta de miniaturas (`grafeno_thumbs`), base Room (`grafeno_vault.db`) y DataStore (`grafeno_settings`) manteniendo el `namespace` base de Android (`com.example`) para no fracturar la estructura de paquetes generados ni los recursos `R`, e incorporar una migración automática única de archivos previos (`lumacine_vault.db`, `lumacine_settings.preferences_pb`, `lumacine_thumbs` y lectura compatible de etiquetas `<lumacine_*>` en archivos NFO).
  - *Why*: Cumple el cambio total a `Grafeno`/`grafeno` en código y datos nuevos, garantizando que usuarios con instalaciones previas no pierdan biblioteca, historial ni secretos desbloqueados.
  - *Alternatives Considered*: Renombrar solo el string visible (descartado por solicitud del usuario de limpiar también el código interno) o cambiar el `namespace` raíz de todos los archivos Kotlin (alto riesgo de regresiones sin beneficio funcional).

- **Decision 2 — Persistencia del historial de errores y auto-recuperación**:
  - *Chosen Approach*: Almacenar un búfer circular atómico en archivo JSON privado (`grafeno_diagnostics_log.json`, máximo 120 eventos) gestionado por un monitor dedicado (`GrafenoDiagnosticsStore`) en lugar de añadir una tabla pesada en Room que obligaría a subir la versión de esquema solo para telemetría efímera.
  - *Why*: Permite capturar incluso errores tempranos de inicialización o fallos de la propia base de datos Room y fallos no capturados (`UncaughtExceptionHandler`) sin depender de que Room esté abierto ni bloquear el hilo principal.
  - *Alternatives Considered*: Tabla adicional en Room (descartada porque si falla el módulo `DATABASE`, no podría registrar su propio error).

- **Decision 3 — Adaptación del icono adjunto a las reglas de Android Adaptive Icons**:
  - *Chosen Approach*: Procesar la imagen fuente de alta resolución extrayendo la **"G"** central y difuminando suavemente el borde de su cápsula oscura hacia `#000000` puro en un lienzo transparente/negro de alta resolución (`1024×1024`), colocado dentro de un `<layer-list>` centrado en `66 dp` sobre `ic_launcher_background` sólido `#000000`, además de generar `ic_launcher.png` cuadrado y `ic_launcher_round.png` con máscara circular RGBA real en `mdpi`–`xxxhdpi` (eliminando cualquier `.webp` heredado).
  - *Why*: Evita el efecto indeseado de "cuadrado pequeño dentro de círculo" en launchers Pixel/OneUI y cumple estrictamente las reglas de `app-icon-generation` y Google Play (`<= 30` caracteres, sin ALL CAPS en título visible "Grafeno", sin `.webp` conflictivos).

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

- **Architecture & Component Diagram**:

```text
┌───────────────────────────────────────────────────────────────────────────┐
│                         GrafenoApp (Application)                          │
│  • Migración legacy (DB / DataStore / Thumbs) + Crash Guard pre-lanzam.   │
│  • onTrimMemory() -> SmartCacheCoordinator (poda segura en background)    │
└───────────────────────────────┬───────────────────────────────────────────┘
                                │
        ┌───────────────────────┼───────────────────────┐
        ▼                       ▼                       ▼
┌───────────────────┐  ┌─────────────────────┐  ┌──────────────────────────┐
│ SandboxSupervisor │  │ GrafenoErrorMonitor │  │  SmartCacheCoordinator   │
│ • runIsolated()   │─▶│ • Búfer circular    │  │ • grafeno_thumbs (2K+)   │
│ • Estado módulos  │  │   JSON atómico      │  │ • image_cache (Coil)     │
│ • Dispatchers     │  │ • Política de auto- │  │ • Limpieza huérfanas y   │
│   acotados        │  │   recuperación      │  │   archivos 0-byte/rotos  │
└─────────┬─────────┘  └──────────┬──────────┘  └─────────────┬────────────┘
          │                       │                           │
          ▼                       ▼                           ▼
┌───────────────────────────────────────────────────────────────────────────┐
│               PlayerSandbox / ThumbnailSandbox / Repository               │
│  • Auto-fallback HW -> FFmpeg (1 intento/URI)  • Reset Circuit Breakers   │
│  • Purga de miniaturas corruptas               • Auditoría integral       │
└─────────────────────────────────┬─────────────────────────────────────────┘
                                  │ StateFlow (UDF)
                                  ▼
┌───────────────────────────────────────────────────────────────────────────┐
│             LibraryViewModel & SystemDiagnosticsSubpage (UI)              │
│  • Salud de caché multi-capa  • Toggles de auto-recuperación              │
│  • Historial filtrable        • Exportación sanitizada al portapapeles    │
└───────────────────────────────────────────────────────────────────────────┘
```

- **Data Model & State**:
  - `DiagnosticErrorEvent`: `id`, `timestampMs`, `sandboxId`, `severity` (`INFO`, `WARNING`, `ERROR`, `CRITICAL`), `code`, `message`, `technicalDetail`, `recoveryAction`, `outcome` (`AUTO_RECOVERED`, `ACTIVE_ALERT`, `RESOLVED`), `isCrashCapture`.
  - `SmartCacheBreakdown`: desglose en bytes y conteo de archivos para Miniaturas 2K+, Caché de imágenes (Coil), Entradas de caché de metadatos IA y Temporales/Logs, más `corruptFilesRemoved` y `healthScore` (0–100).
  - `SystemDiagnosticsReport`: ampliado con desglose de caché multi-capa, conteo de eventos recuperados automáticamente, alertas activas y estado de salud global.
  - `UserPlayerSettings` / `PreferencesDataStore`: nuevas preferencias `enableAutoErrorRecovery` (default `true`), `enableAutoSmartCache` (default `true`) y `enableLocalCrashCapture` (default `true`).

- **Interactive Component & State Mapping**:
  - **Botón "Optimización inteligente"**: Ejecuta auditoría SAF/códecs + elimina miniaturas huérfanas y archivos corruptos de 0 bytes + poda caché por encima del límite configurado + limpia temporales antiguos + resetea *circuit breakers* expirados, actualizando métricas y mostrando píldora de resumen.
  - **Interruptores de Auto-Recuperación y Caché Inteligente**: Persisten en `GrafenoSettings` (`DataStore`) y gobiernan en tiempo real la estrategia de `PlayerSandbox`, `ThumbnailSandbox` y `GrafenoApp.onTrimMemory()`.
  - **Historial de Errores (Filtros + Limpiar + Copiar Reporte)**: Permite filtrar entre *Todos*, *Auto-recuperados* y *Alertas*, inspeccionar el detalle técnico de cada incidencia, limpiar el registro local o copiar un diagnóstico de texto sanitizado (redacta automáticamente claves API o rutas privadas) para soporte de lanzamiento.
  - **Reproductor (`PlayerViewModel` / `PlayerSandbox`)**: Intercepta fallos de decodificación hardware, invoca `retryWithFfmpegFallback()` automáticamente si la auto-recuperación está activa y no se ha reintentado ese URI en la sesión, emite confirmación visual sutil y actualiza el evento en `GrafenoErrorMonitor` como `AUTO_RECOVERED`.
  - **Rebrand & Icono**: Actualiza `strings.xml`, `themes.xml`, `AndroidManifest.xml`, `settings.gradle.kts`, `app/build.gradle.kts` (`applicationId`), `metadata.json`, recursos `raw`/NFO, clases/objetos `Grafeno*` y tests unitarios/Robolectric para garantizar compilación y pruebas en verde.
