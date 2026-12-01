# Audiolibrary

Reproductor personal de audiolibros locales para Android construido con Kotlin, Jetpack Compose, Media3 (ExoPlayer) y Room.

## Funciones
- Selección de carpeta raíz mediante Storage Access Framework (SAF).
- Detección automática de capítulos embebidos (`chpl` en `.m4b`/`.m4a`/`.mp4`) y libros multiarchivo (`.mp3`, `.ogg`, `.flac`, `.opus`).
- Guardado automático de progreso por libro (capítulo, posición, velocidad y estado).
- Reproducción en segundo plano con controles en notificación y pantalla de bloqueo (`MediaSessionService`).
- Pausa automática al desconectar audífonos y *auto-rewind* tras pausas largas.
- Velocidad de reproducción por libro, *sleep timer* con *fade out* y marcadores con notas.

## Stack
- Kotlin + Jetpack Compose (Material 3)
- AndroidX Media3 (ExoPlayer + MediaSession)
- Room + DataStore Preferences
