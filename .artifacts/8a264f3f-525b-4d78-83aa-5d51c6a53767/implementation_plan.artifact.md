# Plan de Implementación: Suite de Pruebas de UI de Compose (Propuesta A)

Diseñar e implementar una suite de pruebas de interfaz de usuario instrumentadas (`androidTest`) utilizando `ComposeTestRule` (`createComposeRule`) para el reproductor de música **MiFi**.

## Resumen del Enfoque

Actualmente, el proyecto solo cuenta con la prueba plantilla [`ExampleInstrumentedTest.kt`](file:///C:/Users/Carlos/StudioProjects/Mifi-Music-Player/app/src/androidTest/java/com/example/mifi/ExampleInstrumentedTest.kt). Implementaremos pruebas unitarias de UI exhaustivas aprovechando los componentes desacoplados de la aplicación (`NowPlayingBarContent`, `QueueScreenContent`, `SettingsScreen`, etc.) para verificar renderizado, estados y respuesta a interacciones de usuario de manera determinista y rápida.

## User Review Required

> [!NOTE]
> Las pruebas se ejecutarán en `app/src/androidTest/java/com/example/mifi/` y utilizarán la librería `androidx.compose.ui.test.junit4`, la cual ya está presente en las dependencias de Gradle ([`app/build.gradle.kts`](file:///C:/Users/Carlos/StudioProjects/Mifi-Music-Player/app/build.gradle.kts)).

## Cambios Propuestos

---

### Componente: Infraestructura de Pruebas (`androidTest`)

#### [NEW] [TestDataFactory.kt](file:///C:/Users/Carlos/StudioProjects/Mifi-Music-Player/app/src/androidTest/java/com/example/mifi/TestDataFactory.kt)
Fabrica de datos sintéticos con instancias falsas de `Song`, `MediaItem` y listas de canciones para usar en los tests de UI.

---

### Componente: Pruebas de UI (Compose UI Tests)

#### [NEW] [NowPlayingBarTest.kt](file:///C:/Users/Carlos/StudioProjects/Mifi-Music-Player/app/src/androidTest/java/com/example/mifi/NowPlayingBarTest.kt)
* Validar renderizado de canción activa (título y artista).
* Probar interacciones con botones de Play/Pause, Siguiente y Anterior.
* Validar estado vacío cuando no hay canción seleccionada.

#### [NEW] [QueueScreenTest.kt](file:///C:/Users/Carlos/StudioProjects/Mifi-Music-Player/app/src/androidTest/java/com/example/mifi/QueueScreenTest.kt)
* Validar renderizado de la lista de canciones en cola (`QueueScreenContent`).
* Probar interacción al seleccionar un ítem de la cola y al vaciarla.

#### [NEW] [SettingsScreenTest.kt](file:///C:/Users/Carlos/StudioProjects/Mifi-Music-Player/app/src/androidTest/java/com/example/mifi/SettingsScreenTest.kt)
* Verificar renderizado de opciones principales en `SettingsScreen`.
* Probar apertura y cierre de diálogos de configuración.

#### [NEW] [EqualizerDialogTest.kt](file:///C:/Users/Carlos/StudioProjects/Mifi-Music-Player/app/src/androidTest/java/com/example/mifi/EqualizerDialogTest.kt)
* Verificar renderizado de controles del ecualizador.
* Validar interacción con el botón de activar/desactivar y descarte del diálogo.

---

## Plan de Verificación

### Pruebas Automatizadas
Ejecución de los tests de Android mediante Gradle:
* Comando: `gradle_build("app:connectedDebugAndroidTest")` (en dispositivo o emulador conectado).
* Compilación y verificación estática con `analyze_file` sobre los archivos creados.

### Verificación Manual
* Verificar que la estructura de archivos en `app/src/androidTest/java/com/example/mifi/` esté limpia y bien documentada.
