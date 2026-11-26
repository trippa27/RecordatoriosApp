package com.example.recordatoriosapp.data.repository

import com.example.recordatoriosapp.Categoria
import com.example.recordatoriosapp.Estado
import com.example.recordatoriosapp.Prioridad
import com.example.recordatoriosapp.Recordatorio
import com.example.recordatoriosapp.categoriasUnicas
import com.example.recordatoriosapp.data.local.CriterioOrden
import com.example.recordatoriosapp.data.local.EstadoSyncDb
import com.example.recordatoriosapp.data.local.GestorPreferencias
import com.example.recordatoriosapp.data.local.PreferenciasApp
import com.example.recordatoriosapp.data.local.RecordatorioDao
import com.example.recordatoriosapp.data.local.RecordatorioEntity
import com.example.recordatoriosapp.data.local.TemaApp
import com.example.recordatoriosapp.data.remote.RecordatorioApiService
import com.example.recordatoriosapp.data.remote.ResultadoRemoto
import com.example.recordatoriosapp.data.remote.ejecutarAccionSegura
import com.example.recordatoriosapp.data.remote.ejecutarLlamadaSegura
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

sealed interface ResultadoSync {
    data class Exito(
        val enviados: Int,
        val descargados: Int,
        val mensaje: String
    ) : ResultadoSync

    data object YaEnProgreso : ResultadoSync
    data class SinConexion(val mensaje: String) : ResultadoSync
    data class Timeout(val mensaje: String) : ResultadoSync
    data class SolicitudInvalida(val codigoHttp: Int, val mensaje: String) : ResultadoSync
    data class ErrorServidor(val codigoHttp: Int, val mensaje: String) : ResultadoSync
    data class Error(val mensaje: String) : ResultadoSync
}

interface RepositorioRecordatorios {
    val preferenciasFlow: Flow<PreferenciasApp>
    val conectividadFlow: Flow<Boolean>

    fun observarRecordatorios(): Flow<List<Recordatorio>>
    fun observarPorId(id: Int): Flow<Recordatorio?>
    fun observarPorEstado(estado: Estado): Flow<List<Recordatorio>>
    fun observarPorPrioridad(prioridad: Prioridad): Flow<List<Recordatorio>>
    fun observarPorCategoria(categoria: String): Flow<List<Recordatorio>>

    suspend fun crearRecordatorio(
        titulo: String,
        descripcion: String?,
        categoria: Categoria,
        prioridad: Prioridad
    ): ResultadoSync

    suspend fun actualizarRecordatorio(recordatorio: Recordatorio): ResultadoSync
    suspend fun alternarCompletado(id: Int): ResultadoSync
    suspend fun eliminarRecordatorio(id: Int): ResultadoSync
    suspend fun sincronizar(descargarRemotos: Boolean = true): ResultadoSync

    suspend fun actualizarTema(tema: TemaApp)
    suspend fun actualizarMostrarCompletados(mostrar: Boolean)
    suspend fun actualizarOrden(orden: CriterioOrden)
    suspend fun simularDatoInvalidoEnOrden()
}

