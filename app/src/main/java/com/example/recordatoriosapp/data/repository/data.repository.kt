package com.example.recordatoriosapp.data.repository

import com.example.recordatoriosapp.Categoria
import com.example.recordatoriosapp.Estado
import com.example.recordatoriosapp.EstadoSync
import com.example.recordatoriosapp.Prioridad
import com.example.recordatoriosapp.Recordatorio
import com.example.recordatoriosapp.categoriasUnicas
import com.example.recordatoriosapp.data.local.EstadoSyncDb
import com.example.recordatoriosapp.data.local.RecordatorioEntity
import com.example.recordatoriosapp.data.remote.RecordatorioDto

// --- Conversiones seguras entre enums/sealed classes de Dominio y texto de Room ---

fun Prioridad.aTextoDb(): String = when (this) {
    Prioridad.Baja -> "BAJA"
    Prioridad.Media -> "MEDIA"
    Prioridad.Alta -> "ALTA"
}

fun prioridadDesdeDb(valor: String): Prioridad = when (valor.uppercase()) {
    "BAJA" -> Prioridad.Baja
    "ALTA" -> Prioridad.Alta
    else -> Prioridad.Media
}

fun Estado.aTextoDb(): String = when (this) {
    Estado.Pendiente -> "PENDIENTE"
    Estado.Completado -> "COMPLETADO"
    Estado.Vencido -> "VENCIDO"
}

fun estadoDesdeDb(valor: String): Estado = when (valor.uppercase()) {
    "COMPLETADO" -> Estado.Completado
    "VENCIDO" -> Estado.Vencido
    else -> Estado.Pendiente
}

fun estadoSyncDesdeDb(valor: String): EstadoSync = when (valor) {
    EstadoSyncDb.SINCRONIZADO -> EstadoSync.SINCRONIZADO
    EstadoSyncDb.ERROR_SYNC -> EstadoSync.ERROR
    else -> EstadoSync.PENDIENTE
}

// --- Mapeo Entity (Room) <-> Dominio (UI / ViewModel) ---

fun RecordatorioEntity.toDomain(): Recordatorio = Recordatorio(
    id = id,
    titulo = titulo,
    descripcion = descripcion,
    categoria = Categoria(categoria),
    prioridad = prioridadDesdeDb(prioridad),
    estado = estadoDesdeDb(estado),
    fechaCreacion = fechaCreacion,
    estadoSync = estadoSyncDesdeDb(estadoSync)
)

fun Recordatorio.toEntity(
    remoteId: Int? = null,
    estadoSyncDb: String = EstadoSyncDb.PENDIENTE_CREACION,
    ultimaActualizacion: Long = System.currentTimeMillis()
): RecordatorioEntity = RecordatorioEntity(
    id = id,
    remoteId = remoteId,
    titulo = titulo,
    descripcion = descripcion,
    categoria = categoria.nombre,
    prioridad = prioridad.aTextoDb(),
    estado = estado.aTextoDb(),
    fechaCreacion = fechaCreacion,
    ultimaActualizacion = ultimaActualizacion,
    estadoSync = estadoSyncDb
)

// --- Mapeo DTO (Retrofit) <-> Entity (Room) ---

fun RecordatorioEntity.toDto(): RecordatorioDto = RecordatorioDto(
    id = remoteId,
    userId = 1,
    title = titulo,
    completed = estado == "COMPLETADO"
)

fun RecordatorioDto.toEntity(
    existente: RecordatorioEntity? = null,
    categoriaPorDefecto: String = categoriasUnicas.firstOrNull()?.nombre ?: "Personal"
): RecordatorioEntity {
    val estadoRemoto = if (completed) "COMPLETADO" else "PENDIENTE"
    return if (existente != null) {
        // Conserva metadatos locales que el servicio remoto no maneja (descripción, categoría, prioridad)
        existente.copy(
            remoteId = id ?: existente.remoteId,
            titulo = title.trim().ifBlank { existente.titulo },
            estado = estadoRemoto,
            ultimaActualizacion = System.currentTimeMillis(),
            estadoSync = EstadoSyncDb.SINCRONIZADO
        )
    } else {
        RecordatorioEntity(
            id = 0,
            remoteId = id,
            titulo = title.trim().ifBlank { "Recordatorio remoto" },
            descripcion = "Sincronizado desde el servicio remoto",
            categoria = categoriaPorDefecto,
            prioridad = "MEDIA",
            estado = estadoRemoto,
            estadoSync = EstadoSyncDb.SINCRONIZADO
        )
    }
}