package com.techbridge.materna.models.requests

import com.google.gson.annotations.SerializedName

data class FinalizarExecucaoJornadaRequest(
    @SerializedName("id_jornada")
    val idJornada: Int,

    @SerializedName("id_instituicao")
    val idInstituicao: Int
)
