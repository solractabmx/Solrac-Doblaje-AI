package com.solractabmx.doblajeai

import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.os.Environment
import java.io.File
import java.io.OutputStreamWriter
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.common.audio.ToInt16PcmAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ExportException
import androidx.media3.common.MimeTypes
import org.json.JSONArray
import org.json.JSONObject

private val AppBackground = Color(0xFF0B0D14)
private val AppSurface = Color(0xFF171D2B)
private val Accent = Color(0xFF9A8CFF)
private val Muted = Color(0xFFADB5C8)
private const val PREFS = "solrac_doblaje_projects"
private const val PROJECTS_KEY = "projects"

data class VideoInfo(
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val sizeBytes: Long = 0L,
    val mime: String = "Vídeo"
)

data class LocalProject(
    val name: String,
    val uri: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val createdAt: Long
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Accent,
                secondary = Color(0xFF54D6C8),
                background = AppBackground,
                surface = AppSurface
            )) { SolracDoblajeApp() }
        }
    }
}

@Composable
private fun SolracDoblajeApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    var projectRevision by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val projects = remember(projectRevision) { loadProjects(context) }
    val tabs = listOf("Inicio", "Proyectos", "Modelos", "Ajustes")
    Scaffold(
        containerColor = AppBackground,
        bottomBar = {
            NavigationBar(containerColor = AppSurface) {
                tabs.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = {
                            Icon(
                                imageVector = when (index) {
                                    0 -> Icons.Default.GraphicEq
                                    1 -> Icons.Default.FolderOpen
                                    2 -> Icons.Default.AudioFile
                                    else -> Icons.Default.Settings
                                },
                                contentDescription = label
                            )
                        },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("SOLRAC STUDIO", color = Accent, fontWeight = FontWeight.Bold)
            Text(
                when (selectedTab) {
                    0 -> "Doblaje con IA"
                    1 -> "Mis proyectos"
                    2 -> "Biblioteca de modelos"
                    else -> "Configuración"
                },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            when (selectedTab) {
                0 -> HomeContent { projectRevision++ }
                1 -> ProjectsContent(projects) { uri ->
                    deleteProject(context, uri)
                    projectRevision++
                }
                2 -> PlaceholderSection("Administra aquí los modelos descargables.")
                else -> PlaceholderSection("Idioma, tema y preferencias de procesamiento.")
            }
        }
    }
}

@Composable
private fun HomeContent(onProjectSaved: () -> Unit) {
    val context = LocalContext.current
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var videoName by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<VideoInfo?>(null) }
    var savedMessage by remember { mutableStateOf<String?>(null) }
    var originalVolume by remember(selectedVideo) { mutableFloatStateOf(1f) }
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) { }
            selectedVideo = uri
            videoName = queryDisplayName(context, uri) ?: "Vídeo seleccionado"
            info = readVideoInfo(context, uri)
            savedMessage = null
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = AppSurface)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Tu estudio audiovisual", color = Color.White,
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Selecciona un vídeo local para comenzar a preparar tu proyecto de doblaje.", color = Muted)
            Button(onClick = { videoPicker.launch(arrayOf("video/*")) }) {
                Icon(Icons.Default.FolderOpen, contentDescription = null)
                Text("  Seleccionar vídeo")
            }
            videoName?.let { Text(it, color = Color(0xFF54D6C8)) }
            if (info != null && selectedVideo != null) {
                VideoDetails(info!!)
                Button(onClick = {
                    val uri = selectedVideo!!
                    val project = LocalProject(
                        name = videoName ?: "Proyecto sin nombre",
                        uri = uri.toString(),
                        durationMs = info!!.durationMs,
                        width = info!!.width,
                        height = info!!.height,
                        sizeBytes = info!!.sizeBytes,
                        createdAt = System.currentTimeMillis()
                    )
                    saveProject(context, project)
                    savedMessage = "Proyecto guardado en este dispositivo."
                    onProjectSaved()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("Guardar proyecto")
                }
                savedMessage?.let { Text(it, color = Color(0xFF54D6C8)) }
            }
        }
    }

    selectedVideo?.let { uri ->
        VideoPreview(uri = uri, originalVolume = originalVolume, onOriginalVolumeChange = { originalVolume = it })
        TimelineEditor(durationMs = info?.durationMs ?: 0L, videoUri = uri, originalVolume = originalVolume)
    }

    Text("Flujo de trabajo", color = Color.White, style = MaterialTheme.typography.titleMedium)
    WorkflowRow("01", "Importar vídeo", "Selecciona un archivo de tu dispositivo")
    WorkflowRow("02", "Transcribir y traducir", "Prepararemos los diálogos")
    WorkflowRow("03", "Generar doblaje", "Asignaremos voces sintéticas")
    WorkflowRow("04", "Sincronizar y exportar", "Ajustaremos audio e imagen")
    Surface(color = Color(0xFF132A2A), shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Subtitles, contentDescription = null, tint = Color(0xFF54D6C8))
            Text("  El vídeo y sus datos permanecen en el almacenamiento local.", color = Color(0xFFD5F5F0),
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

private data class SubtitleCue(
    val id: Int,
    val text: String,
    val startSeconds: Float,
    val endSeconds: Float
)

private data class AudioSegment(
    val id: Int,
    val name: String,
    val uri: Uri,
    val durationSeconds: Float,
    val startSeconds: Float,
    val trimStartSeconds: Float = 0f,
    val trimEndSeconds: Float = durationSeconds,
    val volume: Float = 1f
)

private fun formatSrtTimestamp(seconds: Float): String {
    val safe = seconds.coerceAtLeast(0f)
    val hours = safe.toInt() / 3600
    val minutes = (safe.toInt() % 3600) / 60
    val wholeSeconds = safe.toInt() % 60
    val millis = ((safe - safe.toInt()) * 1000).toInt().coerceIn(0, 999)
    return "%02d:%02d:%02d,%03d".format(hours, minutes, wholeSeconds, millis)
}

@OptIn(UnstableApi::class)
private fun createTimelineAudioEffects(volume: Float): Effects {
    val channelMixer = ChannelMixingAudioProcessor()
    val gain = volume.coerceIn(0f, 1f)
    val stereoMatrices = mapOf(
        1 to floatArrayOf(1f, 1f),
        2 to floatArrayOf(1f, 0f, 0f, 1f),
        3 to floatArrayOf(1f, 0f, 0f, 1f, 0.7071f, 0.7071f),
        4 to floatArrayOf(1f, 0f, 0f, 1f, 0.7071f, 0f, 0f, 0.7071f),
        5 to floatArrayOf(1f, 0f, 0f, 1f, 0.7071f, 0.7071f, 0.5f, 0f, 0f, 0.5f),
        6 to floatArrayOf(1f, 0f, 0f, 1f, 0.7071f, 0.7071f, 0f, 0f, 0.5f, 0f, 0f, 0.5f)
    )
    stereoMatrices.forEach { (channels, coefficients) ->
        channelMixer.putChannelMixingMatrix(
            ChannelMixingMatrix(channels, 2, coefficients).scaleBy(gain)
        )
    }
    return Effects(listOf(ToInt16PcmAudioProcessor(), channelMixer), emptyList())
}

@OptIn(UnstableApi::class)
@Composable
private fun TimelineEditor(durationMs: Long, videoUri: Uri, originalVolume: Float) {
    val totalSeconds = (durationMs / 1000f).coerceAtLeast(1f)
    var playhead by remember(durationMs) { mutableFloatStateOf(0f) }
    val cues = remember(durationMs) { mutableStateListOf<SubtitleCue>() }
    val audioSegments = remember(durationMs) { mutableStateListOf<AudioSegment>() }
    var nextAudioId by remember(durationMs) { mutableIntStateOf(1) }
    val playingAudioIds = remember(durationMs) { mutableStateListOf<Int>() }
    val context = LocalContext.current
    var pendingSrt by remember(durationMs) { mutableStateOf("") }
    var subtitleExportMessage by remember(durationMs) { mutableStateOf("") }
    var exportingTimeline by remember(durationMs) { mutableStateOf(false) }
    var timelineExportMessage by remember(durationMs) { mutableStateOf("") }
    val subtitleExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    OutputStreamWriter(stream, Charsets.UTF_8).use { writer -> writer.write(pendingSrt) }
                } ?: throw IllegalStateException("No se pudo abrir el archivo de destino.")
                subtitleExportMessage = "Subtítulos SRT guardados correctamente."
            } catch (error: Exception) {
                subtitleExportMessage = "Error al guardar SRT: " + (error.message ?: "error desconocido")
            }
        }
    }
    val segmentPlayers = remember(context) { mutableMapOf<Int, ExoPlayer>() }
    DisposableEffect(durationMs, segmentPlayers) {
        onDispose {
            segmentPlayers.values.forEach { player ->
                player.pause()
                player.release()
            }
            segmentPlayers.clear()
        }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) { }
            val name = queryDisplayName(context, uri) ?: "Audio importado"
            val length = readAudioDuration(context, uri).coerceAtLeast(0.1f)
            audioSegments.add(AudioSegment(nextAudioId++, name, uri, length, playhead.coerceIn(0f, totalSeconds)))
        }
    }
    var nextId by remember(durationMs) { mutableIntStateOf(1) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AppSurface),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Línea de tiempo", color = Color.White, style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatClock(playhead.toLong()), color = Accent, fontWeight = FontWeight.Bold)
                Text(formatClock(totalSeconds.toLong()), color = Muted)
            }
            Slider(
                value = playhead.coerceIn(0f, totalSeconds),
                onValueChange = { playhead = it },
                valueRange = 0f..totalSeconds
            )
            Text("Pistas de edición", color = Color.White, fontWeight = FontWeight.SemiBold)
            TimelineTrack("Vídeo", Color(0xFF6257A5), listOf(0f to 1f))
            TimelineTrack("Audio original", Color(0xFF267F83), listOf(0f to 1f))
            val audioBlocks = audioSegments.map {
                (it.startSeconds / totalSeconds) to ((it.startSeconds + it.trimEndSeconds - it.trimStartSeconds).coerceAtMost(totalSeconds) / totalSeconds)
            }
            TimelineTrack("Voces dobladas", Color(0xFF9A6A3D), audioBlocks)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Segmentos de audio", color = Color.White, fontWeight = FontWeight.SemiBold)
                Button(onClick = { audioPicker.launch(arrayOf("audio/*")) }) {
                    Icon(Icons.Default.AudioFile, contentDescription = null)
                    Text("  Importar audio")
                }
            }
            if (audioSegments.isEmpty()) {
                Text("Importa una pista de voz o audio para colocarla en la línea de tiempo.", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            audioSegments.forEachIndexed { index, segment ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF20283A))) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(segment.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("Duración original: " + "%.1f".format(segment.durationSeconds) + " s", color = Muted)
                        Text("Recorte inicial: " + "%.1f".format(segment.trimStartSeconds) + " s", color = Muted)
                        Slider(value = segment.trimStartSeconds.coerceIn(0f, (segment.trimEndSeconds - 0.1f).coerceAtLeast(0f)), onValueChange = { value -> audioSegments[index] = segment.copy(trimStartSeconds = value.coerceAtMost(segment.trimEndSeconds - 0.1f)) }, valueRange = 0f..(segment.trimEndSeconds - 0.1f).coerceAtLeast(0f))
                        Text("Recorte final: " + "%.1f".format(segment.trimEndSeconds) + " s", color = Muted)
                        Slider(value = segment.trimEndSeconds.coerceIn((segment.trimStartSeconds + 0.1f).coerceAtMost(segment.durationSeconds), segment.durationSeconds), onValueChange = { value -> audioSegments[index] = segment.copy(trimEndSeconds = value.coerceAtLeast(segment.trimStartSeconds + 0.1f)) }, valueRange = (segment.trimStartSeconds + 0.1f).coerceAtMost(segment.durationSeconds)..segment.durationSeconds)
                        Text("Duración del fragmento: " + "%.1f".format(segment.trimEndSeconds - segment.trimStartSeconds) + " s", color = Color(0xFF54D6C8))
                        Text("Volumen: " + (segment.volume * 100).toInt() + "%", color = Muted)
                        Slider(value = segment.volume, onValueChange = { value ->
                            audioSegments[index] = segment.copy(volume = value)
                            segmentPlayers[segment.id]?.volume = value
                        }, valueRange = 0f..1f)
                        Text("Inicio en proyecto: " + "%.1f".format(segment.startSeconds) + " s", color = Muted)
                        Slider(
                            value = segment.startSeconds.coerceIn(0f, (totalSeconds - 0.1f).coerceAtLeast(0f)),
                            onValueChange = { value -> audioSegments[index] = segment.copy(startSeconds = value) },
                            valueRange = 0f..(totalSeconds - 0.1f).coerceAtLeast(0f)
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = {
                                val existing = segmentPlayers[segment.id]
                                if (playingAudioIds.contains(segment.id)) {
                                    existing?.pause()
                                    playingAudioIds.remove(segment.id)
                                } else {
                                    val player = existing ?: ExoPlayer.Builder(context).build().also { segmentPlayers[segment.id] = it }
                                    player.volume = segment.volume
                                    player.setMediaItem(MediaItem.Builder().setUri(segment.uri).setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs((segment.trimStartSeconds * 1000).toLong()).setEndPositionMs((segment.trimEndSeconds * 1000).toLong()).build()).build())
                                    player.prepare()
                                    player.play()
                                    if (!playingAudioIds.contains(segment.id)) playingAudioIds.add(segment.id)
                                }
                            }) {
                                Icon(if (playingAudioIds.contains(segment.id)) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                                Text(if (playingAudioIds.contains(segment.id)) " Pausar" else " Escuchar")
                            }
                            TextButton(onClick = {
                                segmentPlayers.remove(segment.id)?.release()
                                playingAudioIds.remove(segment.id)
                                audioSegments.removeAt(index)
                            }) { Text("Eliminar", color = Color(0xFFFF8B8B)) }
                        }
                    }
                }
            }
            val subtitleBlocks = cues.map { (it.startSeconds / totalSeconds) to (it.endSeconds / totalSeconds) }
            TimelineTrack("Subtítulos", Color(0xFF76518F), subtitleBlocks)
            Button(
                onClick = {
                    if (exportingTimeline) return@Button
                    if (audioSegments.isEmpty()) {
                        timelineExportMessage = "Importa al menos una pista de voz para crear la mezcla."
                    } else {
                        try {
                            val outputDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.cacheDir
                            if (!outputDir.exists()) outputDir.mkdirs()
                            val output = File(outputDir, "solrac-doblaje-mezcla-${System.currentTimeMillis()}.mp4")
                            val videoItem = EditedMediaItem.Builder(MediaItem.fromUri(videoUri))
                                .setEffects(createTimelineAudioEffects(originalVolume))
                                .build()
                            val sequences = mutableListOf(
                                EditedMediaItemSequence.Builder().addItem(videoItem).build()
                            )
                            audioSegments.forEach { segment ->
                                val start = segment.startSeconds.coerceIn(0f, totalSeconds)
                                val available = (totalSeconds - start).coerceAtLeast(0f)
                                val clipDuration = (segment.trimEndSeconds - segment.trimStartSeconds)
                                    .coerceAtLeast(0f).coerceAtMost(available)
                                if (clipDuration >= 0.1f) {
                                    val clipMedia = MediaItem.Builder()
                                        .setUri(segment.uri)
                                        .setClippingConfiguration(
                                            MediaItem.ClippingConfiguration.Builder()
                                                .setStartPositionMs((segment.trimStartSeconds * 1000f).toLong())
                                                .setEndPositionMs(((segment.trimStartSeconds + clipDuration) * 1000f).toLong())
                                                .build()
                                        ).build()
                                    val clip = EditedMediaItem.Builder(clipMedia)
                                        .setEffects(createTimelineAudioEffects(segment.volume))
                                        .build()
                                    val gapBeforeUs = (start * 1_000_000f).toLong().coerceAtLeast(0L)
                                    val gapAfterUs = ((totalSeconds - start - clipDuration) * 1_000_000f).toLong().coerceAtLeast(0L)
                                    val sequence = EditedMediaItemSequence.Builder()
                                        .addGap(gapBeforeUs)
                                        .addItem(clip)
                                        .addGap(gapAfterUs)
                                        .build()
                                    sequences.add(sequence)
                                }
                            }
                            if (sequences.size == 1) {
                                timelineExportMessage = "No hay fragmentos de voz válidos dentro de la duración del vídeo."
                            } else {
                                exportingTimeline = true
                                timelineExportMessage = "Preparando mezcla multipista y exportación MP4…"
                                val transformer = Transformer.Builder(context)
                                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                                    .addListener(object : Transformer.Listener {
                                        override fun onCompleted(composition: Composition, result: ExportResult) {
                                            exportingTimeline = false
                                            timelineExportMessage = "MP4 con voces mezcladas guardado en: " + output.absolutePath
                                        }
                                        override fun onError(composition: Composition, result: ExportResult, exception: ExportException) {
                                            exportingTimeline = false
                                            output.delete()
                                            timelineExportMessage = "Error al mezclar/exportar: " + (exception.message ?: "formato de audio no compatible")
                                        }
                                    }).build()
                                transformer.start(Composition.Builder(sequences).experimentalSetForceAudioTrack(true).build(), output.absolutePath)
                            }
                        } catch (error: Exception) {
                            exportingTimeline = false
                            timelineExportMessage = "No se pudo preparar la mezcla: " + (error.message ?: "error desconocido")
                        }
                    }
                },
                enabled = !exportingTimeline,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (exportingTimeline) "Mezclando voces…" else "Exportar MP4 con voces mezcladas") }
            if (timelineExportMessage.isNotBlank()) {
                Text(timelineExportMessage, color = if (timelineExportMessage.startsWith("Error") || timelineExportMessage.startsWith("No se pudo")) Color(0xFFFF8B8B) else Muted,
                    style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = {
                    val ordered = cues.sortedBy { it.startSeconds }
                    pendingSrt = ordered.mapIndexedNotNull { index, cue ->
                        if (cue.text.isBlank()) null else
                            "${index + 1}\n${formatSrtTimestamp(cue.startSeconds)} --> ${formatSrtTimestamp(cue.endSeconds)}\n${cue.text.trim()}\n"
                    }.joinToString("\n")
                    if (pendingSrt.isBlank()) {
                        subtitleExportMessage = "Añade al menos un subtítulo con texto antes de exportar."
                    } else {
                        subtitleExporter.launch("solrac-doblaje-subtitulos.srt")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Exportar subtítulos SRT") }
            if (subtitleExportMessage.isNotBlank()) {
                Text(subtitleExportMessage, color = Muted, style = MaterialTheme.typography.bodySmall)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Editor de subtítulos", color = Color.White, fontWeight = FontWeight.SemiBold)
                Button(onClick = {
                    val startValue = playhead.coerceIn(0f, (totalSeconds - 0.1f).coerceAtLeast(0f))
                    val endValue = (startValue + 3f).coerceAtMost(totalSeconds).coerceAtLeast(startValue + 0.1f)
                    cues.add(SubtitleCue(nextId++, "", startValue, endValue))
                }) { Text("+ Añadir") }
            }
            if (cues.isEmpty()) {
                Text("Mueve el cabezal y añade un subtítulo para comenzar.", color = Muted,
                    style = MaterialTheme.typography.bodySmall)
            }
            cues.forEachIndexed { index, cue ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF20283A))) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Subtítulo " + (index + 1), color = Accent, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = cue.text,
                            onValueChange = { value -> cues[index] = cue.copy(text = value) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Texto del diálogo") },
                            minLines = 2
                        )
                        Text("Inicio: " + "%.1f".format(cue.startSeconds) + " s", color = Muted)
                        Slider(
                            value = cue.startSeconds,
                            onValueChange = { value ->
                                val safe = value.coerceAtMost(cue.endSeconds - 0.1f)
                                cues[index] = cue.copy(startSeconds = safe)
                            },
                            valueRange = 0f..(cue.endSeconds - 0.1f).coerceAtLeast(0f)
                        )
                        Text("Final: " + "%.1f".format(cue.endSeconds) + " s", color = Muted)
                        Slider(
                            value = cue.endSeconds,
                            onValueChange = { value ->
                                cues[index] = cue.copy(endSeconds = value.coerceAtLeast(cue.startSeconds + 0.1f))
                            },
                            valueRange = (cue.startSeconds + 0.1f).coerceAtMost(totalSeconds)..totalSeconds
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { playhead = cue.startSeconds }) { Text("Ir al inicio") }
                            TextButton(onClick = { cues.removeAt(index) }) {
                                Text("Eliminar", color = Color(0xFFFF8B8B))
                            }
                        }
                    }
                }
            }
            Text(
                "Los clips se pueden importar, escuchar, mover y recortar sin alterar el archivo original. El guardado completo de pistas se añadirá después.",
                color = Muted, style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun TimelineTrack(
    title: String,
    tint: Color,
    segments: List<Pair<Float, Float>>
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, color = Muted, style = MaterialTheme.typography.labelMedium)
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(28.dp)
                .background(Color(0xFF0D1220), RoundedCornerShape(7.dp))
        ) {
            segments.forEach { segment ->
                val start = segment.first.coerceIn(0f, 1f)
                val end = segment.second.coerceIn(start, 1f)
                Box(
                    Modifier.offset(x = maxWidth * start)
                        .width(maxWidth * (end - start))
                        .fillMaxHeight()
                        .padding(2.dp)
                        .background(tint, RoundedCornerShape(5.dp))
                )
            }
        }
    }
}

