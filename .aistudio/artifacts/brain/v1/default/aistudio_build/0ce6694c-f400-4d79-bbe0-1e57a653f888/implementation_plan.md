# Grafeno — Lanzamiento Oficial, Diagnóstico Inteligente y Rebranding Integral

Transformar la aplicación de reproducción y catálogo multimedia en **Grafeno** de cara a su lanzamiento oficial, incorporando su nuevo icono adaptativo oficial y un sistema completo de diagnósticos, gestión unificada de caché, autorización de registro de errores y autorreparación automática sin alterar el comportamiento existente del reproductor ni perder datos guardados.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> **Decisiones confirmadas en Fase 1 y puntos clave para aprobación antes de ejecutar:**
> - **Sistema de errores, caché y diagnóstico**: Confirmado enfoque dual (**Autorreparación automática + Registro local con autorización explícita**).
> - **Cambio de marca (`Grafeno`)**: Confirmado **`Grafeno` en la interfaz de usuario y `Grafeno` en el código fuente** (respetando capitalización *Title Case* `Grafeno` conforme a las políticas de nombre en Google Play, evitando todo mayúsculas en metadatos públicos).
> - **Icono adaptativo Android**: Confirmado **centrado dentro de la zona segura de 66dp sobre fondo negro sólido** para preservar el 100% del logotipo cuadrado redondeado sin recortes en máscaras circulares o *squircle* del launcher.
> - **Identificador de paquete (`applicationId`)**: Para eliminar toda referencia residual a la marca anterior de cara al lanzamiento oficial limpio, se propone actualizar `applicationId` de `com.aistudio.lumacine.lnkzdi` a `com.aistudio.grafeno.lnkzdi` (manteniendo intacto el `namespace` interno de compilación para preservar la compatibilidad estructural). *Nota: si ya tienes una instalación previa que debas actualizar encima sin desinstalar, indícanos conservar el `applicationId` anterior.*

---

## 1. Overview & Core Concept

- **What It Does**:
  1. **Motor de Diagnóstico, Caché Unificada y Autorización de Errores**: Amplía la sección *Sistema y caché* y la capa de aislamiento (`SandboxSupervisor`) con autorización granular para el registro local sanitizado de incidentes, captura segura de excepciones no controladas, diagnóstico integral de almacenamiento/códecs/caché multi-capa (miniaturas, imágenes en disco, consultas de metadatos y registros), y rutinas de autorreparación automática ante fallos recuperables (degradación hardware→FFmpeg, poda de archivos corruptos/huérfanos, reinicio de *circuit breakers* y detección de permisos SAF revocados).
  2. **Rebranding Completo a Grafeno**: Sustituye íntegramente toda mención visible e interna de la marca anterior por **Grafeno** en recursos, manifiesto, tema, navegación, procesadores de audio, almacén de preferencias, base de datos local, cifrado de claves y suite de pruebas automatizadas, ejecutando una migración silenciosa de datos heredados para que el usuario no pierda biblioteca, estadísticas ni ajustes.
  3. **Icono Oficial de Lanzamiento**: Integra la ilustración proporcionada en el sistema de iconos adaptativos (`mipmap-anydpi-v26`) y en todas las densidades raster (`mdpi` a `xxxhdpi`) con variante circular real y limpieza de recursos heredados.
- **Target Audience / Persona**: Usuarios finales de smartphones y tablets Android de gama alta (pantallas 120 Hz, HDR, 2K+) que exigen estabilidad de grado comercial, control transparente sobre permisos y errores, y cero fricción en la reproducción local.
- **Key Value**: Estabilidad autocurativa en producción con trazabilidad autorizada por el usuario y una identidad visual coherente y lista para publicación oficial.

---

## 2. User Experience & Visual Design

