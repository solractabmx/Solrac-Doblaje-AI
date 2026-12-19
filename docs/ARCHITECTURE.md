# Arquitectura inicial

## Principio local-first

Los archivos de vídeo y audio se mantienen en el dispositivo. No se implementa una API de subida ni un backend remoto obligatorio.

## Android

- Interfaz: Jetpack Compose.
- Selección de medios: Android Photo Picker / Storage Access Framework.
- Reproducción y edición: Media3 y FFmpeg, integrados por etapas.
- Inferencia: runtimes ONNX o motores nativos compatibles con cada modelo.
- Tareas pesadas: ejecución controlada, cancelable y con límites de memoria.

## Web

- Next.js como interfaz y despliegue en Vercel.
- Procesamiento en Web Workers para evitar bloquear la interfaz.
- WebAssembly y WebGPU cuando el navegador y el modelo lo permitan.
- El navegador puede imponer límites de memoria y tamaño; se mostrarán capacidades antes de cargar modelos.

## Pipeline de doblaje

1. Importar vídeo local.
2. Extraer audio.
3. Detectar voz y transcribir.
4. Editar y traducir segmentos.
5. Generar audio sintético por segmento.
6. Ajustar tiempos y mezcla.
7. Analizar rostros y sincronización labial cuando el dispositivo lo soporte.
8. Exportar el vídeo final.

## Modelos

Los modelos no se incluyen en el APK ni en el bundle web. Se descargan desde fuentes verificadas, con licencia, checksum, tamaño y requisitos de hardware declarados en un manifiesto. La app debe validar estos datos antes de instalar un modelo.
