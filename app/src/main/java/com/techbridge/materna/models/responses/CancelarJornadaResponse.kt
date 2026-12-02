package com.techbridge.materna.models.responses

import com.google.gson.annotations.SerializedName

data class CancelarJornadaResponse(
    val status: Boolean,

    @SerializedName("status_code")
    val statusCode: Int,

    val message: String? = null,

    val response: CancelarJornadaData? = null
)

data class CancelarJornadaData(
    @SerializedName("id_doadora")
    val idDoadora: Int,

    @SerializedName("id_jornada")
    val idJornada: Int,

    @SerializedName("registros_encerrados")
    val registrosEncerrados: Int
)
