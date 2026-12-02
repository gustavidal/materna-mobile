
package com.techbridge.materna.models.responses

import com.google.gson.annotations.SerializedName

data class AgendamentosDoadoraResponse(
    val status: Boolean,

    @SerializedName("status_code")
    val statusCode: Int,

    val count: Int? = null,
    val message: String? = null,
    val response: AgendamentosDoadoraContainer? = null
)

data class AgendamentosDoadoraContainer(
    val agendamento: List<AgendamentoDoadoraItem> = emptyList()
)

data class AgendamentoDoadoraItem(
    @SerializedName("id_agendamento")
    val idAgendamento: Int,

    @SerializedName("id_vinculo")
    val idVinculo: Int,

    @SerializedName("data_agendamento")
    val dataAgendamento: String,

    val horario: String,

    @SerializedName("nome_doadora")
    val nomeDoadora: String,

    @SerializedName("tipo_atendimento")
    val tipoAtendimento: String,

    @SerializedName("status_agendamento")
    val statusAgendamento: String,

    @SerializedName("id_instituicao")
    val idInstituicao: Int,

    @SerializedName("nome_instituicao")
    val nomeInstituicao: String,

    val logradouro: String? = null,
    val numero: String? = null,
    val complemento: String? = null,
    val bairro: String? = null,
    val cep: String? = null,
    val cidade: String? = null,

    @SerializedName("sigla_estado")
    val siglaEstado: String? = null,

    val latitude: String? = null,
    val longitude: String? = null,

    @SerializedName("telefone_instituicao")
    val telefoneInstituicao: String? = null
)