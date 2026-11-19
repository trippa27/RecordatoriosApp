package com.example.recordatoriosapp

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaListado(
    state: ListadoUiState,
    onCrearRecordatorio: () -> Unit,
    onRecordatorioClick: (Int) -> Unit,
    onReintentar: () -> Unit,
    onSimularVacio: () -> Unit,
    onSimularError: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuAbierto by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFFF3F4F6),
        topBar = {
            TopAppBar(
                title = { Text("Mis Recordatorios") },
                actions = {
                    IconButton(onClick = { menuAbierto = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Simular estados"
                        )
                    }
                    DropdownMenu(
                        expanded = menuAbierto,
                        onDismissRequest = { menuAbierto = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Recargar datos") },
                            onClick = {
                                menuAbierto = false
                                onReintentar()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Simular estado vacío") },
                            onClick = {
                                menuAbierto = false
                                onSimularVacio()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Simular estado de error") },
                            onClick = {
                                menuAbierto = false
                                onSimularError()
                            }
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (state is ListadoUiState.ConDatos) {
                FloatingActionButton(onClick = onCrearRecordatorio) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Crear recordatorio"
                    )
                }
            }
        }
    ) { innerPadding ->
        when (state) {
            is ListadoUiState.Cargando -> {
                VistaEstado(
                    mensaje = "Cargando recordatorios...",
                    cargando = true,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is ListadoUiState.Vacio -> {
                VistaEstado(
                    titulo = "Sin recordatorios",
                    mensaje = "Todavía no existen recordatorios cargados.",
                    textoAccion = "Crear recordatorio",
                    onAccion = onCrearRecordatorio,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is ListadoUiState.Error -> {
                VistaEstado(
                    titulo = "Ocurrió un problema",
                    mensaje = state.mensaje,
                    textoAccion = "Reintentar",
                    onAccion = onReintentar,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is ListadoUiState.ConDatos -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = state.recordatorios,
                        key = { it.id }
                    ) { recordatorio ->
                        TarjetaRecordatorio(
                            recordatorio = recordatorio,
                            onClick = { onRecordatorioClick(recordatorio.id) }
                        )
                    }
                }
            }
        }
    }
}