private fun formatClock(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0)
    return "%02d:%02d:%02d".format(safe / 3600, (safe % 3600) / 60, safe % 60)
}

@Composable
private fun VideoDetails(info: VideoInfo) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF20283A))) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Información del vídeo", color = Color.White, fontWeight = FontWeight.SemiBold)
            DetailLine("Duración", formatDuration(info.durationMs))
            DetailLine("Resolución", if (info.width > 0 && info.height > 0) "${info.width} × ${info.height}" else "No disponible")
            DetailLine("Tamaño", formatBytes(info.sizeBytes))
            DetailLine("Formato", info.mime)
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Muted)
        Text(value, color = Color.White, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ProjectsContent(projects: List<LocalProject>, onDelete: (String) -> Unit) {
    if (projects.isEmpty()) {
        Text("Todavía no tienes proyectos guardados. Importa un vídeo y pulsa «Guardar proyecto».", color = Muted)
    } else {
        Text("${projects.size} proyecto(s) guardado(s) localmente", color = Muted)
        projects.forEach { project ->
            Card(colors = CardDefaults.cardColors(containerColor = AppSurface)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(project.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("${project.width} × ${project.height} · ${formatDuration(project.durationMs)}",
                            color = Muted, style = MaterialTheme.typography.bodySmall)
                        Text(formatBytes(project.sizeBytes), color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onDelete(project.uri) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar proyecto", tint = Color(0xFFFF8B8B))
                    }
                }
            }
        }
        Text("Por ahora se guarda la referencia y la información del vídeo; la edición de la línea de tiempo se añadirá en la siguiente fase.",
            color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPreview(
    uri: Uri,
    originalVolume: Float,
    onOriginalVolumeChange: (Float) -> Unit
) {
    val context = LocalContext.current
    var exporting by remember(uri) { mutableStateOf(false) }
    var exportMessage by remember(uri) { mutableStateOf("") }
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = false
            volume = originalVolume
        }
    }
    DisposableEffect(player) {
        onDispose { player.pause(); player.release() }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AppSurface),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(10.dp)) {
            Text("Vista previa", color = Color.White, fontWeight = FontWeight.SemiBold)
            Text("Volumen del audio original: " + (originalVolume * 100).toInt() + "%", color = Muted)
            Slider(value = originalVolume, onValueChange = {
                onOriginalVolumeChange(it)
                player.volume = it
            }, valueRange = 0f..1f)
            Spacer(Modifier.height(8.dp))
            AndroidView(
                modifier = Modifier.fillMaxWidth().height(210.dp),
                factory = { viewContext ->
                    PlayerView(viewContext).apply { this.player = player; useController = true }
                },
                update = { it.player = player }
            )
            Button(
                onClick = {
                    if (exporting) return@Button
                    val outputDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.cacheDir
                    if (!outputDir.exists()) outputDir.mkdirs()
                    val output = File(outputDir, "solrac-doblaje-base-${System.currentTimeMillis()}.mp4")
                    exporting = true
                    exportMessage = "Preparando MP4 base local…"
                    val transformer = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, result: ExportResult) {
                                exporting = false
                                exportMessage = "MP4 base guardado en: " + output.absolutePath +
                                    ". Para incluir las voces usa «Exportar MP4 con voces mezcladas» en la línea de tiempo."
                            }
                            override fun onError(composition: Composition, result: ExportResult, exception: ExportException) {
                                exporting = false
                                output.delete()
                                exportMessage = "Error al exportar MP4: " + (exception.message ?: "formato no compatible")
                            }
                        }).build()
                    try {
                        transformer.start(MediaItem.fromUri(uri), output.absolutePath)
                    } catch (error: Exception) {
                        exporting = false
                        output.delete()
                        exportMessage = "No se pudo iniciar la exportación: " + (error.message ?: "error desconocido")
                    }
                },
                enabled = !exporting,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (exporting) "Exportando MP4…" else "Exportar vídeo base MP4") }
            if (exportMessage.isNotBlank()) {
                Text(exportMessage, color = if (exportMessage.startsWith("Error") || exportMessage.startsWith("No se pudo")) Color(0xFFFF8B8B) else Muted,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
private fun readAudioDuration(context: Context, uri: Uri): Float {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000f
    } catch (_: Exception) {
        0f
    } finally {
        try { retriever.release() } catch (_: Exception) { }
    }
}

private fun readVideoInfo(context: Context, uri: Uri): VideoInfo {
    val retriever = MediaMetadataRetriever()
    var duration = 0L
    var width = 0
    var height = 0
    var mime = context.contentResolver.getType(uri) ?: "Vídeo"
    try {
        retriever.setDataSource(context, uri)
        duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.let { mime = it }
    } catch (_: Exception) {
    } finally {
        try { retriever.release() } catch (_: Exception) { }
    }
    return VideoInfo(duration, width, height, queryFileSize(context, uri), mime)
}

private fun queryFileSize(context: Context, uri: Uri): Long {
    var cursor: Cursor? = null
    return try {
        cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
        if (cursor != null && cursor.moveToFirst()) cursor.getLong(cursor.getColumnIndexOrThrow(OpenableColumns.SIZE)) else 0L
    } catch (_: Exception) { 0L } finally { cursor?.close() }
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    var cursor: Cursor? = null
    return try {
        cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        if (cursor != null && cursor.moveToFirst()) cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
    } catch (_: Exception) { null } finally { cursor?.close() }
}

private fun loadProjects(context: Context): List<LocalProject> {
    val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PROJECTS_KEY, "[]") ?: "[]"
    return try {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            LocalProject(
                item.optString("name"), item.optString("uri"), item.optLong("durationMs"),
                item.optInt("width"), item.optInt("height"), item.optLong("sizeBytes"), item.optLong("createdAt")
            )
        }.sortedByDescending { it.createdAt }
    } catch (_: Exception) { emptyList() }
}