class RepositorioRecordatoriosLocalFirst(
    private val dao: RecordatorioDao,
    private val preferencias: GestorPreferencias,
    private val apiService: RecordatorioApiService,
    private val monitorConectividad: MonitorConectividad
) : RepositorioRecordatorios {

    // Candado exclusivo: impide que múltiples eventos disparen sincronizaciones paralelas
    private val syncMutex = Mutex()

    override val preferenciasFlow: Flow<PreferenciasApp> = preferencias.preferenciasFlow
    override val conectividadFlow: Flow<Boolean> = monitorConectividad.estaConectadoFlow

    // --- LECTURAS SIEMPRE DESDE ROOM (Fuente Única de Verdad) ---

    override fun observarRecordatorios(): Flow<List<Recordatorio>> =
        dao.observarTodos().map { entidades -> entidades.map { it.toDomain() } }

    override fun observarPorId(id: Int): Flow<Recordatorio?> =
        dao.observarPorId(id).map { it?.toDomain() }

    override fun observarPorEstado(estado: Estado): Flow<List<Recordatorio>> =
        dao.observarPorEstado(estado.aTextoDb()).map { entidades -> entidades.map { it.toDomain() } }

    override fun observarPorPrioridad(prioridad: Prioridad): Flow<List<Recordatorio>> =
        dao.observarPorPrioridad(prioridad.aTextoDb()).map { entidades -> entidades.map { it.toDomain() } }

    override fun observarPorCategoria(categoria: String): Flow<List<Recordatorio>> =
        dao.observarPorCategoria(categoria).map { entidades -> entidades.map { it.toDomain() } }

    // --- OPERACIONES LOCAL-FIRST (Primero Room, luego intento controlado de sync) ---

    override suspend fun crearRecordatorio(
        titulo: String,
        descripcion: String?,
        categoria: Categoria,
        prioridad: Prioridad
    ): ResultadoSync = withContext(Dispatchers.IO) {
        val ahora = System.currentTimeMillis()
        val nuevaEntidad = RecordatorioEntity(
            id = 0,
            remoteId = null,
            titulo = titulo.trim(),
            descripcion = descripcion?.trim()?.ifBlank { null },
            categoria = categoria.nombre,
            prioridad = prioridad.aTextoDb(),
            estado = Estado.Pendiente.aTextoDb(),
            fechaCreacion = ahora,
            ultimaActualizacion = ahora,
            estadoSync = EstadoSyncDb.PENDIENTE_CREACION
        )
        dao.insertar(nuevaEntidad)
        sincronizar(descargarRemotos = false)
    }

    override suspend fun actualizarRecordatorio(
        recordatorio: Recordatorio
    ): ResultadoSync = withContext(Dispatchers.IO) {
        val existente = dao.obtenerPorId(recordatorio.id)
            ?: return@withContext ResultadoSync.Error("No se encontró el recordatorio local.")

        // Si nunca llegó al servidor, conserva PENDIENTE_CREACION para no enviarlo como PUT sin ID remoto
        val nuevoEstadoSync = if (existente.remoteId == null) {
            EstadoSyncDb.PENDIENTE_CREACION
        } else {
            EstadoSyncDb.PENDIENTE_ACTUALIZACION
        }

        val actualizada = recordatorio.toEntity(
            remoteId = existente.remoteId,
            estadoSyncDb = nuevoEstadoSync,
            ultimaActualizacion = System.currentTimeMillis()
        ).copy(fechaCreacion = existente.fechaCreacion)

        dao.actualizar(actualizada)
        sincronizar(descargarRemotos = false)
    }

    override suspend fun alternarCompletado(id: Int): ResultadoSync = withContext(Dispatchers.IO) {
        val existente = dao.obtenerPorId(id)
            ?: return@withContext ResultadoSync.Error("No se encontró el recordatorio local.")

        val actual = existente.toDomain()
        val nuevoEstado = if (actual.estado == Estado.Completado) {
            Estado.Pendiente
        } else {
            Estado.Completado
        }
        actualizarRecordatorio(actual.copy(estado = nuevoEstado))
    }

    override suspend fun eliminarRecordatorio(id: Int): ResultadoSync = withContext(Dispatchers.IO) {
        val existente = dao.obtenerPorId(id)
            ?: return@withContext ResultadoSync.Error("No se encontró el recordatorio local.")

        if (existente.remoteId == null) {
            // Nunca se envió al servidor: basta con borrarlo de Room
            dao.eliminarPorId(id)
            return@withContext ResultadoSync.Exito(
                enviados = 0,
                descargados = 0,
                mensaje = "Recordatorio eliminado localmente."
            )
        }

        // Marcado lógico: desaparece al instante de la UI y queda en cola de eliminación remota
        dao.actualizarEstadoSync(
            id = existente.id,
            remoteId = existente.remoteId,
            estadoSync = EstadoSyncDb.PENDIENTE_ELIMINACION
        )
        sincronizar(descargarRemotos = false)
    }

    // --- SINCRONIZACIÓN CONTROLADA SIN DUPLICADOS ---

    override suspend fun sincronizar(descargarRemotos: Boolean): ResultadoSync =
        withContext(Dispatchers.IO) {
            // tryLock evita ejecuciones concurrentes si llegan varios eventos de red al mismo tiempo
            if (!syncMutex.tryLock()) {
                return@withContext ResultadoSync.YaEnProgreso
            }

            try {
                if (!monitorConectividad.hayConexion()) {
                    return@withContext ResultadoSync.SinConexion(
                        "Sin conexión. Tus cambios quedan guardados en el dispositivo."
                    )
                }

                var enviados = 0
                var errorPendiente: ResultadoSync? = null

                // Fase 1: Enviar operaciones pendientes almacenadas en Room
                val pendientes = dao.obtenerPendientesDeSync()
                for (entidad in pendientes) {
                    val resultadoItem = sincronizarItemPendiente(entidad)
                    when (resultadoItem) {
                        is ResultadoSync.Exito -> enviados++
                        is ResultadoSync.SinConexion,
                        is ResultadoSync.Timeout -> {
                            // Error transitorio de red: detenemos el lote sin perder los pendientes
                            return@withContext resultadoItem
                        }
                        else -> {
                            errorPendiente = resultadoItem
                        }
                    }
                }

                // Fase 2: Descargar datos remotos y fusionarlos sin duplicar ni pisar pendientes locales
                var descargados = 0
                if (descargarRemotos) {
                    when (val respuesta = ejecutarLlamadaSegura { apiService.obtenerRecordatorios(limite = 8) }) {
                        is ResultadoRemoto.Exito -> {
                            val categorias = categoriasUnicas.toList()
                            respuesta.datos.forEachIndexed { indice, dto ->
                                val remoteId = dto.id ?: return@forEachIndexed
                                val existente = dao.obtenerPorRemoteId(remoteId)
                                val categoriaAsignada =
                                    categorias.getOrNull(indice % categorias.size)?.nombre ?: "Personal"

                                when {
                                    existente == null -> {
                                        dao.insertar(dto.toEntity(categoriaPorDefecto = categoriaAsignada))
                                        descargados++
                                    }
                                    existente.estadoSync == EstadoSyncDb.SINCRONIZADO -> {
                                        dao.actualizar(dto.toEntity(existente = existente))
                                    }
                                    else -> {
                                        // Conserva prioridad a los cambios locales aún no sincronizados
                                    }
                                }
                            }
                        }
                        is ResultadoRemoto.Timeout -> {
                            return@withContext ResultadoSync.Timeout(
                                "Tiempo de espera agotado al consultar el servidor. Se muestran datos locales."
                            )
                        }
                        is ResultadoRemoto.SinConexion -> {
                            return@withContext ResultadoSync.SinConexion(
                                "Sin acceso a internet. Se muestran datos locales."
                            )
                        }
                        is ResultadoRemoto.SolicitudInvalida -> {
                            return@withContext ResultadoSync.SolicitudInvalida(
                                respuesta.codigoHttp,
                                respuesta.mensaje
                            )
                        }
                        is ResultadoRemoto.ErrorServidor -> {
                            return@withContext ResultadoSync.ErrorServidor(
                                respuesta.codigoHttp,
                                respuesta.mensaje
                            )
                        }
                        is ResultadoRemoto.ErrorDesconocido -> {
                            return@withContext ResultadoSync.Error(respuesta.mensaje)
                        }
                    }
                }

                if (errorPendiente != null) {
                    return@withContext errorPendiente
                }

                val mensajeFinal = when {
                    enviados > 0 && descargados > 0 ->
                        "Sincronizado: $enviados enviados y $descargados descargados."
                    enviados > 0 ->
                        "Se sincronizaron $enviados cambios pendientes."
                    descargados > 0 ->
                        "Se descargaron $descargados recordatorios del servidor."
                    else ->
                        "Todo actualizado con el servidor."
                }

                ResultadoSync.Exito(
                    enviados = enviados,
                    descargados = descargados,
                    mensaje = mensajeFinal
                )
            } finally {
                syncMutex.unlock()
            }
        }

    private suspend fun sincronizarItemPendiente(entidad: RecordatorioEntity): ResultadoSync {
        return when (entidad.estadoSync) {
            EstadoSyncDb.PENDIENTE_CREACION -> enviarCreacion(entidad)

            EstadoSyncDb.PENDIENTE_ACTUALIZACION -> enviarActualizacion(entidad)

            EstadoSyncDb.PENDIENTE_ELIMINACION -> enviarEliminacion(entidad)

            EstadoSyncDb.ERROR_SYNC -> {
                if (entidad.remoteId == null) {
                    enviarCreacion(entidad)
                } else {
                    enviarActualizacion(entidad)
                }
            }

            else -> ResultadoSync.Exito(0, 0, "Sin cambios")
        }
    }

    private suspend fun enviarCreacion(entidad: RecordatorioEntity): ResultadoSync {
        return when (val res = ejecutarLlamadaSegura { apiService.crearRecordatorio(entidad.toDto()) }) {
            is ResultadoRemoto.Exito -> {
                val idRemotoDevuelto = res.datos.id
                // Protección para APIs simuladas (como JSONPlaceholder) que devuelven siempre id=201:
                // evita colisión con el índice UNIQUE(remoteId) en SQLite
                val remoteIdSeguro = resolverRemoteIdUnico(idRemotoDevuelto, entidad.id)
                dao.actualizarEstadoSync(
                    id = entidad.id,
                    remoteId = remoteIdSeguro,
                    estadoSync = EstadoSyncDb.SINCRONIZADO
                )
                ResultadoSync.Exito(1, 0, "Creado en servidor")
            }
            is ResultadoRemoto.Timeout ->
                ResultadoSync.Timeout("Timeout al enviar '${entidad.titulo}'. Queda pendiente.")
            is ResultadoRemoto.SinConexion ->
                ResultadoSync.SinConexion("Sin red al enviar '${entidad.titulo}'. Queda pendiente.")
            is ResultadoRemoto.SolicitudInvalida -> {
                dao.actualizarEstadoSync(entidad.id, entidad.remoteId, EstadoSyncDb.ERROR_SYNC)
                ResultadoSync.SolicitudInvalida(res.codigoHttp, res.mensaje)
            }
            is ResultadoRemoto.ErrorServidor -> {
                dao.actualizarEstadoSync(entidad.id, entidad.remoteId, EstadoSyncDb.ERROR_SYNC)
                ResultadoSync.ErrorServidor(res.codigoHttp, res.mensaje)
            }
            is ResultadoRemoto.ErrorDesconocido -> {
                dao.actualizarEstadoSync(entidad.id, entidad.remoteId, EstadoSyncDb.ERROR_SYNC)
                ResultadoSync.Error(res.mensaje)
            }
        }
    }

    private suspend fun enviarActualizacion(entidad: RecordatorioEntity): ResultadoSync {
        val remoteId = entidad.remoteId ?: return enviarCreacion(entidad)
        // JSONPlaceholder solo admite PUT en sus IDs base (1..200); para IDs locales nuevos reenvía POST
        val llamada = if (remoteId in 1..200) {
            ejecutarLlamadaSegura { apiService.actualizarRecordatorio(remoteId, entidad.toDto()) }
        } else {
            ejecutarLlamadaSegura { apiService.crearRecordatorio(entidad.toDto()) }
        }

        return when (llamada) {
            is ResultadoRemoto.Exito -> {
                dao.actualizarEstadoSync(
                    id = entidad.id,
                    remoteId = remoteId,
                    estadoSync = EstadoSyncDb.SINCRONIZADO
                )
                ResultadoSync.Exito(1, 0, "Actualizado en servidor")
            }
            is ResultadoRemoto.Timeout ->
                ResultadoSync.Timeout("Timeout al actualizar '${entidad.titulo}'. Queda pendiente.")
            is ResultadoRemoto.SinConexion ->
                ResultadoSync.SinConexion("Sin red al actualizar '${entidad.titulo}'. Queda pendiente.")
            is ResultadoRemoto.SolicitudInvalida -> {
                dao.actualizarEstadoSync(entidad.id, entidad.remoteId, EstadoSyncDb.ERROR_SYNC)
                ResultadoSync.SolicitudInvalida(llamada.codigoHttp, llamada.mensaje)
            }
            is ResultadoRemoto.ErrorServidor -> {
                dao.actualizarEstadoSync(entidad.id, entidad.remoteId, EstadoSyncDb.ERROR_SYNC)
                ResultadoSync.ErrorServidor(llamada.codigoHttp, llamada.mensaje)
            }
            is ResultadoRemoto.ErrorDesconocido -> {
                dao.actualizarEstadoSync(entidad.id, entidad.remoteId, EstadoSyncDb.ERROR_SYNC)
                ResultadoSync.Error(llamada.mensaje)
            }
        }
    }

    private suspend fun enviarEliminacion(entidad: RecordatorioEntity): ResultadoSync {
        val remoteId = entidad.remoteId
        if (remoteId == null) {
            dao.eliminarPorId(entidad.id)
            return ResultadoSync.Exito(1, 0, "Eliminado")
        }

        return when (val res = ejecutarAccionSegura { apiService.eliminarRecordatorio(remoteId) }) {
            is ResultadoRemoto.Exito -> {
                dao.eliminarPorId(entidad.id)
                ResultadoSync.Exito(1, 0, "Eliminado en servidor")
            }
            is ResultadoRemoto.SolicitudInvalida -> {
                // Si el servidor responde 404 (ya no existía), completamos la limpieza local
                if (res.codigoHttp == 404) {
                    dao.eliminarPorId(entidad.id)
                    ResultadoSync.Exito(1, 0, "Eliminado")
                } else {
                    dao.actualizarEstadoSync(entidad.id, entidad.remoteId, EstadoSyncDb.ERROR_SYNC)
                    ResultadoSync.SolicitudInvalida(res.codigoHttp, res.mensaje)
                }
            }
            is ResultadoRemoto.Timeout ->
                ResultadoSync.Timeout("Timeout al eliminar '${entidad.titulo}'. Queda pendiente.")
            is ResultadoRemoto.SinConexion ->
                ResultadoSync.SinConexion("Sin red al eliminar '${entidad.titulo}'. Queda pendiente.")
            is ResultadoRemoto.ErrorServidor -> {
                dao.actualizarEstadoSync(entidad.id, entidad.remoteId, EstadoSyncDb.ERROR_SYNC)
                ResultadoSync.ErrorServidor(res.codigoHttp, res.mensaje)
            }
            is ResultadoRemoto.ErrorDesconocido -> {
                dao.actualizarEstadoSync(entidad.id, entidad.remoteId, EstadoSyncDb.ERROR_SYNC)
                ResultadoSync.Error(res.mensaje)
            }
        }
    }

    private suspend fun resolverRemoteIdUnico(idRemotoDevuelto: Int?, localId: Int): Int {
        if (idRemotoDevuelto != null) {
            val ocupante = dao.obtenerPorRemoteId(idRemotoDevuelto)
            if (ocupante == null || ocupante.id == localId) {
                return idRemotoDevuelto
            }
        }
        return 10_000 + localId
    }

    // --- DELEGACIÓN DE PREFERENCIAS A DATASTORE ---

    override suspend fun actualizarTema(tema: TemaApp) = preferencias.actualizarTema(tema)

    override suspend fun actualizarMostrarCompletados(mostrar: Boolean) =
        preferencias.actualizarMostrarCompletados(mostrar)

    override suspend fun actualizarOrden(orden: CriterioOrden) = preferencias.actualizarOrden(orden)

    override suspend fun simularDatoInvalidoEnOrden() = preferencias.simularDatoInvalidoEnOrden()
}