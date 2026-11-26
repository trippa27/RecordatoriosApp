package com.example.recordatoriosapp

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.recordatoriosapp.data.local.CriterioOrden
import com.example.recordatoriosapp.data.local.PreferenciasApp
import com.example.recordatoriosapp.data.local.TemaApp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaListado(
    state: ListadoUiState,
    preferencias: PreferenciasApp,
    filtroPrioridad: Prioridad?,
    estaConectado: Boolean,
    syncState: SyncUiState,
    onCrearRecordatorio: () -> Unit,
    onRecordatorioClick: (Int) -> Unit,
    onAlternarCompletado: (Int) -> Unit,
    onFiltroPrioridadChange: (Prioridad?) -> Unit,
    onSincronizar: () -> Unit,
    onLimpiarMensajeSync: () -> Unit,
    onActualizarTema: (TemaApp) -> Unit,
    onActualizarMostrarCompletados: (Boolean) -> Unit,
    onActualizarOrden: (CriterioOrden) -> Unit,
    onSimularDatoInvalido: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mostrarPreferencias by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(syncState.mensaje) {
        val mensaje = syncState.mensaje
        if (mensaje != null) {
            snackbarHostState.showSnackbar(
                message = mensaje,
                duration = SnackbarDuration.Short
            )
            onLimpiarMensajeSync()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Mis Recordatorios") },
                actions = {
                    IconButton(
                        onClick = onSincronizar,
                        enabled = !syncState.sincronizando
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sincronizar con servidor"
                        )
                    }
                    IconButton(onClick = { mostrarPreferencias = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Preferencias"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCrearRecordatorio) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Crear recordatorio"
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (syncState.sincronizando) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (!estaConectado) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Sin conexión",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Sin conexión · Guardado local activo",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Filtros por prioridad conectados al DAO de Room
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filtroPrioridad == null,
                    onClick = { onFiltroPrioridadChange(null) },
                    label = { Text("Todas") }
                )
                FilterChip(
                    selected = filtroPrioridad == Prioridad.Alta,
                    onClick = { onFiltroPrioridadChange(Prioridad.Alta) },
                    label = { Text("Prioridad Alta") }
                )
                FilterChip(
                    selected = filtroPrioridad == Prioridad.Media,
                    onClick = { onFiltroPrioridadChange(Prioridad.Media) },
                    label = { Text("Media") }
                )
                FilterChip(
                    selected = filtroPrioridad == Prioridad.Baja,
                    onClick = { onFiltroPrioridadChange(Prioridad.Baja) },
                    label = { Text("Baja") }
                )
            }

            when (state) {
                is ListadoUiState.Cargando -> {
                    VistaEstado(
                        mensaje = "Cargando recordatorios...",
                        cargando = true
                    )
                }

                is ListadoUiState.Vacio -> {
                    VistaEstado(
                        titulo = "Sin recordatorios",
                        mensaje = if (filtroPrioridad != null || !preferencias.mostrarCompletados) {
                            "No hay recordatorios que coincidan con los filtros activos."
                        } else {
                            "Todavía no hay recordatorios guardados en el dispositivo."
                        },
                        textoAccion = "Crear recordatorio",
                        onAccion = onCrearRecordatorio
                    )
                }

                is ListadoUiState.Error -> {
                    VistaEstado(
                        titulo = "Ocurrió un problema",
                        mensaje = state.mensaje,
                        textoAccion = "Reintentar sincronización",
                        onAccion = onSincronizar
                    )
                }

                is ListadoUiState.ConDatos -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 88.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = state.recordatorios,
                            key = { it.id }
                        ) { recordatorio ->
                            TarjetaRecordatorio(
                                recordatorio = recordatorio,
                                onClick = { onRecordatorioClick(recordatorio.id) },
                                onAlternarCompletado = { onAlternarCompletado(recordatorio.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (mostrarPreferencias) {
        DialogoPreferencias(
            preferencias = preferencias,
            onActualizarTema = onActualizarTema,
            onActualizarMostrarCompletados = onActualizarMostrarCompletados,
            onActualizarOrden = onActualizarOrden,
            onSimularDatoInvalido = {
                onSimularDatoInvalido()
                mostrarPreferencias = false
            },
            onCerrar = { mostrarPreferencias = false }
        )
    }
}

@Composable
private fun DialogoPreferencias(
    preferencias: PreferenciasApp,
    onActualizarTema: (TemaApp) -> Unit,
    onActualizarMostrarCompletados: (Boolean) -> Unit,
    onActualizarOrden: (CriterioOrden) -> Unit,
    onSimularDatoInvalido: () -> Unit,
    onCerrar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Preferencias") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Tema visual",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TemaApp.entries.forEach { tema ->
                        FilterChip(
                            selected = preferencias.tema == tema,
                            onClick = { onActualizarTema(tema) },
                            label = { Text(tema.etiqueta) }
                        )
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Mostrar completados",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = preferencias.mostrarCompletados,
                        onCheckedChange = onActualizarMostrarCompletados
                    )
                }

                HorizontalDivider()

                Text(
                    text = "Ordenar listado por",
                    style = MaterialTheme.typography.titleSmall
                )
                CriterioOrden.entries.forEach { criterio ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = preferencias.orden == criterio,
                            onClick = { onActualizarOrden(criterio) }
                        )
                        Text(
                            text = criterio.etiqueta,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                HorizontalDivider()

                OutlinedButton(
                    onClick = onSimularDatoInvalido,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Probar dato inválido en DataStore")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCerrar) {
                Text("Listo")
            }
        }
    )
}