package com.techbridge.materna.services.materna

import com.techbridge.materna.models.requests.AtualizarDoadoraRequest
import com.techbridge.materna.models.requests.AtualizarFotoRequest
import com.techbridge.materna.models.requests.CadastroDoadora
import com.techbridge.materna.models.requests.RedefinirSenhaRequest
import com.techbridge.materna.models.responses.AtualizarDoadoraResponse
import com.techbridge.materna.models.responses.AtualizarFotoResponse
import com.techbridge.materna.models.responses.CadastroDoadoraResponse
import com.techbridge.materna.models.responses.PerfilDoadoraResponse
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface DoadoraService {
    @Headers("Content-Type: application/json")
    @POST("doadora")
    fun cadastrarDoadora(
        @Body doadora: CadastroDoadora
    ): Call<CadastroDoadoraResponse>

    @Headers("Content-Type: application/json")
    @PATCH("doadora/senha")
    fun redefinirSenha(
        @Body request: RedefinirSenhaRequest
    ): Call<ResponseBody>

    @Headers("Content-Type: application/json")
    @PUT("doadora/{id}")
    fun atualizarDoadora(
        @Path("id") idDoadora: Int,
        @Body doadora: AtualizarDoadoraRequest
    ): Call<AtualizarDoadoraResponse>

    @GET("doadora/{id}")
    fun buscarDoadora(
        @Path("id") id: Int
    ): Call<PerfilDoadoraResponse>

    @Headers("Content-Type: application/json")
    @PATCH("doadora/me")
    fun atualizarFoto(
        @Body request: AtualizarFotoRequest
    ): Call<AtualizarFotoResponse>
}