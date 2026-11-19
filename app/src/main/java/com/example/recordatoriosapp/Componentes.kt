package com.example.recordatoriosapp


import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

// Funciones auxiliares para reutilizar los textos en Listado, Detalle y Formulario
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

// 1. Componente reutilizable para representar cada recordatorio
@Composable
fun TarjetaRecordatorio(
    recordatorio: Recordatorio,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorFondo = coloresPorCategoria[recordatorio.categoria] ?: Color.LightGray

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = colorFondo),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = recordatorio.titulo,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Categoría: ${recordatorio.categoria.nombre}",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Prioridad: ${textoPrioridad(recordatorio.prioridad)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "Estado: ${textoEstado(recordatorio.estado)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

// 2. Componente reutilizable para comunicar Carga, Vacío o Error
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
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            Text(
                text = mensaje,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )

            if (textoAccion != null && onAccion != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(onClick = onAccion) {
                    Text(text = textoAccion)
                }
            }
        }
    }
}