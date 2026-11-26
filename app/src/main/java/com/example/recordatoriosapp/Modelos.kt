package com.example.recordatoriosapp

sealed class Estado {
    object Pendiente : Estado()
    object Completado : Estado()
    object Vencido : Estado()
}

sealed class Prioridad {
    object Baja : Prioridad()
    object Media : Prioridad()
    object Alta : Prioridad()
}

enum class EstadoSync(val etiqueta: String) {
    SINCRONIZADO("Sincronizado"),
    PENDIENTE("Pendiente de envío"),
    ERROR("Requiere reintento")
}

data class Categoria(
    val nombre: String
)

data class Recordatorio(
    val titulo: String,
    val id: Int,
    val categoria: Categoria,
    val prioridad: Prioridad,
    val estado: Estado,
    val descripcion: String? = null,
    val fechaCreacion: Long = System.currentTimeMillis(),
    val estadoSync: EstadoSync = EstadoSync.SINCRONIZADO
)