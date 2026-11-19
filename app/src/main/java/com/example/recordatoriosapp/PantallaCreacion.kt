package com.example.recordatoriosapp

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

// 1. Componente controlado para campos de texto con validación accesible
@Composable
fun CampoTextoValidado(
    valor: String,
    onValorChange: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    mensajeError: String? = null,
    textoAyuda: String? = null,
    habilitado: Boolean = true,
    unaLinea: Boolean = true,
    lineasMinimas: Int = 1
) {
    val hayError = mensajeError != null

    OutlinedTextField(
        value = valor,
        onValueChange = onValorChange,
        label = { Text(etiqueta) },
        enabled = habilitado,
        isError = hayError,
        singleLine = unaLinea,
        minLines = lineasMinimas,
        trailingIcon = if (hayError) {
            {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Error de validación",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        } else null,
        supportingText = if (hayError || textoAyuda != null) {
            {
                if (hayError) {
                    Text(
                        text = mensajeError!!,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (textoAyuda != null) {
                    Text(text = textoAyuda)
                }
            }
        } else null,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                if (hayError) {
                    error(mensajeError!!)
                }
            }
    )
}

// 2. Componente controlado para seleccionar Categoría o Prioridad
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SelectorOpciones(
    etiqueta: String,
    opciones: List<T>,
    seleccionada: T?,
    onSeleccionar: (T) -> Unit,
    textoOpcion: (T) -> String,
    modifier: Modifier = Modifier,
    mensajeError: String? = null,
    habilitado: Boolean = true
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.titleMedium
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            opciones.forEach { opcion ->
                FilterChip(
                    selected = opcion == seleccionada,
                    onClick = { onSeleccionar(opcion) },
                    enabled = habilitado,
                    label = { Text(textoOpcion(opcion)) }
                )
            }
        }

        if (mensajeError != null) {
            Text(
                text = mensajeError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.semantics { error(mensajeError) }
            )
        }
    }
}

// 3. Pantalla de Creación conectada por estado inmutable y lambdas
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaCreacion(
    state: CreacionUiState,
    onTituloChange: (String) -> Unit,
    onDescripcionChange: (String) -> Unit,
    onCategoriaSelect: (Categoria) -> Unit,
    onPrioridadSelect: (Prioridad) -> Unit,
    onGuardar: (simularError: Boolean) -> Unit,
    onCancelar: () -> Unit,
    onGuardadoExitoso: () -> Unit,
    modifier: Modifier = Modifier
) {
    var simularErrorGuardado by remember { mutableStateOf(false) }

    // Apenas el ViewModel confirme el guardado, avisamos a la navegación para volver al listado
    LaunchedEffect(state.guardadoExitoso) {
        if (state.guardadoExitoso) {
            onGuardadoExitoso()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Nuevo recordatorio") },
                navigationIcon = {
                    IconButton(onClick = onCancelar, enabled = !state.enviando) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CampoTextoValidado(
                valor = state.titulo,
                onValorChange = onTituloChange,
                etiqueta = "Título *",
                mensajeError = state.errorTitulo,
                textoAyuda = "Mínimo 4 caracteres",
                habilitado = !state.enviando,
                unaLinea = true
            )

            CampoTextoValidado(
                valor = state.descripcion,
                onValorChange = onDescripcionChange,
                etiqueta = "Descripción (opcional)",
                mensajeError = state.errorDescripcion,
                textoAyuda = "${state.descripcion.length}/200 caracteres",
                habilitado = !state.enviando,
                unaLinea = false,
                lineasMinimas = 3
            )

            SelectorOpciones(
                etiqueta = "Categoría *",
                opciones = categoriasUnicas.toList(),
                seleccionada = state.categoria,
                onSeleccionar = onCategoriaSelect,
                textoOpcion = { it.nombre },
                mensajeError = state.errorCategoria,
                habilitado = !state.enviando
            )

            SelectorOpciones(
                etiqueta = "Prioridad *",
                opciones = listOf(Prioridad.Baja, Prioridad.Media, Prioridad.Alta),
                seleccionada = state.prioridad,
                onSeleccionar = onPrioridadSelect,
                textoOpcion = { textoPrioridad(it) },
                mensajeError = state.errorPrioridad,
                habilitado = !state.enviando
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Simular error al guardar",
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = simularErrorGuardado,
                    onCheckedChange = { simularErrorGuardado = it },
                    enabled = !state.enviando
                )
            }

            if (state.errorGuardado != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { error(state.errorGuardado) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Error al guardar",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = state.errorGuardado,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onCancelar,
                    enabled = !state.enviando,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancelar")
                }

                Button(
                    onClick = { onGuardar(simularErrorGuardado) },
                    enabled = state.esFormularioValido,
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.enviando) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Guardando...")
                    } else {
                        Text("Guardar")
                    }
                }
            }
        }
    }
}