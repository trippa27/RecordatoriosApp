package com.example.recordatoriosapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.recordatoriosapp.data.local.CriterioOrden
import com.example.recordatoriosapp.data.local.PreferenciasApp
import com.example.recordatoriosapp.data.local.TemaApp
import com.example.recordatoriosapp.data.repository.RepositorioRecordatorios
import com.example.recordatoriosapp.data.repository.ResultadoSync
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ListadoUiState {
    data object Cargando : ListadoUiState
    data object Vacio : ListadoUiState
    data class ConDatos(val recordatorios: List<Recordatorio>) : ListadoUiState
    data class Error(val mensaje: String) : ListadoUiState
}

data class SyncUiState(
    val sincronizando: Boolean = false,
    val mensaje: String? = null,
    val esError: Boolean = false
)

data class CreacionUiState(
    val idEditando: Int? = null,
    val estadoEditando: Estado = Estado.Pendiente,
    val fechaCreacionEditando: Long = System.currentTimeMillis(),
    val titulo: String = "",
    val descripcion: String = "",
    val categoria: Categoria? = null,
    val prioridad: Prioridad? = null,
    val errorTitulo: String? = null,
    val errorDescripcion: String? = null,
    val errorCategoria: String? = null,
    val errorPrioridad: String? = null,
    val enviando: Boolean = false,
    val errorGuardado: String? = null,
    val guardadoExitoso: Boolean = false
) {
    val esEdicion: Boolean
        get() = idEditando != null

    val esFormularioValido: Boolean
        get() = titulo.trim().length >= 4 &&
                descripcion.length <= 200 &&
                categoria != null &&
                prioridad != null &&
                errorTitulo == null &&
                errorDescripcion == null &&
                !enviando
}

