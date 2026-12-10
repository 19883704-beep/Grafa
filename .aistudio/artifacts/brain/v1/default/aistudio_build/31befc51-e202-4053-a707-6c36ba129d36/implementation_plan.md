# Auditoría Técnica y Plan de Lanzamiento a Producción: Grafeno (APK Web + Open Source Apache 2.0)

## Revisión de Usuario y Decisiones Críticas

Este documento consolida la auditoría técnica integral de **Grafeno** junto con un plan de implementación listo para ejecutar hasta alcanzar el 100% de madurez de producción y distribución en Internet, alineado con tus decisiones confirmadas:

* **Canal de publicación principal:** Distribución directa del APK en web propia (sin depender de las restricciones comerciales de Google Play, pero exigiendo firma verificable, sumas SHA-256 públicas y optimización de tamaño por arquitectura).
* **Protección anti-ingeniería inversa y apertura:** Nivel estándar/normal adecuado para un proyecto **100% código abierto bajo licencia Apache 2.0**, permitiendo que la comunidad audite y colabore en el código mientras el APK de distribución cuenta con R8/ProGuard calibrado, limpieza de logs de depuración y endurecimiento de secretos y almacenamiento local.
* **Modelo de datos y multimedia:** **100% local y sin conexión** como núcleo, complementado con **enlaces seguros HTTPS opcionales** (catálogos abiertos, Gemini BYOK y reproducción opcional de flujos HTTPS validados).
* **Calidad visual y eficiencia (>2K+):** Preservación estricta de texturas, iconos, animaciones y shaders en resolución nativa superior a 2K optimizando el gasto real de CPU, GPU y batería en dispositivos de gama alta.

---

## 1. Auditoría Completa (15 Faltantes Críticos) y Concepto General

El núcleo actual de Grafeno (motor Media3 + NextLib FFmpeg, arquitectura de sandboxes aislados, diseño visual >2K con shaders AGSL y sistema de metadatos offline/IA) es sólido. Sin embargo, para considerarlo **terminado al 100% y listo para publicación pública en Internet**, la auditoría del código revela **15 puntos críticos pendientes**:

### A. Seguridad, Privacidad y Protección Anti-Ingeniería Inversa ("Nivel Normal" + Open Source)

1. **Compilación Release sin R8/ProGuard ni reglas de protección:**
   Actualmente la compilación de producción tiene desactivada la reducción y ofuscación de código (`minify`) y la limpieza de recursos no utilizados, y el archivo de reglas ProGuard contiene únicamente comentarios de plantilla. Publicar así genera un APK innecesariamente pesado y sin optimización de bytecode. Activar R8 de forma segura exige reglas precisas para serialización JSON, entidades de persistencia local, JNI del decodificador FFmpeg y traducción ML Kit, además de eliminación automática de llamadas de registro (`Log`) en versión final.
2. **Exposición de la base de datos local en copias de respaldo:**
   El manifiesto permite respaldos del sistema por defecto. Aunque el almacén de preferencias (donde vive la clave API cifrada) ya está excluido en las reglas de respaldo, la base de datos local (historial de reproducción, rutas de archivos privados y metadatos) sigue expuesta a extracción mediante copias de seguridad externas. Se debe deshabilitar el respaldo automático de la base sensible o excluirla explícitamente de las reglas de extracción de datos.
3. **Endurecimiento del cifrado de claves en reposo y recuperación ante fallos de Keystore:**
   El cifrador de clave API utiliza Android Keystore AES-GCM correctamente, pero conserva compatibilidad silenciosa devolviendo texto heredado sin cifrar si falta el prefijo esperado y devuelve cadena vacía sin aviso si la clave del sistema queda invalidada tras restaurar o actualizar el sistema operativo. Falta migración automática al detectar texto heredado y recuperación guiada cuando el almacén seguro del dispositivo se invalida.
4. **Configuración explícita de red segura y prevención de desvíos DNS/Redirecciones:**
   Falta una política declarativa de seguridad de red en el manifiesto que prohíba tráfico sin cifrar (`HTTP` plano) incluso en versiones antiguas compatibles (Android 7–8). Además, el validador actual bloquea direcciones IP privadas literales en la URL, pero el cliente HTTP de catálogos permite redirecciones automáticas por defecto y no valida la IP real resuelta tras DNS al conectar, dejando una ventana teórica de acceso a red local si un servidor remoto redirige o usa rebinding DNS.
5. **Bóveda Privada Real (Biometría / PIN) frente a archivo de secretos:**
   La app se presenta como reproductor y bóveda multimedia, pero la sección actual de "Bóveda Secreta" funciona únicamente como archivo de Easter Eggs. Falta una **bóveda multimedia privada real** protegida por biometría/PIN del sistema (`BiometricPrompt`), con soporte opcional de bloqueo anti-capturas (`FLAG_SECURE`) mientras está abierta y aislamiento visual de carpetas o títulos marcados como privados.

