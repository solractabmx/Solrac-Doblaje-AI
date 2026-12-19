package com.solractabmx.doblajeai

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.DisposableEffect

private val AppBackground = Color(0xFF0B0D14)
private val AppSurface = Color(0xFF171D2B)
private val Accent = Color(0xFF9A8CFF)
private val Muted = Color(0xFFADB5C8)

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
            Modifier.fillMaxSize().padding(padding).padding(20.dp),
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
                0 -> HomeContent()
                1 -> PlaceholderSection("Tus proyectos aparecerán aquí.")
                2 -> PlaceholderSection("Administra aquí los modelos descargables.")
                else -> PlaceholderSection("Idioma, tema y preferencias de procesamiento.")
            }
        }
    }
}

@Composable
private fun HomeContent() {
    val context = LocalContext.current
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var videoName by remember { mutableStateOf<String?>(null) }
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some document providers do not offer persistable permissions.
            }
            selectedVideo = uri
            videoName = queryDisplayName(context, uri) ?: "Vídeo seleccionado"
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
            Text("Selecciona un vídeo local para comenzar a preparar tu proyecto de doblaje.",
                color = Muted)
            Button(onClick = { videoPicker.launch(arrayOf("video/*")) }) {
                Icon(Icons.Default.FolderOpen, contentDescription = null)
                Text("  Seleccionar vídeo")
            }
            if (videoName != null) {
                Text(videoName ?: "", color = Color(0xFF54D6C8),
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    selectedVideo?.let { uri ->
        VideoPreview(uri = uri)
    }

    Text("Flujo de trabajo", color = Color.White, style = MaterialTheme.typography.titleMedium)
    WorkflowRow("01", "Importar vídeo", "Selecciona un archivo de tu dispositivo")
    WorkflowRow("02", "Transcribir y traducir", "Prepararemos los diálogos")
    WorkflowRow("03", "Generar doblaje", "Asignaremos voces sintéticas")
    WorkflowRow("04", "Sincronizar y exportar", "Ajustaremos audio e imagen")
    Surface(color = Color(0xFF132A2A), shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Subtitles, contentDescription = null, tint = Color(0xFF54D6C8))
            Text("  El vídeo se abre desde el almacenamiento local; no se sube a un servidor.",
                color = Color(0xFFD5F5F0), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun VideoPreview(uri: Uri) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = false
        }
    }
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.release()
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AppSurface),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(10.dp)) {
            Text("Vista previa", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            AndroidView(
                modifier = Modifier.fillMaxWidth().height(210.dp),
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        this.player = player
                        useController = true
                    }
                },
                update = { it.player = player }
            )
        }
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    var cursor: Cursor? = null
    return try {
        cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME),
            null, null, null)
        if (cursor != null && cursor.moveToFirst()) {
            cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
        } else null
    } catch (_: Exception) {
        null
    } finally {
        cursor?.close()
    }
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
