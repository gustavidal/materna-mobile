package com.techbridge.materna.models.responses

import com.google.gson.annotations.SerializedName

data class FinalizarExecucaoJornadaResponse(
    val status: Boolean,

    @SerializedName("status_code")
    val statusCode: Int,

    val message: String? = null,
    val field: String? = null,
    val response: FinalizarExecucaoJornadaData? = null
)

data class FinalizarExecucaoJornadaData(
    @SerializedName("id_doadora")
    val idDoadora: Int,

    @SerializedName("id_jornada")
    val idJornada: Int,

    @SerializedName("id_instituicao")
    val idInstituicao: Int,

    @SerializedName("id_execucao")
    val idExecucao: Int,

    @SerializedName("registros_encerrados")
    val registrosEncerrados: Int
)
