# Grafeno

Reproductor de video modular y biblioteca offline-first para Android construido con **Kotlin**, **Jetpack Compose** y **Material Design 3**, diseñado con superficies de cristal translúcido dinámico, animaciones fluidas de hasta 120 Hz, motor **Media3 + NextLib FFmpeg**, capítulos MP4/MKV embebidos, audio en segundo plano, Bóveda Privada biométrica, soporte de subtítulos externos y traducción offline ML Kit.

---

## Características principales

- **Catálogo local estilo streaming**: Agrupación automática de películas, series y anime por temporadas y episodios (`CatalogGrouper` y `MediaClassifier`), sección *Seguir viendo*, vista destacada y detalle de títulos.
- **Bóveda Privada con biometría y `FLAG_SECURE`**: Oculta títulos sensibles fuera del catálogo principal, estadísticas y listas de episodios detrás de `BiometricPrompt` (huella, rostro o PIN/patrón del sistema), bloquea capturas de pantalla/miniaturas de recientes y se bloquea automáticamente al salir de la bóveda.
- **Reproductor Media3 + FFmpeg con audio en segundo plano**: Decodificación prioritaria por hardware con respaldo por software (`nextlib-media3ext`), servicio `GrafenoPlaybackService` (`MediaSessionService`) para audio en segundo plano con controles multimedia en notificación, soporte Picture-in-Picture (PiP), relación de aspecto, velocidad, mezcla de canales y gestos táctiles.
- **Capítulos embebidos (MP4 & MKV)**: Extractor binario `VideoChapterExtractor` compatible con átomos ISO-BMFF `moov → udta → chpl` y Matroska/WebM EBML `Chapters → EditionEntry → ChapterAtom` sin dependencias externas pesadas.
- **Enlaces de stream HTTPS públicos (opcional)**: Reproduce streams `.mp4`, `.m3u8` o `.mpd` validados por `UriSecurityValidator` con protección anti-SSRF en DNS y bloqueo de HTTP plano o IPs privadas.
- **Subtítulos, traducción offline y miniaturas**: Subtítulos externos (`.srt`, `.vtt`, `.ass`) con diseñador tipográfico, traducción offline opcional mediante **Google ML Kit**, caché de miniaturas y paleta de acento dinámico (`androidx.palette`).
- **Motor de metadatos e IA opcional**: Lectura/escritura SAF + archivos `.nfo` protegidos contra XXE, catálogos públicos y soporte opcional **Bring-Your-Own Gemini API Key** cifrada en reposo con **AndroidKeyStore AES-256-GCM**.
- **Internacionalización e ícono adaptativo**: Recursos completos en Español (`values/strings.xml`) e Inglés (`values-en/strings.xml`) e ícono adaptativo monocromo para Android 13+ Material You.
- **Caché unificado, autorreparación y registro autorizado**: Gestión de almacenamiento en tiempo real, autorreparación de módulos degradados y registro local sanitizado bajo autorización del usuario.

---

## Requisitos para compilar

1. **Java Development Kit (JDK) 21** (recomendado: **Eclipse Temurin 21** u **OpenJDK 21**).
   - Gradle `9.3.1` y AGP `9.1.1` requieren JDK 21 (bytecode destino **Java 11**).
2. **Android Studio** reciente con soporte para AGP `9.1.1` / SDK `36` o **Android Command-line Tools**.
3. **Componentes del Android SDK**:
   - **Android SDK Platform 36** (`compileSdk = 36`, `minorApiLevel = 1`)
   - **Android SDK Build-Tools 36.0.0**
   - **Android SDK Platform-Tools**
4. **Git** y conexión a Internet en la primera compilación para descargar artefactos de Google Maven y Maven Central.

---

## Versiones del stack y dependencias

