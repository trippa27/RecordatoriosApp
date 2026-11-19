package com.example.recordatoriosapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// 1. El UiState: Define los 4 estados posibles que exige la consigna
sealed interface ListadoUiState {
    object Cargando : ListadoUiState
    object Vacio : ListadoUiState
    data class ConDatos(val recordatorios: List<Recordatorio>) : ListadoUiState
    data class Error(val mensaje: String) : ListadoUiState
}

data class CreacionUiState(
    val titulo: String = "",
    val descripcion: String = "",
    val categoria: Categoria? = null,
    val prioridad: Prioridad? = null,
    val errorTitulo: String? = null,
    val errorDescripcion: String? = null,
    val errorCategoria: String? = null,
    val errorPrioridad: String? = null,
    val enviando: Boolean = false,
    val guardadoExitoso: Boolean = false,
    val errorGuardado: String? = null
) {
    // Regla centralizada: el botón Guardar solo se habilita si todo es válido y no se está enviando
    val esFormularioValido: Boolean
        get() = titulo.trim().length >= 4 &&
                descripcion.length <= 200 &&
                categoria != null && categoria in categoriasUnicas &&
                prioridad != null &&
                !enviando
}

// 2. El ViewModel: El cerebro de nuestra app
class RecordatoriosViewModel(
    // Dependemos de la interfaz, no de la implementación (como pide la consigna)
    private val repositorio: RecordatorioRepository
) : ViewModel() {

    // MutableStateFlow: El estado interno que el ViewModel sí puede modificar
    private val _listadoState = MutableStateFlow<ListadoUiState>(ListadoUiState.Cargando)

    // StateFlow: El estado público (de solo lectura) que la pantalla va a observar
    val listadoState: StateFlow<ListadoUiState> = _listadoState.asStateFlow()

    init {
        // Apenas nace el ViewModel, mandamos a cargar los datos
        cargarRecordatorios()
    }

    fun cargarRecordatorios() {
        // Usamos .update para cambiar el estado de forma segura e inmutable
        _listadoState.update { ListadoUiState.Cargando }

        // viewModelScope nos permite hacer trabajos en segundo plano sin congelar la app
        viewModelScope.launch {
            try {
                // Le pedimos los datos al repositorio
                val datos = repositorio.obtenerRecordatorios()

                if (datos.isEmpty()) {
                    _listadoState.update { ListadoUiState.Vacio }
                } else {
                    _listadoState.update { ListadoUiState.ConDatos(datos) }
                }
            } catch (e: Exception) {
                _listadoState.update { ListadoUiState.Error("Ocurrió un error al cargar. Reintenta.") }
            }
        }
    }


    // --- ESTADOS DE CREACIÓN Y DETALLE ---
    private val _creacionState = MutableStateFlow(CreacionUiState())
    val creacionState: StateFlow<CreacionUiState> = _creacionState.asStateFlow()

    private val _detalleState = MutableStateFlow<Recordatorio?>(null)
    val detalleState: StateFlow<Recordatorio?> = _detalleState.asStateFlow()

    // --- SIMULACIÓN DE ESTADOS (Consigna 3) ---
    fun simularEstadoVacio() {
        _listadoState.update { ListadoUiState.Vacio }
    }

    fun simularEstadoError() {
        _listadoState.update {
            ListadoUiState.Error("No se pudieron cargar los recordatorios (error simulado).")
        }
    }

    // --- DETALLE POR ID (Consigna 5) ---
    fun cargarDetalle(id: Int) {
        viewModelScope.launch {
            _detalleState.value = repositorio.obtenerRecordatorioPorId(id)
        }
    }

    // --- EVENTOS Y VALIDACIONES DEL FORMULARIO (Consigna 2 y 3) ---
    fun onTituloChange(nuevoTitulo: String) {
        val error = if (nuevoTitulo.trim().length < 4) {
            "El título debe tener al menos 4 caracteres."
        } else null

        _creacionState.update {
            it.copy(titulo = nuevoTitulo, errorTitulo = error, errorGuardado = null)
        }
    }

    fun onDescripcionChange(nuevaDescripcion: String) {
        val error = if (nuevaDescripcion.length > 200) {
            "La descripción no puede superar los 200 caracteres."
        } else null

        _creacionState.update {
            it.copy(descripcion = nuevaDescripcion, errorDescripcion = error, errorGuardado = null)
        }
    }

    fun onCategoriaSelect(nuevaCategoria: Categoria) {
        val error = if (nuevaCategoria !in categoriasUnicas) {
            "Seleccioná una categoría válida."
        } else null

        _creacionState.update {
            it.copy(categoria = nuevaCategoria, errorCategoria = error, errorGuardado = null)
        }
    }

    fun onPrioridadSelect(nuevaPrioridad: Prioridad) {
        _creacionState.update {
            it.copy(prioridad = nuevaPrioridad, errorPrioridad = null, errorGuardado = null)
        }
    }

    fun guardarRecordatorio(simularError: Boolean = false) {
        val actual = _creacionState.value
        if (!actual.esFormularioValido) return

        _creacionState.update { it.copy(enviando = true, errorGuardado = null) }

        viewModelScope.launch {
            try {
                if (simularError) throw Exception("Fallo simulado al guardar.")

                val existentes = repositorio.obtenerRecordatorios()
                val nuevoId = (existentes.maxOfOrNull { it.id } ?: 0) + 1

                val nuevoRecordatorio = Recordatorio(
                    id = nuevoId,
                    titulo = actual.titulo.trim(),
                    descripcion = actual.descripcion.trim().ifEmpty { null },
                    categoria = actual.categoria!!,
                    prioridad = actual.prioridad!!,
                    estado = Estado.Pendiente
                )

                repositorio.guardarRecordatorio(nuevoRecordatorio)
                cargarRecordatorios() // Refrescamos el listado con el nuevo registro

                _creacionState.update { it.copy(enviando = false, guardadoExitoso = true) }
            } catch (e: Exception) {
                _creacionState.update {
                    it.copy(
                        enviando = false,
                        errorGuardado = "Error al guardar el recordatorio. Intentá nuevamente."
                    )
                }
            }
        }
    }

    fun resetearFormulario() {
        _creacionState.value = CreacionUiState()
    }
}