### B. Funciones Pendientes y Funcionamiento en Android Real (Android 13–16)

6. **Brecha de permisos en el escáner de galería (MediaStore):**
   La detección automática de videos de galería vía MediaStore está activada por defecto en preferencias y cuenta con interruptor en ajustes, pero la aplicación no declara permisos de lectura de medios ni implementa un flujo de solicitud en tiempo de ejecución ni integración con el selector visual del sistema. En consecuencia, en dispositivos reales con Android 10+ la consulta solo ve archivos creados por la propia app y falla silenciosamente para el resto de la galería.
7. **Soporte real de "Enlaces Seguros Opcionales" (Stream HTTPS):**
   Para cumplir el modelo *100% local + enlaces seguros opcionales*, hoy el filtro de entrada bloquea cualquier enlace remoto y no existe interfaz en la biblioteca para añadir, validar, previsualizar ni reproducir una URL HTTPS segura opcional (por ejemplo un enlace directo a MP4/MKV/HLS bajo TLS). Falta una puerta de entrada específica para enlaces HTTPS validados y sanitizados.
8. **Ausencia de Sesión Multimedia (Notificación, Pantalla de Bloqueo y Bluetooth):**
   La dependencia de sesión multimedia de Media3 está comentada. Al no existir `MediaSession`, la app carece de controles en la cortina de notificaciones y pantalla de bloqueo, no responde a botones físicos de auriculares o Bluetooth, y no ofrece modo de reproducción de audio en segundo plano con pantalla apagada.
9. **Capítulos embebidos en contenedores MKV/MP4 vs. lista de episodios:**
   El botón de capítulos en el reproductor abre actualmente el carrusel de episodios de una serie, pero los archivos individuales (películas o videos largos con marcadores internos de capítulos MKV/MP4) no muestran ni permiten saltar entre sus capítulos reales embebidos.
10. **Resiliencia en extracción de metadatos y disponibilidad de ASR sin red:**
    El escáner SAF inicia los videos nuevos con duración y resolución en cero hasta que termina la cola de miniaturas (`MediaMetadataRetriever` con timeout), lo cual puede fallar en contenedores MKV/AV1 complejos; se requiere respaldo de extracción rápida de duración/pistas vía Media3/FFmpeg. Asimismo, la función de subtítulos en tiempo real offline requiere explicar con claridad al usuario si el dispositivo carece de motor de reconocimiento de voz sin red instalado (disponible nativamente solo en dispositivos con Android 13+ y paquete offline compatible).

### C. Código, Rendimiento 2K+, Open Source y Publicación Web

11. **Incumplimiento de requisitos de proyecto Open Source Apache 2.0 y limpieza del repositorio:**
    Para publicar el código al 100% bajo Apache 2.0 faltan: archivo de licencia oficial, archivo `NOTICE` con atribuciones de dependencias de terceros (Media3, FFmpeg/NextLib, ML Kit, Coil), guía de contribución, política de seguridad y declaración de privacidad offline. Además permanecen en la raíz del proyecto un archivo residual vacío, alrededor de dos docenas de capturas de pantalla antiguas de desarrollo y plugins/comentarios heredados de servicios en la nube no utilizados que deben retirarse para no confundir a colaboradores ni inflar el repositorio.
12. **Riesgo de pérdida de datos en base de datos local (Room):**
    La base de datos está en versión 4 con migraciones parciales (faltan pasos iniciales verificados), exportación de esquema desactivada y destrucción automática de todas las tablas activada si ocurre un desajuste de versión. Cualquier actualización futura en manos de usuarios reales podría borrar toda su biblioteca y progreso.
13. **Falta de Internacionalización (i18n ES/EN) y texto incrustado en código:**
    Aunque existe un archivo de recursos en español con ~40 cadenas, la inmensa mayoría de textos visibles de pantallas, ajustes, diagnóstico y reproductor están escritos directamente en código Kotlin y no existe traducción al inglés para distribución pública internacional en Internet.
14. **Cuellos de botella de GPU/CPU en efectos >2K y herencia de marca antigua:**
    En el motor de efectos visuales, el modificador de barrido anamórfico instancia un objeto `ShaderBrush` nuevo en cada cuadro dentro del bloque de dibujo a 120 Hz, y el post-procesado de nitidez de iconos crea capas `Offscreen` con shader por cada icono visible en listas largas, incrementando el uso de ancho de banda de GPU innecesariamente. También falta acoplar la tasa de refresco global al estado térmico real y limpiar referencias internas heredadas del nombre anterior ("lumacine") en almacenes de datos, copias de seguridad y metadatos NFO, además de añadir la capa monocromática en el icono adaptativo para Android 13+.
