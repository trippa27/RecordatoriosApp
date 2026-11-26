package com.example.recordatoriosapp.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object EstadoSyncDb {
    const val SINCRONIZADO = "SINCRONIZADO"
    const val PENDIENTE_CREACION = "PENDIENTE_CREACION"
    const val PENDIENTE_ACTUALIZACION = "PENDIENTE_ACTUALIZACION"
    const val PENDIENTE_ELIMINACION = "PENDIENTE_ELIMINACION"
    const val ERROR_SYNC = "ERROR_SYNC"
}

@Entity(
    tableName = "recordatorios",
    indices = [
        // Garantiza a nivel de SQLite que un mismo remoteId nunca se duplique
        // (SQLite permite múltiples NULL para registros creados offline sin remoteId aún)
        Index(value = ["remoteId"], unique = true)
    ]
)
data class RecordatorioEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val remoteId: Int? = null,
    val titulo: String,
    val descripcion: String?,
    val categoria: String,
    val prioridad: String,
    val estado: String,
    val fechaCreacion: Long = System.currentTimeMillis(),
    val ultimaActualizacion: Long = System.currentTimeMillis(),
    val estadoSync: String = EstadoSyncDb.PENDIENTE_CREACION
)