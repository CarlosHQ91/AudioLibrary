# Audiolibrary

Reproductor personal de audiolibros locales para Android construido con **Kotlin**, **Jetpack Compose**, **Media3 (ExoPlayer)** y **Room**.

## Funciones
- **Selector de carpeta (SAF):** Eliges una carpeta raíz una sola vez sin complicaciones de permisos.
- **Detección automática de capítulos:**
  - **Archivo único (`.m4b`, `.m4a`, `.mp4`):** Lee capítulos embebidos (`chpl`).
  - **Múltiples archivos (`.mp3`, `.ogg`, `.opus`, `.flac`, `.aac`, `.wav`):** Cada archivo dentro de una carpeta se detecta como capítulo en orden natural.
- **Carátulas:** Extrae la imagen embebida del audio o usa `cover.jpg` / `cover.png` / `folder.jpg` de la carpeta.
- **Guardado automático de progreso:** Guarda capítulo actual, posición exacta, velocidad y estado (*No iniciado*, *En progreso*, *Terminado*) cada 5 segundos, al pausar y al cambiar de capítulo.
- **Reproducción en segundo plano:** Servicio `MediaSessionService` con controles en notificación y pantalla de bloqueo.
- **Pausa automática y Auto-rewind:** Pausa al desconectar audífonos/Bluetooth y retrocede 5 segundos automáticamente si pausaste más de 1 minuto.
- **Controles de escucha:** Saltar `-15s` / `+30s`, velocidad independiente por libro (`0.8x` a `2.5x`), *sleep timer* (15–60 min con *fade out* los últimos 5s) y marcadores con notas.

---

## Cómo organizar tus audiolibros
Dentro de la carpeta raíz que elijas en tu teléfono puedes tener cualquier combinación:

```text
Audiolibros/
├── Dune.m4b                  # Libro en archivo único (capítulos embebidos)
├── El_Hobbit/                # Libro multiarchivo
│   ├── cover.jpg             # Carátula opcional
│   ├── 01_Capitulo_1.mp3
│   └── 02_Capitulo_2.mp3
└── Saga_Fundacion/           # Subcarpetas anidadas también se escanean
    └── Fundacion/
        └── Fundacion.m4b
```

---

## Cómo usar la app
1. Al abrir la app por primera vez, toca el ícono de **carpeta** arriba a la derecha.
2. Selecciona la carpeta donde guardas tus audiolibros y acepta el permiso de acceso.
3. La app escaneará tus libros automáticamente (puedes volver a escanear cuando agregues libros nuevos con el botón de **refrescar**).
4. Filtra por **Todos**, **En progreso** o **Terminados**, y toca cualquier libro para empezar o continuar exactamente donde lo dejaste.
5. En la pantalla del reproductor puedes:
   - Usar `-15s` / `+30s` o mover la barra de progreso dentro del capítulo.
   - Cambiar la **velocidad** (se guarda por libro).
   - Activar el **Timer** para que se apague solo.
   - Abrir la lista de **Capítulos** o guardar/saltar a **Marcadores** con nota.

---

## Cómo compilar e instalar (Android Studio)

### Requisitos
- **Android Studio** (con SDK Android 34+ y JDK 17)
- Teléfono con **Android 8.0 (API 26)** o superior (o emulador)

### Pasos
1. Clona el repositorio:
   ```bash
   git clone https://github.com/CarlosHQ91/AudioLibrary.git
   ```
2. Abre Android Studio → **Open** → selecciona la carpeta `AudioLibrary`.
3. Espera a que termine **Gradle Sync** (la primera vez descarga dependencias).
4. Conecta tu teléfono por USB con **Depuración por USB** activada (o crea un emulador en **Device Manager**).
5. Presiona **Run** (`Shift + F10`) para instalar y abrir la app.

---

## Estructura del proyecto
- `app/src/main/java/com/personal/audiolibrary/data/` — Entidades Room, DAO, base de datos y preferencias DataStore.
- `app/src/main/java/com/personal/audiolibrary/scanner/` — Escáner SAF, extractor de metadatos y parser de capítulos MP4/M4B.
- `app/src/main/java/com/personal/audiolibrary/player/` — `PlaybackService` (Media3) y `PlayerManager`.
- `app/src/main/java/com/personal/audiolibrary/ui/` — Pantallas Compose (`LibraryScreen`, `PlayerScreen`) y `MainViewModel`.

## Stack técnico
- **Kotlin** + **Jetpack Compose (Material 3)**
- **AndroidX Media3** (ExoPlayer + MediaSession)
- **Room** + **DataStore Preferences**
- **Coil** (carga de carátulas)
