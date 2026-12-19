package com.solractabmx.doblajeai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = AppSurface)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Tu estudio audiovisual", color = Color.White,
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Traduce diálogos, crea voces sintéticas y prepara el doblaje de tus vídeos.",
                color = Muted)
            Button(onClick = { /* El selector de vídeo se incorpora en la siguiente tarea. */ }) {
                Icon(Icons.Default.FolderOpen, contentDescription = null)
                Text("  Seleccionar vídeo")
            }
        }
    }
    Text("Flujo de trabajo", color = Color.White, style = MaterialTheme.typography.titleMedium)
    WorkflowRow("01", "Importar vídeo", "Selecciona un archivo de tu dispositivo")
    WorkflowRow("02", "Transcribir y traducir", "Prepararemos los diálogos")
    WorkflowRow("03", "Generar doblaje", "Asignaremos voces sintéticas")
    WorkflowRow("04", "Sincronizar y exportar", "Ajustaremos audio e imagen")
    Surface(color = Color(0xFF132A2A), shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Subtitles, contentDescription = null, tint = Color(0xFF54D6C8))
            Text("  Procesamiento local: tus vídeos permanecen en tu dispositivo.",
                color = Color(0xFFD5F5F0), style = MaterialTheme.typography.bodySmall)
        }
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
