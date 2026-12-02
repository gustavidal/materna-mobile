package com.techbridge.materna.screens.dashboard

import android.content.Context
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.techbridge.materna.models.responses.CampanhaApiResponse
import com.techbridge.materna.models.responses.CampanhaResponse
import com.techbridge.materna.models.responses.PerfilDoadoraResponse
import com.techbridge.materna.models.responses.VinculoEtapaDoadoraResponse
import com.techbridge.materna.services.materna.MaternaRetrofitFactory
import com.google.gson.Gson
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.time.Instant
import java.time.format.DateTimeParseException

class DashboardScreenViewModel(
    context: Context,
) : ViewModel() {
    private val applicationContext = context.applicationContext

    private val _nomeDoadora = MutableLiveData<String>()
    val nomeDoadora: LiveData<String> = _nomeDoadora

    private val _campanhas = MutableLiveData<List<CampanhaResponse>>()
    val campanhas: LiveData<List<CampanhaResponse>> = _campanhas

    private val _carregandoCampanhas = MutableLiveData<Boolean>()
    val carregandoCampanhas: LiveData<Boolean> = _carregandoCampanhas

    private val _mensagemCampanhas = MutableLiveData<String?>()
    val mensagemCampanhas: LiveData<String?> = _mensagemCampanhas

    private var chamadaCampanhas: Call<CampanhaApiResponse>? = null

    fun atualizarNome(nome: String) {
        _nomeDoadora.value = nome
    }

    fun atualizarBancoSelecionado(selecionado: Boolean) {
        _bancoSelecionado.value = selecionado
    }

    private fun campanhaVigente(campanha: CampanhaResponse): Boolean {
        return try {
            val agora = Instant.now()
            val inicio = Instant.parse(campanha.dataInicio)
            val fim = Instant.parse(campanha.dataFim)

            campanha.isAtivo == 1 && !agora.isBefore(inicio) && !agora.isAfter(fim)
        } catch (e: DateTimeParseException) {
            Log.e("Campanhas", "Data inválida na campanha ${campanha.id}", e)
            false
        }
    }

    fun buscarCampanhas() {
        if (_carregandoCampanhas.value == true) return

        _carregandoCampanhas.value = true
        _mensagemCampanhas.value = null

        val call = MaternaRetrofitFactory(applicationContext).getCampanhaService().listarCampanhas()

        chamadaCampanhas = call

        call.enqueue(
            object : Callback<CampanhaApiResponse> {
                override fun onResponse(
                    call: Call<CampanhaApiResponse>,
                    response: Response<CampanhaApiResponse>,
                ) {
                    if (call.isCanceled) return

                    _carregandoCampanhas.value = false

                    Log.i("Campanhas", "Response: ${response.body()}")

                    if (response.isSuccessful) {
                        val resultado = response.body()

                        if (resultado?.status == true) {
                            _campanhas.value =
                                resultado.response
                                    ?.campanha
                                    .orEmpty()
                                    .filter { campanhaVigente(it) }
                                    .sortedByDescending { it.dataInicio }

                            _mensagemCampanhas.value = null
                        } else {
                            _campanhas.value = emptyList()
                            _mensagemCampanhas.value =
                                resultado?.message ?: "Não foi possível carregar as campanhas."
                        }
                    } else {
                        _campanhas.value = emptyList()

                        if (response.code() == 404) {
                            _mensagemCampanhas.value = null
                            return
                        }

                        val erro =
                            try {
                                response.errorBody()?.string()?.let {
                                    Gson().fromJson(it, CampanhaApiResponse::class.java)
                                }
                            } catch (e: Exception) {
                                null
                            }

                        _mensagemCampanhas.value =
                            erro?.message ?: "Erro ao buscar campanhas (HTTP ${response.code()})."

                        Log.e(
                            "Campanhas",
                            "Erro HTTP ${response.code()}: ${_mensagemCampanhas.value}",
                        )
                    }
                }

                override fun onFailure(
                    call: Call<CampanhaApiResponse>,
                    t: Throwable,
                ) {
                    if (call.isCanceled) return

                    _carregandoCampanhas.value = false
                    _campanhas.value = emptyList()

                    _mensagemCampanhas.value =
                        "Não foi possível conectar à API. Verifique se o backend está ativo."

                    Log.e("Campanhas", "Falha: ${t.message}", t)
                }
            },
        )
    }

    private var chamadaDoadora: Call<PerfilDoadoraResponse>? = null

    fun buscarNomeDoadora(idDoadora: Int) {
        if (idDoadora <= 0) return

        chamadaDoadora?.cancel()

        val call =
            MaternaRetrofitFactory(applicationContext).getDoadoraService().buscarDoadora(idDoadora)

        chamadaDoadora = call

        call.enqueue(
            object : Callback<PerfilDoadoraResponse> {

                override fun onResponse(
                    call: Call<PerfilDoadoraResponse>,
                    response: Response<PerfilDoadoraResponse>,
                ) {
                    if (call !== chamadaDoadora || call.isCanceled) return

                    val resultado = response.body()

                    if (response.isSuccessful && resultado?.status == true) {
                        val doadora =
                            resultado.response?.doadora?.firstOrNull { it.id == idDoadora }

                        _nomeDoadora.value = doadora?.nome.orEmpty()

                        Log.d(
                            "Dashboard",
                            "Nome recuperado: ${doadora?.nome}",
                        )
                    } else {
                        _nomeDoadora.value = ""

                        Log.e(
                            "Dashboard",
                            "Erro ao buscar doadora: HTTP ${response.code()}",
                        )
                    }
                }

                override fun onFailure(
                    call: Call<PerfilDoadoraResponse>,
                    t: Throwable,
                ) {
                    if (call !== chamadaDoadora || call.isCanceled) return

                    _nomeDoadora.value = ""

                    Log.e("Dashboard", "Falha ao buscar nome", t)
                }
            },
        )
    }

    // Adicione nas propriedades do DashboardScreenViewModel:
    private val _bancoSelecionado = MutableLiveData<Boolean>(true)
    val bancoSelecionado: LiveData<Boolean> = _bancoSelecionado

    private var chamadaVinculos: Call<VinculoEtapaDoadoraResponse>? = null

    fun verificarBancoSelecionado(idDoadora: Int) {
        val tag = "DashboardBanco"

        if (idDoadora <= 0) {
            Log.w(tag, "ID da doadora inválido ($idDoadora). Exibindo card de seleção de banco.")
            _bancoSelecionado.value = false
            return
        }

        chamadaVinculos?.cancel()
        Log.d(tag, "Consultando vínculos ativos para a doadora ID: $idDoadora")

        val call = MaternaRetrofitFactory(applicationContext)
            .getVinculoEtapaDoadoraService()
            .buscarVinculosDoadora()

        chamadaVinculos = call

        call.enqueue(
            object : Callback<VinculoEtapaDoadoraResponse> {
                override fun onResponse(
                    call: Call<VinculoEtapaDoadoraResponse>,
                    response: Response<VinculoEtapaDoadoraResponse>,
                ) {
                    if (call !== chamadaVinculos || call.isCanceled) return

                    Log.d(tag, "Resposta HTTP da consulta de vínculos: ${response.code()}")

                    if (response.isSuccessful && response.body()?.status == true) {
                        val jornadas = response.body()?.response?.jornadas.orEmpty()
                        Log.d(tag, "Total de jornadas retornadas: ${jornadas.size}")

                        val jornadaAtiva = jornadas.firstOrNull { jornada ->
                            jornada.isAtivo == 1 &&
                                    jornada.etapas.any { etapa ->
                                        etapa.vinculos.any { vinculo ->
                                            vinculo.encerrado == 0 &&
                                                    vinculo.status in listOf("em_andamento", "concluida")
                                        }
                                    }
                        }

                        val possuiVinculoAtivo = jornadaAtiva != null
                        _bancoSelecionado.value = possuiVinculoAtivo

                        if (possuiVinculoAtivo) {
                            Log.i(
                                tag,
                                "Vínculo ativo encontrado (Instituição ID: ${jornadaAtiva?.instituicao?.id}). Ocultando card de seleção.",
                            )
                        } else {
                            Log.i(tag, "Nenhum vínculo ativo encontrado. Exibindo card de seleção de banco.")
                        }
                    } else {
                        val erroApi = response.errorBody()?.string().orEmpty()
                        Log.w(tag, "Sem vínculos ativos ou retorno vazio (HTTP ${response.code()}): $erroApi")
                        _bancoSelecionado.value = false
                    }
                }

                override fun onFailure(
                    call: Call<VinculoEtapaDoadoraResponse>,
                    t: Throwable,
                ) {
                    if (call !== chamadaVinculos || call.isCanceled) return
                    Log.e(tag, "Falha de rede ao verificar banco selecionado: ${t.message}", t)
                }
            },
        )
    }

    override fun onCleared() {
        chamadaCampanhas?.cancel()
        chamadaDoadora?.cancel()
        chamadaVinculos?.cancel()
        super.onCleared()
    }
}
