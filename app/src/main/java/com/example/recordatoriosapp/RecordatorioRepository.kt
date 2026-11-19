package com.example.recordatoriosapp

import kotlinx.coroutines.delay

// 1. La Interfaz (El Menú): Solo define QUÉ podemos hacer, no cómo.
interface RecordatorioRepository {
    // Usamos 'suspend' porque vamos a simular que estas operaciones tardan
    // un poco (como si consultaran a Internet o a una base de datos real).
    suspend fun obtenerRecordatorios(): List<Recordatorio>
    suspend fun obtenerRecordatorioPorId(id: Int): Recordatorio?
    suspend fun guardarRecordatorio(recordatorio: Recordatorio)
}

// 2. La Implementación (El Cocinero): Aquí escribimos el código real.
class RecordatorioRepositoryEnMemoria : RecordatorioRepository {

    // Convertimos tu lista original en una lista Mutable (que se puede modificar)
    // para poder guardar nuevos recordatorios en ella.
    private val memoria = listaRecordatorios.toMutableList()

    override suspend fun obtenerRecordatorios(): List<Recordatorio> {
        delay(1000) // Simulamos 1 segundo de "carga" de red
        return memoria.toList() // Devolvemos una copia de la lista
    }

    override suspend fun obtenerRecordatorioPorId(id: Int): Recordatorio? {
        // Busca y devuelve el recordatorio que coincida con el ID
        return memoria.find { it.id == id }
    }

    override suspend fun guardarRecordatorio(recordatorio: Recordatorio) {
        delay(1000) // Simulamos demora al guardar
        memoria.add(recordatorio)
    }
}