- **Key User Flows**:
  1. **Autorización y Gobernanza de Errores (*Ajustes → Sistema y caché*)**:
     - Al entrar, el usuario visualiza un resumen de salud de los 6 módulos aislados, métricas de caché desglosadas por capa y la nueva tarjeta **Autorización y Autorreparación de Errores**.
     - El usuario puede activar o pausar con interruptores independientes: (a) *Registro local de errores autorizado* y (b) *Autorreparación automática de fallos y caché*.
     - Cuando ocurre un fallo en reproducción, escaneo SAF, miniaturas o red de metadatos: si la autorreparación está activa, el sistema aplica la acción correctiva (p. ej., conmutar a decodificación FFmpeg, purgar miniaturas dañadas de 0 bytes o reiniciar proveedores en enfriamiento) y registra el evento como *Autorreparado*.
     - El usuario puede inspeccionar los últimos incidentes en una lista compacta, ejecutar **Diagnosticar y autorreparar**, **Copiar/Compartir informe sanitizado** (sin claves API ni rutas privadas expuestas) o **Limpiar historial de errores**.
  2. **Gestión Unificada de Caché**:
     - Visualiza el espacio ocupado por miniaturas, caché de portadas e imágenes en disco, caché de consultas de metadatos e historial de diagnóstico, permitiendo limpieza selectiva o total con actualización inmediata de contadores.
  3. **Identidad Grafeno y Lanzador**:
     - En la pantalla de inicio del dispositivo y el selector de apps aparece el nombre **Grafeno** junto al icono `G` metálico/azul sobre negro, idéntico al logotipo proporcionado y sin recortes independientemente de la forma de máscara del fabricante.
- **Visual Identity & Theme**:
  - *Aesthetic Direction*: Cristal oscuro de precisión (*Grafeno*), coherente con la paleta de alto contraste y desenfoque vítreo existente.
  - *Color Palette & Mood*: Se preservan íntegramente los tokens de `MaterialTheme.colorScheme` y `LocalGrafenoVisualConfig` (cian glacial `#35C5F4`, azul cobalto `#438EFF`, esmeralda para estados saludables/autorreparados, ámbar para advertencias y coral para errores críticos o limpieza destructiva). Fondo sólido negro puro `#000000` / obsidiana `#05070B` para el icono adaptativo.
  - *Typography & Hierarchy*: Tipografía local bundled existente (`Space Grotesk`, `Inter`, etc.) respetando la escala accesible en `sp`.
  - *Component Styling & Layout*: Tarjetas `FrostedGlassSurface`, mosaicos de métricas compactos (`DiagnosticMetricTile`), interruptores Material 3 con áreas táctiles mínimas de `48.dp`, píldoras de estado (*OK*, *Autorreparado*, *Atención*) y transiciones suaves por debajo de `300ms`.
- **Interactive Feedback & Motion**:
  - Indicadores de progreso durante el diagnóstico completo, píldoras flotantes de confirmación tras autorreparación o exportación de informe, y retroalimentación háptica sincronizada.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: Migración Silenciosa vs. Cambio Directo de Nombres de Almacenamiento**
  - *Chosen Approach*: Renombrar DataStore, base de datos Room, carpeta de caché de miniaturas, alias de cifrado de claves y etiquetas XML sidecar a identificadores `Grafeno`, añadiendo un paso único de migración/compatibilidad de lectura desde los nombres heredados al iniciar.
  - *Why*: Garantiza cero menciones residuales en código y archivos activos sin romper el comportamiento ni borrar bibliotecas, historial de reproducción o claves Gemini ya guardadas.
  - *Alternatives Considered*: Mantener nombres de archivo heredados en disco (descartado porque incumpliría la limpieza total solicitada en código) o borrar y recrear la base de datos (descartado porque destruiría datos del usuario).

- **Decision 2: Privacidad y Sanitización del Registro de Errores**
  - *Chosen Approach*: Almacenamiento estrictamente local en almacenamiento privado excluido de copias de seguridad en la nube, gobernado por interruptor de autorización explícita y con filtro de sanitización que redacta claves API (`AIza...`), tokens y rutas sensibles antes de guardar o compartir.
  - *Why*: Cumple con prácticas de privacidad de Google Play y protege las credenciales del usuario cuando exporta un diagnóstico.
  - *Alternatives Considered*: Enviar telemetría a un servidor externo (innecesario y contrario al enfoque privado/local de la app) o guardar trazas sin filtrar (riesgo de fuga de claves).

