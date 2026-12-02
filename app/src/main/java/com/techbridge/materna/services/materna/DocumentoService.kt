package com.techbridge.materna.services.materna

import com.techbridge.materna.models.requests.EnviarDocumentoRequest
import com.techbridge.materna.models.responses.DocumentosDoadoraResponse
import com.techbridge.materna.models.responses.EnviarDocumentoResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path

interface DocumentoService {
    @Headers("Content-Type: application/json")
    @POST("documento/{id_jornada_doacao}")
    fun enviarDocumento(
        @Path("id_jornada_doacao") idVinculo: Int,
        @Body request: EnviarDocumentoRequest
    ): Call<EnviarDocumentoResponse>

    @GET("documento/doadora/me")
    fun buscarDocumentosDoadora(): Call<DocumentosDoadoraResponse>
}