private fun saveProject(context: Context, project: LocalProject) {
    val projects = loadProjects(context).filterNot { it.uri == project.uri }.toMutableList()
    projects.add(project)
    val array = JSONArray()
    projects.forEach { item ->
        array.put(JSONObject().apply {
            put("name", item.name); put("uri", item.uri); put("durationMs", item.durationMs)
            put("width", item.width); put("height", item.height); put("sizeBytes", item.sizeBytes)
            put("createdAt", item.createdAt)
        })
    }
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(PROJECTS_KEY, array.toString()).apply()
}

private fun deleteProject(context: Context, uri: String) {
    val array = JSONArray()
    loadProjects(context).filterNot { it.uri == uri }.forEach { item ->
        array.put(JSONObject().apply {
            put("name", item.name); put("uri", item.uri); put("durationMs", item.durationMs)
            put("width", item.width); put("height", item.height); put("sizeBytes", item.sizeBytes)
            put("createdAt", item.createdAt)
        })
    }
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(PROJECTS_KEY, array.toString()).apply()
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0) return "No disponible"
    val total = ms / 1000
    return "%02d:%02d:%02d".format(total / 3600, (total % 3600) / 60, total % 60)
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "No disponible"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) "%.2f GB".format(mb / 1024) else "%.1f MB".format(mb)
}

@Composable
private fun WorkflowRow(number: String, title: String, description: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.background(Color(0xFF282442), RoundedCornerShape(12.dp)).padding(12.dp)) {
            Text(number, color = Accent, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(description, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PlaceholderSection(message: String) {
    Text(message, color = Muted)
}
