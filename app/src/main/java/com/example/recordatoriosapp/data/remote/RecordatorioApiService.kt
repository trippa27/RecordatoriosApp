package com.example.recordatoriosapp.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface RecordatorioApiService {

    @GET("todos")
    suspend fun obtenerRecordatorios(
        @Query("_limit") limite: Int = 8
    ): Response<List<RecordatorioDto>>

    @POST("todos")
    suspend fun crearRecordatorio(
        @Body recordatorio: RecordatorioDto
    ): Response<RecordatorioDto>

    @PUT("todos/{id}")
    suspend fun actualizarRecordatorio(
        @Path("id") remoteId: Int,
        @Body recordatorio: RecordatorioDto
    ): Response<RecordatorioDto>

    @DELETE("todos/{id}")
    suspend fun eliminarRecordatorio(
        @Path("id") remoteId: Int
    ): Response<Unit>
}