| Componente | Versión |
|---|---|
| **Application ID** | `com.aistudio.grafeno.xmwmmp` |
| **Gradle Wrapper** | `9.3.1` |
| **Android Gradle Plugin (AGP)** | `9.1.1` |
| **Kotlin** | `2.4.21` |
| **KSP (Kotlin Symbol Processing)** | `2.3.14` |
| **JDK (Entorno de compilación)** | `21` (Source/Target `Java 11`) |
| **Compile SDK / Target SDK** | `36` (`minorApiLevel = 1`) |
| **Min SDK** | `24` (Android 7.0) |
| **Jetpack Compose BOM** | `2024.09.00` |
| **AndroidX Core KTX** | `1.18.0` |
| **Activity Compose** | `1.10.1` |
| **Biometric (`androidx.biometric`)** | `1.1.0` |
| **Lifecycle (Runtime / ViewModel Compose)** | `2.8.7` |
| **Navigation Compose** | `2.8.9` |
| **Room (Runtime / KTX / Compiler / Testing)** | `2.7.0` |
| **DataStore Preferences** | `1.1.7` |
| **DocumentFile (SAF)** | `1.1.0` |
| **Palette KTX** | `1.0.0` |
| **Media3 (`exoplayer`, `ui-compose`, `session`, `common`, `extractor`)** | `1.11.1` |
| **NextLib Media3 FFmpeg (`nextlib-media3ext`)** | `1.11.1-0.19.0` |
| **Google ML Kit Translate** | `17.0.3` |
| **Coil Compose** | `2.7.0` |
| **OkHttp** | `4.10.0` |
| **Kotlinx Coroutines (Core / Android)** | `1.10.2` |
| **Kotlinx Serialization JSON** | `1.8.0` |
| **Secrets Gradle Plugin** | `2.0.1` |
| **JUnit / Robolectric / Coroutines Test** | `4.13.2` / `4.16.1` / `1.10.2` |
| **AndroidX Test (Core / JUnit / Runner / Espresso)** | `1.6.1` / `1.3.0` / `1.6.2` / `3.7.0` |

---

## Configuración inicial

### 1. Archivo de secretos (`.env` / `.env.example`)
El módulo `:app` utiliza `secrets-gradle-plugin` leyendo `.env` (ignorado por Git) y `.env.example` como respaldo. La API key opcional de Gemini también puede ingresarse directamente dentro de la app desde **Ajustes → Biblioteca e IA** (cifrada localmente con AndroidKeyStore).

### 2. SDK local (`local.properties`)
Al abrir el proyecto en Android Studio, el IDE generará `local.properties`. Desde CLI, define `ANDROID_SDK_ROOT` o crea `local.properties` localmente:
```properties
sdk.dir=/ruta/a/tu/Android/Sdk
```

### 3. Firma de compilación (`debug.keystore` y `release`)
- **Debug (`debugConfig`)**: `app/build.gradle.kts` usa `${rootDir}/debug.keystore` (alias `androiddebugkey`, contraseña `android`).
- **Release**: Lee `KEYSTORE_PATH`, `STORE_PASSWORD` y `KEY_PASSWORD` desde variables de entorno (alias `upload`). Para generar APKs divididos por ABI más Universal APK:
  ```bash
  ./gradlew :app:assembleRelease -PenableAbiSplits=true
  ```

---

## Comandos para compilar y probar

```bash
# Ejecutar pruebas unitarias y Robolectric (JVM local)
./gradlew :app:testDebugUnitTest

# Compilar APK Debug
./gradlew :app:assembleDebug

# Verificar Android Lint
./gradlew :app:lintDebug
```

---

## Documentación y licencia

- **Licencia**: [Apache License 2.0](LICENSE) y atribuciones en [NOTICE](NOTICE)
- **Seguridad**: [SECURITY.md](SECURITY.md)
- **Privacidad**: [PRIVACY.md](PRIVACY.md)
- **Contribuir**: [CONTRIBUTING.md](CONTRIBUTING.md)