- **Decision 3: Encuadre del Icono Adaptativo Android**
  - *Chosen Approach*: Centrar el logotipo cuadrado redondeado dentro de la zona segura de `66dp` del lienzo adaptativo de `108dp` sobre un fondo sólido negro coincidente, y generar bitmaps dedicados para `ic_launcher.png` (cuadrado redondeado) e `ic_launcher_round.png` (máscara circular limpia) en todas las densidades.
  - *Why*: Cumple las especificaciones de Android Adaptive Icons y Google Play evitando que launchers circulares corten las esquinas brillantes del marco original.
  - *Alternatives Considered*: Escalar al 100% de borde a borde dentro de la capa foreground (causaría recorte severo en launchers circulares y *teardrop*).

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

- **Architecture & Component Diagram**:

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                         GrafenoApp & GrafenoTheme                       │
│   (MainActivity + Uncaught Crash Guard + Data Migration Bootstrap)      │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │
        ┌───────────────────────┼───────────────────────┐
        ▼                       ▼                       ▼
┌───────────────────┐  ┌─────────────────────┐  ┌─────────────────────────┐
│  SandboxSupervisor│  │   GrafenoDatabase   │  │   PreferencesDataStore  │
│  + ErrorRegistry  │  │   & GrafenoDao      │  │   (Autorización errores │
│  (Ring Buffer +   │  │   (Migración vault) │  │    & Auto-reparación)   │
│   Sanitizador)    │  └──────────┬──────────┘  └────────────┬────────────┘
└────────┬──────────┘             │                          │
         │                        ▼                          │
         │             ┌─────────────────────┐               │
         └────────────►│  SelfHealEngine &   │◄──────────────┘
                       │  CacheCoordinator   │
                       │ (Player / Thumb /   │
                       │  Coil / Metadata /  │
                       │  SAF Diagnostics)   │
                       └──────────┬──────────┘
                                  │
                                  ▼
                 ┌──────────────────────────────────┐
                 │  SystemDiagnosticsSubpage (UI)   │
                 │  • Autorización & Auto-reparo    │
                 │  • Desglose Multi-Caché          │
                 │  • Bitácora & Exportación Segura │
                 └──────────────────────────────────┘
```

- **Data Model & State**:
  - **Preferencias de diagnóstico (`UserPlayerSettings`)**: Nuevos campos booleanos `errorLoggingAuthorized` (autoriza captura en disco y bitácora detallada) y `autoSelfHealEnabled` (autoriza ejecución automática de acciones correctivas seguras).
  - **Modelo de incidente (`DiagnosticErrorEntry`)**: Identificador único, marca de tiempo, módulo (`SandboxId`), gravedad (`INFO`, `WARNING`, `CRITICAL`), mensaje sanitizado, bandera `wasAutoRepaired`, descripción de acción aplicada y contador de ocurrencias consecutivas.
  - **Reporte unificado (`SystemDiagnosticsReport`)**: Amplía métricas actuales con desglose completo de caché (miniaturas, caché de portadas Coil en disco, caché de consultas de metadatos, archivo de bitácora de errores), conteo de incidentes activos/autorreparados y lista de reparaciones aplicadas en la última auditoría.

- **Interactive Component & State Mapping**:
  - *Interruptores de autorización y autorreparación* → Actualizan `PreferencesDataStore`, sincronizan la política activa en `SandboxSupervisor` / `GrafenoCrashHandler` e inmediatamente habilitan o pausan la persistencia de incidentes (desactivar la autorización ofrece/respeta no registrar nuevos eventos).
  - *Botón "Diagnosticar y autorreparar"* → Ejecuta auditoría de carpetas SAF, códecs hardware/FFmpeg, integridad de archivos de miniaturas (eliminando corruptos/0 bytes y huérfanos), poda por límite de cuota MB, limpieza de caché temporal vencida y verificación de salud de módulos en `Dispatchers.IO`, actualizando `diagnosticsReport` y el banner de estado.
  - *Lista de incidentes y botones de acción* → Permite ejecutar reparación puntual sobre un módulo degradado (p. ej., reiniciar *circuit breaker* de catálogo o revalidar carpeta/caché), exportar informe sanitizado mediante `Intent.ACTION_SEND` o copiar al portapapeles, y limpiar el historial local.
  - *Rebranding y compatibilidad*: Actualización integral de símbolos Kotlin, recursos XML, subtítulos demo, reglas de backup, configuración de Gradle/manifiesto, metadatos de plataforma y pruebas unitarias/Robolectric para validar migración, compilación, icono adaptativo y ausencia de regresiones.