@OptIn(ExperimentalCoroutinesApi::class)
class RecordatoriosViewModel(
    private val repositorio: RepositorioRecordatorios
) : ViewModel() {

    // Preferencias reactivas desde DataStore
    val preferenciasState: StateFlow<PreferenciasApp> = repositorio.preferenciasFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PreferenciasApp()
        )

    // Estado de conectividad en tiempo real
    val estaConectado: StateFlow<Boolean> = repositorio.conectividadFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    // Filtro activo por prioridad (null = todas)
    private val _filtroPrioridad = MutableStateFlow<Prioridad?>(null)
    val filtroPrioridad: StateFlow<Prioridad?> = _filtroPrioridad.asStateFlow()

    // Estado de sincronización y mensajes recuperables
    private val _syncState = MutableStateFlow(SyncUiState())
    val syncState: StateFlow<SyncUiState> = _syncState.asStateFlow()

    // Flujo principal: consulta Room (con filtro DAO cuando corresponde) + aplica preferencias de DataStore
    private val recordatoriosBaseFlow = _filtroPrioridad.flatMapLatest { prioridad ->
        if (prioridad == null) {
            repositorio.observarRecordatorios()
        } else {
            repositorio.observarPorPrioridad(prioridad)
        }
    }

    val listadoState: StateFlow<ListadoUiState> = combine(
        recordatoriosBaseFlow,
        preferenciasState
    ) { lista, prefs ->
        val filtrados = if (prefs.mostrarCompletados) {
            lista
        } else {
            lista.filter { it.estado != Estado.Completado }
        }

        val ordenados = when (prefs.orden) {
            CriterioOrden.FECHA_RECIENTE -> filtrados.sortedByDescending { it.fechaCreacion }
            CriterioOrden.PRIORIDAD_ALTA -> filtrados.sortedWith(
                compareBy<Recordatorio> { pesoPrioridad(it.prioridad) }
                    .thenByDescending { it.fechaCreacion }
            )
            CriterioOrden.TITULO_AZ -> filtrados.sortedBy { it.titulo.lowercase() }
        }

        if (ordenados.isEmpty()) {
            ListadoUiState.Vacio
        } else {
            ListadoUiState.ConDatos(ordenados)
        }
    }
        .catch { e ->
            emit(ListadoUiState.Error(e.message ?: "Error al leer los recordatorios locales."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ListadoUiState.Cargando
        )

    // Detalle reactivo observado directamente desde Room por ID
    private val _detalleId = MutableStateFlow<Int?>(null)
    val detalleState: StateFlow<Recordatorio?> = _detalleId
        .flatMapLatest { id ->
            if (id == null) flowOf(null) else repositorio.observarPorId(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    // Estado del formulario (sirve tanto para crear como para editar)
    private val _creacionState = MutableStateFlow(CreacionUiState())
    val creacionState: StateFlow<CreacionUiState> = _creacionState.asStateFlow()

    init {
        // Sincronización automática controlada al iniciar o al recuperar conectividad
        viewModelScope.launch {
            repositorio.conectividadFlow
                .distinctUntilChanged()
                .collect { conectado ->
                    if (conectado) {
                        sincronizar(descargarRemotos = true)
                    }
                }
        }
    }

    // --- ACCIONES DEL LISTADO Y SINCRONIZACIÓN ---

    fun cambiarFiltroPrioridad(prioridad: Prioridad?) {
        _filtroPrioridad.value = prioridad
    }

    fun sincronizar(descargarRemotos: Boolean = true) {
        viewModelScope.launch {
            _syncState.update { it.copy(sincronizando = true) }
            val resultado = repositorio.sincronizar(descargarRemotos = descargarRemotos)
            procesarResultadoSync(resultado)
        }
    }

    fun limpiarMensajeSync() {
        _syncState.update { it.copy(mensaje = null, esError = false) }
    }

    // --- ACCIONES CRUD LOCAL-FIRST ---

    fun cargarDetalle(id: Int) {
        _detalleId.value = id
    }

    fun alternarCompletado(id: Int) {
        viewModelScope.launch {
            val resultado = repositorio.alternarCompletado(id)
            procesarResultadoSync(resultado)
        }
    }

    fun eliminarRecordatorio(id: Int, onEliminado: () -> Unit = {}) {
        viewModelScope.launch {
            val resultado = repositorio.eliminarRecordatorio(id)
            procesarResultadoSync(resultado)
            onEliminado()
        }
    }

    // --- ACCIONES DE PREFERENCIAS (DATASTORE) ---

    fun actualizarTema(tema: TemaApp) {
        viewModelScope.launch {
            repositorio.actualizarTema(tema)
        }
    }

    fun actualizarMostrarCompletados(mostrar: Boolean) {
        viewModelScope.launch {
            repositorio.actualizarMostrarCompletados(mostrar)
        }
    }

    fun actualizarOrden(orden: CriterioOrden) {
        viewModelScope.launch {
            repositorio.actualizarOrden(orden)
        }
    }

    fun simularDatoInvalidoEnPreferencias() {
        viewModelScope.launch {
            repositorio.simularDatoInvalidoEnOrden()
            _syncState.update {
                it.copy(
                    mensaje = "Se escribió un valor inválido en DataStore; la app aplicó el orden predeterminado.",
                    esError = false
                )
            }
        }
    }

    // --- FORMULARIO DE CREACIÓN Y EDICIÓN ---

    fun resetearFormulario() {
        _creacionState.value = CreacionUiState()
    }

    fun cargarParaEdicion(recordatorio: Recordatorio) {
        _creacionState.value = CreacionUiState(
            idEditando = recordatorio.id,
            estadoEditando = recordatorio.estado,
            fechaCreacionEditando = recordatorio.fechaCreacion,
            titulo = recordatorio.titulo,
            descripcion = recordatorio.descripcion.orEmpty(),
            categoria = recordatorio.categoria,
            prioridad = recordatorio.prioridad
        )
    }

    fun onTituloChange(nuevoTitulo: String) {
        val error = when {
            nuevoTitulo.isBlank() -> "El título es obligatorio."
            nuevoTitulo.trim().length < 4 -> "Debe tener al menos 4 caracteres."
            else -> null
        }
        _creacionState.update {
            it.copy(titulo = nuevoTitulo, errorTitulo = error, errorGuardado = null)
        }
    }

    fun onDescripcionChange(nuevaDescripcion: String) {
        val error = if (nuevaDescripcion.length > 200) {
            "Máximo 200 caracteres."
        } else {
            null
        }
        _creacionState.update {
            it.copy(descripcion = nuevaDescripcion, errorDescripcion = error, errorGuardado = null)
        }
    }

    fun onCategoriaSelect(categoria: Categoria) {
        _creacionState.update {
            it.copy(categoria = categoria, errorCategoria = null, errorGuardado = null)
        }
    }

    fun onPrioridadSelect(prioridad: Prioridad) {
        _creacionState.update {
            it.copy(prioridad = prioridad, errorPrioridad = null, errorGuardado = null)
        }
    }

    fun guardarRecordatorio() {
        val actual = _creacionState.value

        val errorTitulo = when {
            actual.titulo.isBlank() -> "El título es obligatorio."
            actual.titulo.trim().length < 4 -> "Debe tener al menos 4 caracteres."
            else -> null
        }
        val errorDescripcion = if (actual.descripcion.length > 200) "Máximo 200 caracteres." else null
        val errorCategoria = if (actual.categoria == null) "Seleccioná una categoría." else null
        val errorPrioridad = if (actual.prioridad == null) "Seleccioná una prioridad." else null

        if (errorTitulo != null || errorDescripcion != null || errorCategoria != null || errorPrioridad != null) {
            _creacionState.update {
                it.copy(
                    errorTitulo = errorTitulo,
                    errorDescripcion = errorDescripcion,
                    errorCategoria = errorCategoria,
                    errorPrioridad = errorPrioridad
                )
            }
            return
        }

        viewModelScope.launch {
            _creacionState.update { it.copy(enviando = true, errorGuardado = null) }
            try {
                val resultado = if (actual.idEditando == null) {
                    repositorio.crearRecordatorio(
                        titulo = actual.titulo.trim(),
                        descripcion = actual.descripcion.trim().ifBlank { null },
                        categoria = actual.categoria!!,
                        prioridad = actual.prioridad!!
                    )
                } else {
                    repositorio.actualizarRecordatorio(
                        Recordatorio(
                            id = actual.idEditando,
                            titulo = actual.titulo.trim(),
                            descripcion = actual.descripcion.trim().ifBlank { null },
                            categoria = actual.categoria!!,
                            prioridad = actual.prioridad!!,
                            estado = actual.estadoEditando,
                            fechaCreacion = actual.fechaCreacionEditando
                        )
                    )
                }
                procesarResultadoSync(resultado)
                _creacionState.update { it.copy(enviando = false, guardadoExitoso = true) }
            } catch (e: Exception) {
                _creacionState.update {
                    it.copy(
                        enviando = false,
                        errorGuardado = e.message ?: "No se pudo guardar en la base local."
                    )
                }
            }
        }
    }

    private fun procesarResultadoSync(resultado: ResultadoSync) {
        when (resultado) {
            is ResultadoSync.Exito -> {
                _syncState.value = SyncUiState(
                    sincronizando = false,
                    mensaje = resultado.mensaje,
                    esError = false
                )
            }
            is ResultadoSync.YaEnProgreso -> {
                // Evita sobrescribir el estado si ya hay una sincronización corriendo
                _syncState.update { it.copy(sincronizando = false) }
            }
            is ResultadoSync.SinConexion -> {
                _syncState.value = SyncUiState(
                    sincronizando = false,
                    mensaje = resultado.mensaje,
                    esError = false
                )
            }
            is ResultadoSync.Timeout -> {
                _syncState.value = SyncUiState(
                    sincronizando = false,
                    mensaje = resultado.mensaje,
                    esError = true
                )
            }
            is ResultadoSync.SolicitudInvalida -> {
                _syncState.value = SyncUiState(
                    sincronizando = false,
                    mensaje = resultado.mensaje,
                    esError = true
                )
            }
            is ResultadoSync.ErrorServidor -> {
                _syncState.value = SyncUiState(
                    sincronizando = false,
                    mensaje = resultado.mensaje,
                    esError = true
                )
            }
            is ResultadoSync.Error -> {
                _syncState.value = SyncUiState(
                    sincronizando = false,
                    mensaje = resultado.mensaje,
                    esError = true
                )
            }
        }
    }

    private fun pesoPrioridad(prioridad: Prioridad): Int = when (prioridad) {
        Prioridad.Alta -> 0
        Prioridad.Media -> 1
        Prioridad.Baja -> 2
    }
}