15. **Infraestructura de distribución Web APK, firma reproducible y pruebas de regresión:**
    Para publicar el APK directamente en web propia falta un pipeline automatizado (por ejemplo GitHub Actions) que genere APK universales o divididos por ABI (`arm64-v8a` / `armeabi-v7a` reduciendo significativamente el peso del paquete con FFmpeg nativo), firme mediante secretos de CI sin exponer llaves, publique sumas de verificación SHA-256 para descarga segura y ejecute pruebas automatizadas sobre navegación, migraciones de Room y seguridad.

---

## 2. Experiencia de Usuario y Diseño Visual

* **Icono Adaptativo Completo (>2K y Android 13+):** Conservar el arte de alta resolución actual del lanzador añadiendo soporte nativo de capa monocromática para que el icono se adapte automáticamente a los temas dinámicos de pantalla de inicio.
* **Flujo Claro de Permisos de Galería:** En lugar de fallar en silencio, ofrecer al usuario un acceso transparente en un toque desde el interruptor de galería: solicitud clara del permiso de lectura de videos (con explicación de uso 100% local) o apertura directa del selector visual del sistema sin permisos si prefiere aislamiento total.
* **Entrada de "Enlace Seguro (HTTPS)":** Añadir una acción dedicada junto a "Abrir archivo" para reproducir o guardar enlaces HTTPS opcionales, mostrando validación instantánea del dominio y estado TLS antes de lanzar el reproductor.
* **Bóveda Privada Auténtica:** Separar conceptualmente el "Archivo Secreto" (Easter Eggs) de la nueva **Bóveda Privada**, protegida con desbloqueo biométrico o PIN del dispositivo y protección de pantalla opcional al mostrar contenido oculto.
* **Idioma Español / Inglés:** Selector automático según idioma del sistema (Español e Inglés completos desde recursos XML), permitiendo adopción global desde el lanzamiento en Internet.

---

## 3. Decisiones Clave de Producto y Compromisos

| Decisión | Elección Recomendada | Alternativa y Compromiso |
| :--- | :--- | :--- |
| **Nivel de protección + Open Source** | R8/ProGuard en modo estándar (reducción de recursos, limpieza de logs, conservación de trazas limpias) + Apache 2.0 transparente. | Ofuscación extrema comercial: rompería el espíritu abierto Apache 2.0 y dificultaría la depuración comunitaria sin aportar seguridad real frente a código público. |
| **Acceso a Galería Local** | Flujo dual: SAF por carpetas + permiso explícito opcional de galería (`READ_MEDIA_VIDEO` / legado `READ_EXTERNAL_STORAGE`) solo cuando el usuario activa la detección automática, dado que el APK se distribuye por web propia. | Solo Photo Picker: garantiza cero permisos pero impide escanear colecciones completas organizadas en carpetas del almacenamiento. |
| **Distribución de APK Web** | Generar APK dividido principal para `arm64-v8a` (gama alta, peso muy reducido) + APK universal de respaldo, publicados con firma oficial y hash SHA-256. | Solo APK universal: incluye librerías nativas FFmpeg de todas las arquitecturas, duplicando el tamaño de descarga sin beneficio en móviles modernos. |
| **Bóveda Privada vs. Cifrado de Video** | Bloqueo de acceso por biometría/PIN + aislamiento en biblioteca y bloqueo de capturas para privacidad ágil con archivos 4K multi-GB. | Cifrar archivos de video completos de 10–40 GB en almacenamiento: penalizaría gravemente la CPU/GPU, duplicaría espacio y degradaría el streaming local sin cortes. |

---

## 4. Arquitectura Técnica, Fases de Implementación y Estrategia de Datos

### Diagrama de Arquitectura Objetivo

```
┌──────────────────────────────────────────────────────────────────────────────┐
│                         CAPA DE PRESENTACIÓN (Compose >2K)                   │
│  Biblioteca & Bóveda Biometrica │ Reproductor + Capítulos │ Ajustes (ES/EN)  │
│  [Entrada Enlace HTTPS Seguro]  │ [Motor Shaders Caché]   │ [Diagnóstico]    │
└───────────────┬─────────────────────────────────┬────────────────────────────┘
                │                                 │
┌───────────────▼──────────────────┐  ┌───────────▼────────────────────────────┐
│   SEGURIDAD Y ACCESO LOCAL       │  │   MOTOR DE REPRODUCCIÓN & SESIÓN       │
│ • Validador Red + DNS Anti-SSRF  │  │ • Media3 ExoPlayer + NextLib FFmpeg    │
│ • Política Network Security TLS  │  │ • MediaSessionService (Notif/Lock/BT)  │
│ • Android Keystore AES-GCM       │  │ • Extractor Capítulos MKV/MP4          │
│ • Permisos Galería + SAF         │  │ • Subtítulos Live Offline (ML Kit)     │
└───────────────┬──────────────────┘  └───────────┬────────────────────────────┘
                │                                 │
┌───────────────▼─────────────────────────────────▼────────────────────────────┐
│              PERSISTENCIA ROBUSTA Y DISTRIBUCIÓN ABIERTA                     │
│ • Base Local Room (Esquemas Exportados + Migraciones Verificadas, Sin Backup)│
│ • DataStore Cifrado (Preferencias y Clave BYOK Sin Texto Heredado Plano)     │
│ • Release: R8/ProGuard Calibrado · Splits arm64-v8a · Apache 2.0 + SHA-256   │
└──────────────────────────────────────────────────────────────────────────────┘
```

