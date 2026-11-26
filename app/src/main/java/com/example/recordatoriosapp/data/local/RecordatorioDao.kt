package com.example.recordatoriosapp.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordatorioDao {

    // --- CONSULTAS REACTIVAS PARA LA INTERFAZ (Flow) ---

    @Query(
        """
        SELECT * FROM recordatorios
        WHERE estadoSync != 'PENDIENTE_ELIMINACION'
        ORDER BY fechaCreacion DESC
        """
    )
    fun observarTodos(): Flow<List<RecordatorioEntity>>

    @Query("SELECT * FROM recordatorios WHERE id = :id LIMIT 1")
    fun observarPorId(id: Int): Flow<RecordatorioEntity?>

    @Query(
        """
        SELECT * FROM recordatorios
        WHERE estado = :estado AND estadoSync != 'PENDIENTE_ELIMINACION'
        ORDER BY fechaCreacion DESC
        """
    )
    fun observarPorEstado(estado: String): Flow<List<RecordatorioEntity>>

    @Query(
        """
        SELECT * FROM recordatorios
        WHERE prioridad = :prioridad AND estadoSync != 'PENDIENTE_ELIMINACION'
        ORDER BY fechaCreacion DESC
        """
    )
    fun observarPorPrioridad(prioridad: String): Flow<List<RecordatorioEntity>>

    @Query(
        """
        SELECT * FROM recordatorios
        WHERE categoria = :categoria AND estadoSync != 'PENDIENTE_ELIMINACION'
        ORDER BY fechaCreacion DESC
        """
    )
    fun observarPorCategoria(categoria: String): Flow<List<RecordatorioEntity>>

    // --- CONSULTAS PUNTUALES PARA EL REPOSITORIO Y SINCRONIZACIÓN ---

    @Query("SELECT * FROM recordatorios WHERE id = :id LIMIT 1")
    suspend fun obtenerPorId(id: Int): RecordatorioEntity?

    @Query("SELECT * FROM recordatorios WHERE remoteId = :remoteId LIMIT 1")
    suspend fun obtenerPorRemoteId(remoteId: Int): RecordatorioEntity?

    @Query(
        """
        SELECT * FROM recordatorios
        WHERE estadoSync != 'SINCRONIZADO'
        ORDER BY ultimaActualizacion ASC
        """
    )
    suspend fun obtenerPendientesDeSync(): List<RecordatorioEntity>

    // --- OPERACIONES DE ESCRITURA (CRUD) ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(recordatorio: RecordatorioEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarTodos(recordatorios: List<RecordatorioEntity>)

    @Update
    suspend fun actualizar(recordatorio: RecordatorioEntity)

    @Delete
    suspend fun eliminar(recordatorio: RecordatorioEntity)

    @Query("DELETE FROM recordatorios WHERE id = :id")
    suspend fun eliminarPorId(id: Int)

    @Query(
        """
        UPDATE recordatorios
        SET remoteId = :remoteId,
            estadoSync = :estadoSync,
            ultimaActualizacion = :timestamp
        WHERE id = :id
        """
    )
    suspend fun actualizarEstadoSync(
        id: Int,
        remoteId: Int?,
        estadoSync: String,
        timestamp: Long = System.currentTimeMillis()
    )
}