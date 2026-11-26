package com.example.recordatoriosapp

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun textoPrioridad(prioridad: Prioridad): String = when (prioridad) {
    Prioridad.Baja -> "Baja"
    Prioridad.Media -> "Media"
    Prioridad.Alta -> "Alta"
}

fun textoEstado(estado: Estado): String = when (estado) {
    Estado.Pendiente -> "Pendiente"
    Estado.Completado -> "Completado"
    Estado.Vencido -> "Vencido"
}

fun formatearFecha(timestamp: Long): String {
    val formato = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    return formato.format(Date(timestamp))
}

@Composable
fun BadgeEstadoSync(
    estadoSync: EstadoSync,
    modifier: Modifier = Modifier
) {
    val (icono, colorFondo, colorTexto) = when (estadoSync) {
        EstadoSync.SINCRONIZADO -> Triple(
            Icons.Default.CheckCircle,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        EstadoSync.PENDIENTE -> Triple(
            Icons.Default.Info,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        EstadoSync.ERROR -> Triple(
            Icons.Default.Warning,
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = colorFondo
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icono,
                contentDescription = estadoSync.etiqueta,
                tint = colorTexto,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = estadoSync.etiqueta,
                style = MaterialTheme.typography.labelSmall,
                color = colorTexto
            )
        }
    }
}

@Composable
fun TarjetaRecordatorio(
    recordatorio: Recordatorio,
    onClick: () -> Unit,
    onAlternarCompletado: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorCategoria = coloresPorCategoria[recordatorio.categoria] ?: MaterialTheme.colorScheme.primary
    val completado = recordatorio.estado == Estado.Completado

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = completado,
                    onCheckedChange = { onAlternarCompletado() }
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = recordatorio.titulo,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (completado) TextDecoration.LineThrough else TextDecoration.None
                    )
                    Text(
                        text = formatearFecha(recordatorio.fechaCreacion),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                BadgeEstadoSync(estadoSync = recordatorio.estadoSync)
            }

            if (!recordatorio.descripcion.isNullOrBlank()) {
                Text(
                    text = recordatorio.descripcion,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(colorCategoria)
                    )
                    Text(
                        text = recordatorio.categoria.nombre,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Text(
                    text = "Prioridad: ${textoPrioridad(recordatorio.prioridad)} · ${textoEstado(recordatorio.estado)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun VistaEstado(
    mensaje: String,
    modifier: Modifier = Modifier,
    titulo: String? = null,
    cargando: Boolean = false,
    textoAccion: String? = null,
    onAccion: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (cargando) {
                CircularProgressIndicator()
            }
            if (titulo != null) {
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = mensaje,
                style = MaterialTheme.typography.bodyLarge
            )
            if (textoAccion != null && onAccion != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(onClick = onAccion) {
                    Text(textoAccion)
                }
            }
        }
    }
}