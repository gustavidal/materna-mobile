package com.techbridge.materna.services.materna

import com.techbridge.materna.models.requests.CancelarJornadaRequest
import com.techbridge.materna.models.requests.ConcluirEtapaRequest
import com.techbridge.materna.models.requests.ConcluirCicloRequest
import com.techbridge.materna.models.requests.CriarVinculoEtapaRequest
import com.techbridge.materna.models.requests.FinalizarExecucaoJornadaRequest
import com.techbridge.materna.models.responses.CancelarJornadaResponse
import com.techbridge.materna.models.responses.CriarVinculoEtapaResponse
import com.techbridge.materna.models.responses.FinalizarExecucaoJornadaResponse
import com.techbridge.materna.models.responses.VinculoEtapaDoadoraResponse
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface VinculoEtapaDoadoraService {
    @Headers("Content-Type: application/json")
    @POST("vinculo-etapa-doadora")
    fun criarVinculoEtapa(
        @Body request: CriarVinculoEtapaRequest
    ): Call<CriarVinculoEtapaResponse>

    @GET("vinculo-etapa-doadora/doadora/me")
    fun buscarVinculosDoadora(): Call<VinculoEtapaDoadoraResponse>

    @Headers("Content-Type: application/json")
    @PATCH("vinculo-etapa-doadora/{id}")
    fun concluirEtapa(
        @Path("id") idVinculo: Int,
        @Body request: ConcluirEtapaRequest
    ): Call<ResponseBody>

    @Headers("Content-Type: application/json")
    @PATCH("vinculo-etapa-doadora/{id}/concluir")
    fun concluirCiclo(
        @Path("id") idVinculo: Int,
        @Body request: ConcluirCicloRequest
    ): Call<ResponseBody>

    @Headers("Content-Type: application/json")
    @PUT("vinculo-etapa-doadora/{id}/cancelar")
    fun cancelarJornada(
        @Path("id") idVinculo: Int,
        @Body request: CancelarJornadaRequest
    ): Call<CancelarJornadaResponse>

    @Headers("Content-Type: application/json")
    @PATCH("vinculo-etapa-doadora/finalizar")
    fun finalizarExecucaoJornada(
        @Body request: FinalizarExecucaoJornadaRequest
    ): Call<FinalizarExecucaoJornadaResponse>
}