### Fases de Implementación (Orden Sugerido para 100% Producción)

* **Fase 1 — Seguridad, Base de Datos y Protección Release (P0):**
  * Desactivar respaldo automático en la base de datos local; habilitar exportación de esquemas Room, eliminar destrucción automática de tablas y escribir migraciones completas verificadas.
  * Añadir política explícita de seguridad de red (bloqueo total de HTTP en texto plano en todos los niveles de API), endurecer el cliente HTTP deshabilitando redirecciones abiertas no validadas y verificar IPs resueltas por DNS para bloquear rangos privados.
  * Endurecer el cifrador de claves API migrando o descartando formatos no cifrados y notificando si el Keystore requiere reingreso.
  * Configurar R8/ProGuard en build de release (`isMinifyEnabled = true`, `isShrinkResources = true`), añadir reglas de conservación seguras (Kotlin Serialization, FFmpeg/NextLib JNI, Room, ML Kit), eliminar logs en producción y limpiar plugins de nube sin uso.

* **Fase 2 — Funciones Faltantes de Producto y Permisos Reales (P1):**
  * Implementar flujo real de permisos en tiempo de ejecución para detección de galería (con diálogo explicativo y respaldo limpio hacia SAF/Photo Picker).
  * Añadir módulo de **Bóveda Privada** protegida mediante biometría/PIN del sistema y soporte de ocultación en pantalla reciente/capturas.
  * Habilitar entrada y validación segura de **enlaces opcionales HTTPS** para reproducción directa y guardado opcional en biblioteca.
  * Activar `MediaSession` de Media3 con controles en pantalla de bloqueo, notificación de reproducción, soporte de auriculares Bluetooth y opción de audio en segundo plano; añadir extracción de capítulos embebidos en contenedores de video.

* **Fase 3 — Optimización 2K+ GPU/CPU, Limpieza de Código e Internacionalización (P2):**
  * Eliminar asignaciones por cuadro de `ShaderBrush` dentro de bloques de dibujo a 120 Hz y optimizar el post-procesado de iconos en listas grandes evitando capas `Offscreen` redundantes en elementos fuera de foco; enlazar la frecuencia de pantalla del Activity con el perfil térmico y modo de energía resuelto.
  * Dividir los componentes de código más extensos (>1,000 líneas) en módulos cohesivos (<500 líneas) y unificar la identidad de marca eliminando referencias internas heredadas en almacenamiento y configuraciones.
  * Extraer cadenas visibles de Compose y ViewModels a recursos XML bilingües (Español + Inglés) y completar la capa monocromática del icono adaptativo.

* **Fase 4 — Empaquetado Open Source Apache 2.0 y Publicación Web (P3):**
  * Incorporar licencia Apache 2.0, avisos legales de componentes abiertos de terceros, guía de contribución, política de privacidad local, limpieza de archivos residuales y capturas obsoletas del repositorio.
  * Configurar compilación por ABI (`arm64-v8a` + universal), flujo de publicación reproducible con firma segura fuera del repositorio, archivo de verificación SHA-256 para tu página web y ampliación de pruebas automatizadas (migraciones Room, seguridad de enlaces y flujos críticos).

### Estrategia de Salvaguardas de Seguridad en Producción
* **Red 100% cifrada y defensa ante enlaces maliciosos:** Todo enlace opcional externo y catálogo remoto exige HTTPS estricto con validación tanto de nombre de host como de dirección IP resuelta y sin redirecciones inseguras.
* **Cero fugas de credenciales ni datos de biblioteca:** La clave API opcional permanece cifrada por hardware en el dispositivo, la base de datos local queda fuera de copias de respaldo externas y los logs sensibles se suprimen en la compilación final.
* **Privacidad verificable en código abierto:** La app opera sin telemetría ni rastreadores ocultos; la biometría del sistema protege los contenidos privados y cada APK descargable desde tu web podrá comprobarse contra su firma criptográfica y suma SHA-256 pública.
