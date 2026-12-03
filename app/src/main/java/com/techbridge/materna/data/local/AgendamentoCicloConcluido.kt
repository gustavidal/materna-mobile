package com.techbridge.materna.data.local

import androidx.room.Entity

@Entity(
    tableName = "agendamentos_ciclos_concluidos",
    primaryKeys = ["idDoadora", "idJornada", "idVinculo", "idAgendamento"]
)
data class AgendamentoCicloConcluido(
    val idDoadora: Int,
    val idJornada: Int,
    val idVinculo: Int,
    val idAgendamento: Int,
    val dataConclusao: Long = System.currentTimeMillis()
)
