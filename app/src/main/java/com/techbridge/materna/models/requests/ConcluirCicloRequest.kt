package com.techbridge.materna.models.requests

import com.google.gson.annotations.SerializedName

data class ConcluirCicloRequest(
    @SerializedName("ciclo_esperado")
    val cicloEsperado: Int
)
