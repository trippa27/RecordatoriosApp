package com.example.recordatoriosapp.data.remote

import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

// DTO exclusivo del contrato del servicio remoto (nunca llega a las pantallas Compose)
data class RecordatorioDto(
    @SerializedName("id")
    val id: Int? = null,
    @SerializedName("userId")
    val userId: Int = 1,
    @SerializedName("title")
    val title: String,
    @SerializedName("completed")
    val completed: Boolean = false
)

// Resultado tipado para distinguir cada escenario de red dentro de la capa de datos
sealed interface ResultadoRemoto<out T> {
    data class Exito<T>(val datos: T) : ResultadoRemoto<T>
    data class SolicitudInvalida(val codigoHttp: Int, val mensaje: String) : ResultadoRemoto<Nothing>
    data class ErrorServidor(val codigoHttp: Int, val mensaje: String) : ResultadoRemoto<Nothing>
    data object Timeout : ResultadoRemoto<Nothing>
    data object SinConexion : ResultadoRemoto<Nothing>
    data class ErrorDesconocido(val mensaje: String) : ResultadoRemoto<Nothing>
}

// Ejecuta una llamada Retrofit que devuelve cuerpo JSON e interpreta códigos HTTP y excepciones
suspend fun <T> ejecutarLlamadaSegura(
    llamada: suspend () -> Response<T>
): ResultadoRemoto<T> {
    return try {
        val respuesta = llamada()
        when {
            respuesta.isSuccessful -> {
                val cuerpo = respuesta.body()
                if (cuerpo != null) {
                    ResultadoRemoto.Exito(cuerpo)
                } else {
                    ResultadoRemoto.ErrorDesconocido("El servidor respondió sin datos.")
                }
            }
            respuesta.code() in 400..499 -> {
                ResultadoRemoto.SolicitudInvalida(
                    codigoHttp = respuesta.code(),
                    mensaje = "Solicitud inválida (HTTP ${respuesta.code()})."
                )
            }
            respuesta.code() in 500..599 -> {
                ResultadoRemoto.ErrorServidor(
                    codigoHttp = respuesta.code(),
                    mensaje = "Error del servidor (HTTP ${respuesta.code()})."
                )
            }
            else -> {
                ResultadoRemoto.ErrorDesconocido("Respuesta inesperada (HTTP ${respuesta.code()}).")
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: SocketTimeoutException) {
        ResultadoRemoto.Timeout
    } catch (_: UnknownHostException) {
        ResultadoRemoto.SinConexion
    } catch (_: ConnectException) {
        ResultadoRemoto.SinConexion
    } catch (_: NoRouteToHostException) {
        ResultadoRemoto.SinConexion
    } catch (e: IOException) {
        ResultadoRemoto.SinConexion
    } catch (e: Exception) {
        ResultadoRemoto.ErrorDesconocido(e.message ?: "Error inesperado de red.")
    }
}

// Variante para operaciones sin cuerpo de respuesta (por ejemplo, DELETE)
suspend fun ejecutarAccionSegura(
    llamada: suspend () -> Response<Unit>
): ResultadoRemoto<Unit> {
    return try {
        val respuesta = llamada()
        when {
            respuesta.isSuccessful -> ResultadoRemoto.Exito(Unit)
            respuesta.code() in 400..499 -> {
                ResultadoRemoto.SolicitudInvalida(
                    codigoHttp = respuesta.code(),
                    mensaje = "Solicitud inválida (HTTP ${respuesta.code()})."
                )
            }
            respuesta.code() in 500..599 -> {
                ResultadoRemoto.ErrorServidor(
                    codigoHttp = respuesta.code(),
                    mensaje = "Error del servidor (HTTP ${respuesta.code()})."
                )
            }
            else -> {
                ResultadoRemoto.ErrorDesconocido("Respuesta inesperada (HTTP ${respuesta.code()}).")
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: SocketTimeoutException) {
        ResultadoRemoto.Timeout
    } catch (_: UnknownHostException) {
        ResultadoRemoto.SinConexion
    } catch (_: ConnectException) {
        ResultadoRemoto.SinConexion
    } catch (_: NoRouteToHostException) {
        ResultadoRemoto.SinConexion
    } catch (_: IOException) {
        ResultadoRemoto.SinConexion
    } catch (e: Exception) {
        ResultadoRemoto.ErrorDesconocido(e.message ?: "Error inesperado de red.")
    }
}