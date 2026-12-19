# Solrac Doblaje AI

Estudio audiovisual de traducción y doblaje asistido por IA, con prioridad al procesamiento local.

## Objetivo

Importar vídeos, transcribir diálogos, traducirlos, generar voces sintéticas y sincronizar el audio con la imagen. Los modelos se descargan por separado para que cada usuario controle el almacenamiento y el rendimiento.

## Plataformas

- **Android:** Kotlin, Jetpack Compose y motores nativos cuando sean necesarios.
- **Web:** Next.js y TypeScript; Web Workers, WebAssembly y WebGPU cuando exista compatibilidad.
- **Local-first:** el procesamiento principal está diseñado para ejecutarse en el dispositivo. Vercel aloja la interfaz web, no procesa los vídeos.

## Estado

**Fase 1 — Base multiplataforma**

- [x] Estructura inicial del repositorio.
- [x] Aplicación Android inicial con Jetpack Compose.
- [x] Interfaz web inicial con Next.js.
- [x] Selector de vídeos y vista previa local en Android y web.
- [x] Lectura de duración, resolución, formato y tamaño del vídeo.
- [x] Guardado y eliminación de registros de proyectos locales en Android y navegador.
- [x] Estructura visual multipista para vídeo, audio original, voces dobladas y subtítulos.
- [x] Control de posición sincronizado con la reproducción en la versión web.
- [x] Creación, edición y eliminación de subtítulos con tiempos de inicio y final en Android y web (sesión actual).
- [x] Exportación local de subtítulos a formato SRT desde la web.
- [x] Importación de audio, colocación y movimiento de segmentos en Android y web (sesión actual).
- [x] Reproducción sincronizada de segmentos de audio con el vídeo en la versión web.
- [x] Recorte no destructivo de inicio y final de clips de audio en Android y web.
- [x] Vista previa respetando los límites de recorte.
- [x] Volumen independiente por clip y volumen del audio original.
- [x] Previsualización simultánea de varias voces en Android y web.
- [x] Mezcla y exportación local a WAV estéreo en la versión web.
- [x] Protección de exportación web ante mezclas mayores de 15 minutos para reducir riesgo de agotamiento de memoria.
- [x] Liberación de reproductores de vista previa Android al cambiar de proyecto o duración de vídeo.
- [x] Exportación MP4 Android con composición multipista: posiciones, recortes y volumen de clips de voz, más volumen configurable del audio original (pendiente de prueba en dispositivo).
- [x] Exportación local de vídeo desde navegador con subtítulos dibujados y mezcla de voces; usa MP4 si MediaRecorder lo admite y WebM como alternativa.
- [x] Exportación Android de vídeo base MP4 mediante Media3 Transformer, guardada en la carpeta privada Movies de la app.
- [x] Exportación de subtítulos Android como archivo SRT independiente.
- [ ] Integrar las voces multipista y subtítulos incrustados en el MP4 final Android.
- [ ] Exportación final MP4 acelerada y configurable en web con compatibilidad entre navegadores.
- [ ] Persistencia de archivos de audio y reapertura completa de proyectos.
- [ ] Cortes y desplazamiento de clips de vídeo.
- [ ] Guardado y reapertura completa de proyectos con todas sus pistas.
- [ ] Administrador de modelos locales.
- [ ] Integración de transcripción, traducción y TTS.
- [ ] Análisis facial y sincronización labial.


### Exportación audiovisual (estado actual)

- En web, la exportación reproduce el vídeo local en tiempo real, captura el audio original y mezcla los clips en sus posiciones; los subtítulos se dibujan sobre la imagen. El formato depende de MediaRecorder del navegador: MP4 cuando está disponible, de lo contrario WebM. Por ahora está limitada a 5 minutos.
- En Android, Media3 Transformer puede exportar un MP4 con el vídeo, el audio original y secuencias de voz superpuestas en sus posiciones de la línea de tiempo. Respeta los recortes y volúmenes configurados y normaliza las pistas a PCM estéreo de 16 bits antes de codificar AAC. El archivo se guarda en el directorio privado Movies de la app. Esta nueva composición aún requiere pruebas en CodeAssist y dispositivos reales.
- En Android, los subtítulos editados también pueden guardarse como archivo SRT mediante el selector de documentos. El SRT es un archivo independiente; todavía no se incrusta en el MP4.
- La mezcla Android convierte las fuentes de audio a PCM de 16 bits y estéreo antes de codificar AAC; incluye matrices de conversión para fuentes mono, estéreo y multicanal de hasta 6 canales. Los fundidos cruzados y la incrustación de subtítulos todavía no forman parte de esta exportación.
- Ninguna de estas exportaciones sube archivos a Vercel o a un servidor remoto.

## Estructura

```text
android/  Aplicación Android
web/      Interfaz web Next.js
shared/   Contratos y formatos compartidos
docs/     Arquitectura y documentación
```

## Desarrollo Android

Abrir la carpeta `android` en Android Studio o CodeAssist y sincronizar Gradle. Se requiere JDK 17 y Android SDK 35.

## Desarrollo web

Requiere Node.js 20.9 o posterior:

```bash
cd web
npm install
npm run dev
```

## Principios

1. Procesamiento local como primera opción.
2. Modelos descargables y administrables por el usuario.
3. Los vídeos privados no se suben a servidores.
4. Adaptar la calidad a la memoria y aceleración disponibles.
5. Respetar las licencias de modelos, voces y contenido audiovisual.

Español es el idioma principal; inglés está previsto como segundo idioma.

## Licencia

Pendiente de definir tras revisar las licencias de los componentes y modelos integrados.
