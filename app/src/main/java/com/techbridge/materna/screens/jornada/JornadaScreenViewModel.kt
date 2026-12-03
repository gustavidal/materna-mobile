package com.techbridge.materna.screens.jornada

import android.content.Context
import android.util.Log
import org.json.JSONException
import org.json.JSONObject
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techbridge.materna.data.local.AgendamentoCicloConcluido
import com.techbridge.materna.data.local.JornadaLocalProgress
import com.techbridge.materna.data.local.MaternaDatabaseProvider
import com.techbridge.materna.models.domain.JornadaEtapa
import com.techbridge.materna.models.domain.JornadaStatus
import com.techbridge.materna.models.requests.CancelarJornadaRequest
import com.techbridge.materna.models.requests.ConcluirEtapaRequest
import com.techbridge.materna.models.requests.ConcluirCicloRequest
import com.techbridge.materna.models.requests.CriarVinculoEtapaRequest
import com.techbridge.materna.models.requests.EnviarDocumentoRequest
import com.techbridge.materna.models.requests.FinalizarExecucaoJornadaRequest
import com.techbridge.materna.models.responses.CancelarJornadaResponse
import com.techbridge.materna.models.responses.CriarVinculoEtapaResponse
import com.techbridge.materna.models.responses.DocumentoDoadoraResponse
import com.techbridge.materna.models.responses.DocumentoResponse
import com.techbridge.materna.models.responses.DocumentosDoadoraResponse
import com.techbridge.materna.models.responses.FinalizarExecucaoJornadaResponse
import com.techbridge.materna.models.responses.EnviarDocumentoResponse
import com.techbridge.materna.models.responses.AgendamentosDoadoraResponse
import com.techbridge.materna.models.responses.AgendamentoDoadoraItem
import com.techbridge.materna.models.responses.InstituicaoApiResponse
import com.techbridge.materna.models.responses.JornadaResponse
import com.techbridge.materna.models.responses.VinculoEtapa
import com.techbridge.materna.models.responses.VinculoEtapaDoadoraResponse
import com.techbridge.materna.services.materna.MaternaRetrofitFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.time.LocalDate

enum class JornadaEstado {
    CARREGANDO,
    SEM_BANCO,
    COM_BANCO,
    AGUARDANDO_FINALIZACAO,
    FINALIZADA,
    ERRO
}

enum class DocumentoEstado {
    INICIAL,
    CARREGANDO,
    SUCESSO,
    ERRO
}

class JornadaScreenViewModel(
    context: Context
) : ViewModel() {
    private val applicationContext = context.applicationContext

    private val jornadaLocalProgressDao = MaternaDatabaseProvider
        .getDatabase(applicationContext)
        .jornadaLocalProgressDao()

    private val _estado = MutableLiveData<JornadaEstado>()
    val estado: LiveData<JornadaEstado> = _estado

    private val _etapas = MutableLiveData<List<JornadaEtapa>>()
    val etapas: LiveData<List<JornadaEtapa>> = _etapas

    private val _progresso = MutableLiveData<Int>()
    val progresso: LiveData<Int> = _progresso

    private val _mensagemErro = MutableLiveData<String>()
    val mensagemErro: LiveData<String> = _mensagemErro

    private val _nomeInstituicao = MutableLiveData<String>()
    val nomeInstituicao: LiveData<String> = _nomeInstituicao

    private val _idColeta = MutableLiveData<Int?>(null)
    val idColeta: LiveData<Int?> = _idColeta





    private var idInstituicaoSelecionada: Int? = null
    private var idDoadoraAtual: Int? = null
    val idDoadoraSelecionada: Int? get() = idDoadoraAtual
    private var idJornadaAtual: Int? = null
    val idJornadaSelecionada: Int? get() = idJornadaAtual
    private var jornadaCarregada: JornadaResponse? = null
    private var idPrimeiraEtapaReal: Int? = null
    private var etapasInstitucionaisConcluidas: Set<String> = emptySet()
    private var criandoVinculo = false
    private var concluindoEtapa = false
    private var ignorarProximaRecargaAposSeletorDocumento = false

    private val _cancelandoJornada = MutableLiveData(false)
    val cancelandoJornada: LiveData<Boolean> = _cancelandoJornada

    private val _erroCancelamento = MutableLiveData<String?>(null)
    val erroCancelamento: LiveData<String?> = _erroCancelamento

    private val _jornadaCancelada = MutableLiveData(false)
    val jornadaCancelada: LiveData<Boolean> = _jornadaCancelada

    private var cancelamentoConfirmadoApi = false

    // Ciclos restantes da etapa repetível (id real da etapa -> ciclos). Definidos pela instituição.
    private var ciclosRestantesPorEtapa: Map<Int, Int> = emptyMap()
    private var documentosInstituicaoPorEtapa: Map<Int, String> = emptyMap()

    private val _dataFinalizacao = MutableLiveData<Long?>(null)
    val dataFinalizacao: LiveData<Long?> = _dataFinalizacao

    private val _iniciandoNovaJornada = MutableLiveData(false)
    val iniciandoNovaJornada: LiveData<Boolean> = _iniciandoNovaJornada

    private val _erroIniciarNovaJornada = MutableLiveData<String?>(null)
    val erroIniciarNovaJornada: LiveData<String?> = _erroIniciarNovaJornada

    private fun marcadorFinalizacao(idInstituicao: Int) = "jornada_concluida_$idInstituicao"





    fun concluirEtapaEstatica(
        idEtapa: String,
        onSucesso: () -> Unit,
        onErro: (String) -> Unit
    ) {
        val idDoadora = idDoadoraAtual
        val idJornada = idJornadaAtual

        if (idDoadora == null || idJornada == null) {
            onErro("Não foi possível identificar a jornada.")
            return
        }

        val idsEstaticos = listOf(
            "conheca_doacao",
            "orientacoes",
            "questionario"
        )

        if (idEtapa !in idsEstaticos) {
            onErro("Etapa inválida.")
            return
        }

        val etapa = _etapas.value
            ?.firstOrNull { it.id == idEtapa }

        if (
            etapa == null ||
            etapa.status == JornadaStatus.BLOQUEADA
        ) {
            onErro("Esta etapa ainda não está disponível.")
            return
        }

        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    jornadaLocalProgressDao.salvarConclusao(
                        JornadaLocalProgress(
                            idDoadora = idDoadora,
                            idJornada = idJornada,
                            idEtapa = idEtapa
                        )
                    )
                }

                val finalizar: () -> Unit = {
                    concluindoEtapa = false

                    val proximaEtapa = when (idEtapa) {
                        "conheca_doacao" -> "orientacoes"
                        "orientacoes" -> "questionario"
                        else -> null
                    }

                    _etapas.value = _etapas.value.orEmpty().map {
                        when {
                            it.id == idEtapa -> it.copy(status = JornadaStatus.CONCLUIDA)

                            it.id == proximaEtapa && it.status == JornadaStatus.BLOQUEADA -> it.copy(status = JornadaStatus.ATUAL)

                            else -> it
                        }
                    }

                    calcularProgresso()
                    onSucesso()
                }

                if (idEtapa == "conheca_doacao") {
                    garantirVinculoPrimeiraEtapa(
                        onSucesso = finalizar,
                        onErro = { erro ->
                            concluindoEtapa = false
                            onErro(erro)
                        }
                    )
                } else {
                    finalizar()
                }

            } catch (e: Exception) {
                Log.e("Jornada", "Erro ao salvar conclusão", e)
                concluindoEtapa = false
                onErro("Não foi possível salvar a conclusão.")
            }
        }
    }

    private fun calcularProgresso() {
        val lista = _etapas.value.orEmpty()

        if (lista.isEmpty()) {
            _progresso.value = 0
            return
        }

        val concluidas = lista.count {
            it.status == JornadaStatus.CONCLUIDA
        }

        _progresso.value = (concluidas * 100) / lista.size
    }

    private fun testarBuscaInstituicao(idInstituicao: Int) {
        val call = MaternaRetrofitFactory(applicationContext)
            .getInstituicaoService()
            .buscarInstituicao(idInstituicao)

        call.enqueue(object : Callback<InstituicaoApiResponse> {
            override fun onResponse(
                call: Call<InstituicaoApiResponse>,
                response: Response<InstituicaoApiResponse>
            ) {
                Log.i("Jornada", "Response: ${response.body()}")

                if (response.isSuccessful && response.body()?.status == true) {
                    val instituicao = response.body()
                        ?.response
                        ?.instituicao
                        ?.firstOrNull()

                    _nomeInstituicao.value = instituicao?.nome.orEmpty()

                    _idColeta.value = instituicao?.idColeta

                    Log.d("JORNADA_COLETA", "ID coleta: ${_idColeta.value}")

                    val jornadasAtivas = instituicao
                        ?.jornadas
                        .orEmpty()
                        .filter { it.isAtivo == 1 }

                    if (jornadasAtivas.size == 1) {
                        val jornada = jornadasAtivas.first()
                        jornadaCarregada = jornada
                        val idDoadora = idDoadoraAtual
                        idPrimeiraEtapaReal = jornada.etapas
                            .minByOrNull { it.ordem }
                            ?.id
                        idJornadaAtual = jornada.id

                        if (idDoadora == null) {
                            _mensagemErro.value = "Não foi possível identificar a doadora."
                            _estado.value = JornadaEstado.ERRO
                            return
                        }

                        viewModelScope.launch {
                            try {
                                val etapasConcluidas = withContext(Dispatchers.IO) {
                                    jornadaLocalProgressDao
                                        .observarProgresso(
                                            idDoadora = idDoadora,
                                            idJornada = jornada.id
                                        )
                                        .first()
                                        .filter { it.concluida }
                                        .map { it.idEtapa }
                                        .toSet()
                                }

                                val idPrimeiraEtapa = idPrimeiraEtapaReal

                                if (idPrimeiraEtapa == null) {
                                    _mensagemErro.value = "Esta jornada não possui etapas disponíveis."
                                    _estado.value = JornadaEstado.ERRO
                                    return@launch
                                }

                                verificarVinculoPrimeiraEtapa(
                                    idDoadora = idDoadora,
                                    idJornada = jornada.id,
                                    idInstituicao = idInstituicao,
                                    idEtapa = idPrimeiraEtapa,

                                    onResultado = { possuiVinculo ->

                                        val finalizarCarregamento: () -> Unit = {
                                            _etapas.value = montarEtapasJornada(
                                                jornada = jornada,
                                                etapasConcluidas = etapasConcluidas,
                                                possuiVinculo = possuiVinculo
                                            )

                                            calcularProgresso()

                                            if (_progresso.value == 100) {
                                                _dataFinalizacao.value = System.currentTimeMillis()
                                                registrarJornadaConcluida(
                                                    idDoadora = idDoadora,
                                                    idJornada = jornada.id,
                                                    idInstituicao = idInstituicao
                                                )

                                                _estado.value = JornadaEstado.FINALIZADA
                                            } else {
                                                _estado.value = JornadaEstado.COM_BANCO
                                            }

                                            buscarDocumentosDoadora()

                                            Log.i("Jornada", "Jornada carregada com sucesso.")
                                        }

                                        val etapasEstaticasConcluidas = possuiVinculo && "orientacoes" in etapasConcluidas && "questionario" in etapasConcluidas

                                        if (etapasEstaticasConcluidas) {
                                            garantirProximoVinculo(
                                                jornada = jornada,

                                                onSucesso = finalizarCarregamento,

                                                onErro = { erro ->
                                                    _mensagemErro.value = erro
                                                    _estado.value = JornadaEstado.ERRO
                                                }
                                            )
                                        } else {
                                            finalizarCarregamento()
                                        }
                                    },

                                    onErro = { erro ->
                                        _mensagemErro.value = erro
                                        _estado.value = JornadaEstado.ERRO
                                    }
                                )

                                Log.i(
                                    "Jornada",
                                    "Progresso local recuperado: $etapasConcluidas"
                                )
                            } catch (e: Exception) {
                                _mensagemErro.value = "Não foi possível recuperar o progresso da jornada."
                                _estado.value = JornadaEstado.ERRO

                                Log.e(
                                    "Jornada",
                                    "Erro ao consultar o Room",
                                    e
                                )
                            }
                        }
                    } else {
                        _mensagemErro.value = "Este banco de leite ainda não possui uma jornada disponível."
                        _estado.value = JornadaEstado.ERRO
                        Log.e("Jornada", "Nenhuma jornada ativa encontrada.")
                    }

                    Log.i("Jornada", "Instituição: ${instituicao?.nome}")
                    Log.i("Jornada", "Jornadas ativas: ${jornadasAtivas.size}")

                    jornadasAtivas.forEach { jornada ->
                        Log.i("Jornada", "Jornada: ${jornada.nome} | Etapas: ${jornada.etapas.size}")
                    }
                } else {
                    _mensagemErro.value = "Não foi possível carregar sua jornada. Tente novamente."
                    _estado.value = JornadaEstado.ERRO

                    val erroApi = response.errorBody()?.string()

                    Log.e(
                        "Jornada",
                        """
                               Erro ao buscar instituição:
                               HTTP: ${response.code()}
                               URL: ${call.request().url}
                               Resposta do servidor: $erroApi
                               """.trimIndent()
                    )
                }
            }

            override fun onFailure(
                call: Call<InstituicaoApiResponse>,
                t: Throwable
            ) {
                if (call.isCanceled) return
                _mensagemErro.value = "Não foi possível conectar ao servidor. " + "Verifique sua conexão."
                _estado.value = JornadaEstado.ERRO
                Log.e("Jornada", "Falha: ${t.message}", t)
            }
        })
    }

    private fun garantirProximoVinculo(
        jornada: JornadaResponse,
        onSucesso: () -> Unit,
        onErro: (String) -> Unit
    ) {
        val tag = "JORNADA_PROXIMO_VINCULO"

        val proximaEtapa = jornada.etapas
            .sortedBy { it.ordem }
            .firstOrNull {
                "instituicao_${it.id}" !in etapasInstitucionaisConcluidas
            }

        if (proximaEtapa == null) {
            Log.i(tag, "Todas as etapas foram concluídas.")
            onSucesso()
            return
        }

        val etapaId = "instituicao_${proximaEtapa.id}"

        if (etapaId in _vinculosPorEtapa.value.orEmpty()) {
            Log.d(tag, "A etapa $etapaId já possui vínculo ativo.")
            onSucesso()
            return
        }

        Log.d(tag, "Criando vínculo para a etapa $etapaId")

        criarVinculoEtapa(
            idEtapa = proximaEtapa.id,

            onSucesso = { idVinculo ->
                _vinculosPorEtapa.value =
                    _vinculosPorEtapa.value.orEmpty() +
                            (etapaId to idVinculo)

                associarDocumentosEtapas()

                Log.i(tag, "Novo vínculo criado: $idVinculo")

                onSucesso()
            },

            onErro = { erro ->
                Log.e(tag, erro)
                onErro(erro)
            }
        )
    }

    private fun montarEtapasJornada(
        jornada: JornadaResponse,
        etapasConcluidas: Set<String>,
        possuiVinculo: Boolean
    ): List<JornadaEtapa> {
        val idsEstaticos = listOf(
            "conheca_doacao",
            "orientacoes",
            "questionario"
        )

        val conclusoesValidas = if (possuiVinculo) {
            etapasConcluidas + "conheca_doacao"
        } else {
            etapasConcluidas - "conheca_doacao"
        }

        val primeiraPendente = idsEstaticos.indexOfFirst {
            it !in conclusoesValidas
        }

        val etapasIniciais = listOf(
            JornadaEtapa(
                id = "conheca_doacao",
                titulo = "Conheça a doação",
                descricao = "Entenda o impacto da doação",
                status = JornadaStatus.BLOQUEADA
            ),
            JornadaEtapa(
                id = "orientacoes",
                titulo = "Orientações",
                descricao = "Conheça os cuidados necessários",
                status = JornadaStatus.BLOQUEADA
            ),
            JornadaEtapa(
                id = "questionario",
                titulo = "Questionário inicial",
                descricao = "Responda às perguntas iniciais",
                status = JornadaStatus.BLOQUEADA
            )
        ).mapIndexed { index, etapa ->
            etapa.copy(
                status = when {
                    etapa.id in conclusoesValidas -> JornadaStatus.CONCLUIDA
                    index == primeiraPendente -> JornadaStatus.ATUAL
                    else -> JornadaStatus.BLOQUEADA
                }
            )
        }

        val etapasEstaticasConcluidas = idsEstaticos.all {
            it in conclusoesValidas
        }

        val etapasOrdenadas = jornada.etapas
            .sortedBy { it.ordem }

        val primeiraInstitucionalPendente = etapasOrdenadas
            .firstOrNull {
                "instituicao_${it.id}" !in etapasInstitucionaisConcluidas
            }
            ?.id

        val etapasInstituicao = etapasOrdenadas.map { etapa ->
            val etapaId = "instituicao_${etapa.id}"

            val descricaoEtapa = etapa.descricao

            JornadaEtapa(
                id = etapaId,
                titulo = etapa.titulo,
                descricao = descricaoEtapa,
                status = when {
                    etapaId in etapasInstitucionaisConcluidas -> JornadaStatus.CONCLUIDA
                    etapasEstaticasConcluidas && etapa.id == primeiraInstitucionalPendente && etapaId in _vinculosPorEtapa.value.orEmpty() -> JornadaStatus.ATUAL
                    else -> JornadaStatus.BLOQUEADA
                },
                isAgendavel = etapa.isAgendavel,
                isRepetivel = etapa.isRepetivel,
                isObrigatorio = etapa.isObrigatorio,
                isSolicitaArquivo = etapa.isSolicitaArquivo,
                isPrecisaAprovacao = etapa.isPrecisaAprovacao,
                documento = documentosInstituicaoPorEtapa[etapa.id]
                    ?: etapa.documento?.takeIf { it.isNotBlank() },
                ciclosRestantes = if (etapa.isRepetivel == 1) {
                    ciclosRestantesPorEtapa[etapa.id]
                } else {
                    null
                }
            )
        }

        return etapasIniciais + etapasInstituicao
    }

    private fun registrarJornadaConcluida(
        idDoadora: Int,
        idJornada: Int,
        idInstituicao: Int
    ) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    jornadaLocalProgressDao.salvarConclusao(
                        JornadaLocalProgress(
                            idDoadora = idDoadora,
                            idJornada = idJornada,
                            idEtapa = marcadorFinalizacao(idInstituicao)
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e("Jornada", "Erro ao registrar jornada concluída", e)
            }
        }
    }

    // Jornada deixou de ser listada pela API: se ela chegou ao fim, mostra "finalizada".
    private fun exibirFinalizada(
        idDoadora: Int,
        marcador: JornadaLocalProgress
    ) {
        idDoadoraAtual = idDoadora
        idJornadaAtual = marcador.idJornada

        val idInstituicao = marcador.idEtapa
            .removePrefix("jornada_concluida_")
            .toIntOrNull()

        idInstituicaoSelecionada = idInstituicao
        _dataFinalizacao.value = marcador.dataConclusao
        _estado.value = JornadaEstado.FINALIZADA

        if (idInstituicao != null) {
            MaternaRetrofitFactory(applicationContext)
                .getInstituicaoService()
                .buscarInstituicao(idInstituicao)
                .enqueue(object : Callback<InstituicaoApiResponse> {
                    override fun onResponse(
                        call: Call<InstituicaoApiResponse>,
                        response: Response<InstituicaoApiResponse>
                    ) {
                        _nomeInstituicao.value = response.body()
                            ?.response
                            ?.instituicao
                            ?.firstOrNull()
                            ?.nome
                            .orEmpty()
                    }

                    override fun onFailure(
                        call: Call<InstituicaoApiResponse>,
                        t: Throwable
                    ) = Unit
                })
        }
    }

    // Usado pela rota "jornada" quando a doadora não tem jornada ativa na API.
    fun verificarFinalizadaOuSemBanco(idDoadora: Int) {
        viewModelScope.launch {
            val marcador = try {
                withContext(Dispatchers.IO) {
                    jornadaLocalProgressDao.buscarMarcadorFinalizacao(idDoadora)
                }
            } catch (e: Exception) {
                null
            }

            if (marcador != null) {
                exibirFinalizada(idDoadora, marcador)
            } else {
                exibirSemBanco()
            }
        }
    }

    // Doadora quer começar outra jornada depois de finalizar a anterior.
    fun iniciarNovaJornada(onConcluido: () -> Unit) {
        val idDoadora = idDoadoraAtual
        val idJornada = idJornadaAtual
        val idInstituicao = idInstituicaoSelecionada

        if (_iniciandoNovaJornada.value == true) return
        if (idDoadora == null || idJornada == null || idInstituicao == null) {
            _erroIniciarNovaJornada.value = "Não foi possível identificar a jornada finalizada."
            return
        }

        _iniciandoNovaJornada.value = true
        _erroIniciarNovaJornada.value = null

        val request = FinalizarExecucaoJornadaRequest(
            idJornada = idJornada,
            idInstituicao = idInstituicao
        )

        MaternaRetrofitFactory(applicationContext)
            .getVinculoEtapaDoadoraService()
            .finalizarExecucaoJornada(request)
            .enqueue(object : Callback<FinalizarExecucaoJornadaResponse> {
                override fun onResponse(
                    call: Call<FinalizarExecucaoJornadaResponse>,
                    response: Response<FinalizarExecucaoJornadaResponse>
                ) {
                    val body = response.body()
                    val dados = body?.response
                    val valido = response.isSuccessful &&
                            body?.status == true &&
                            body.statusCode == response.code() &&
                            dados?.idDoadora == idDoadora &&
                            dados.idJornada == idJornada &&
                            dados.idInstituicao == idInstituicao &&
                            dados.idExecucao > 0

                    if (!valido) {
                        val erro = response.errorBody()?.string()
                        val mensagemApi = (body?.message ?: erro)?.let { texto ->
                            try {
                                val json = JSONObject(texto)
                                listOf(json.optString("message"), json.optString("field"))
                                    .filter(String::isNotBlank)
                                    .joinToString(" ")
                                    .takeIf(String::isNotBlank)
                            } catch (_: JSONException) {
                                texto.takeIf(String::isNotBlank)
                            }
                        }

                        _iniciandoNovaJornada.value = false
                        _erroIniciarNovaJornada.value = mensagemApi
                            ?: "Não foi possível encerrar a jornada atual (HTTP ${response.code()})."
                        return
                    }

                    viewModelScope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                jornadaLocalProgressDao.limparProgresso(idDoadora, idJornada)
                                jornadaLocalProgressDao.limparAgendamentosCicloConcluidos(idDoadora, idJornada)
                            }
                            _iniciandoNovaJornada.value = false
                            onConcluido()
                        } catch (e: Exception) {
                            Log.e("Jornada", "Execução encerrada, mas não foi possível limpar o progresso local.", e)
                            _iniciandoNovaJornada.value = false
                            _erroIniciarNovaJornada.value =
                                "A jornada foi encerrada, mas não foi possível limpar o progresso local. Tente novamente."
                        }
                    }
                }

                override fun onFailure(
                    call: Call<FinalizarExecucaoJornadaResponse>,
                    t: Throwable
                ) {
                    Log.e("Jornada", "Falha ao encerrar a execução finalizada.", t)
                    _iniciandoNovaJornada.value = false
                    _erroIniciarNovaJornada.value = "Falha de conexão ao encerrar a jornada. Tente novamente."
                }
            })
    }

    fun exibirSemBanco() {
        _mensagemErro.value = ""
        _estado.value = JornadaEstado.SEM_BANCO

        Log.d("JORNADA_DEBUG", "Doadora sem jornada vinculada.")
    }

    fun exibirErro(mensagem: String) {
        _mensagemErro.value = mensagem
        _estado.value = JornadaEstado.ERRO

        Log.e("JORNADA_DEBUG", mensagem)
    }

    fun carregarInstituicao(
        idInstituicao: Int,
        idDoadora: Int
    ) {
        val tag = "JORNADA_DEBUG"

        Log.d(tag, "Iniciando carregamento da jornada.")
        Log.d(tag, "ID Instituição: $idInstituicao")
        Log.d(tag, "ID Doadora: $idDoadora")

        if (idDoadora <= 0) {
            Log.e(tag, "ID da doadora inválido.")

            _mensagemErro.value =
                "Não foi possível identificar a doadora."

            _estado.value = JornadaEstado.ERRO
            return
        }

        if (idInstituicao <= 0) {
            Log.i(tag, "Nenhuma instituição selecionada.")

            _estado.value = JornadaEstado.SEM_BANCO
            return
        }

        idInstituicaoSelecionada = idInstituicao
        idDoadoraAtual = idDoadora
        documentosInstituicaoPorEtapa = emptyMap()

        _estado.value = JornadaEstado.CARREGANDO
        _mensagemErro.value = ""

        Log.d(tag, "Consultando instituição...")

        testarBuscaInstituicao(idInstituicao)
    }

    private fun garantirVinculoPrimeiraEtapa(
        onSucesso: () -> Unit,
        onErro: (String) -> Unit
    ) {
        val idDoadora = idDoadoraAtual
        val idJornada = idJornadaAtual
        val idInstituicao = idInstituicaoSelecionada
        val idEtapa = idPrimeiraEtapaReal

        if (
            idDoadora == null ||
            idJornada == null ||
            idInstituicao == null ||
            idEtapa == null
        ) {
            onErro("Dados da jornada incompletos.")
            return
        }

        if (criandoVinculo) {
            onErro("A vinculação já está em andamento. Aguarde.")
            return
        }

        concluindoEtapa = false

        criandoVinculo = true

        val service = MaternaRetrofitFactory(applicationContext)
            .getVinculoEtapaDoadoraService()

        service.buscarVinculosDoadora()
            .enqueue(object : Callback<VinculoEtapaDoadoraResponse> {

                override fun onResponse(
                    call: Call<VinculoEtapaDoadoraResponse>,
                    response: Response<VinculoEtapaDoadoraResponse>
                ) {
                    val erroApi = response.errorBody()?.string().orEmpty()

                    val semVinculos =
                        response.code() == 404 &&
                        erroApi.contains(
                            "\"status_code\"\\s*:\\s*404".toRegex()
                        ) &&
                        erroApi.contains("Não foram encontrados dados")

                    Log.d(
                        "JornadaVinculo",
                        "Consulta antes do POST: HTTP ${response.code()} | $erroApi"
                    )

                    if (
                        !semVinculos &&
                        (!response.isSuccessful || response.body()?.status != true)
                    ) {
                        criandoVinculo = false

                        onErro("Não foi possível verificar os vínculos existentes.")
                        return
                    }

                    if (semVinculos) {
                        Log.i(
                            "JornadaVinculo",
                            "Nenhum vínculo encontrado. Prosseguindo para o POST."
                        )
                    }

                    val vinculoExistente = response.body()
                        ?.response
                        ?.jornadas
                        .orEmpty()
                        .firstOrNull {
                            it.id == idJornada && it.instituicao.id == idInstituicao
                        }
                        ?.etapas
                        ?.firstOrNull { it.id == idEtapa }
                        ?.vinculos
                        ?.isNotEmpty() == true

                    if (vinculoExistente) {
                        criandoVinculo = false
                        onSucesso()
                        return
                    }

                    val request = CriarVinculoEtapaRequest(
                        idDoadora = idDoadora,
                        idEtapa = idEtapa,
                        idInstituicao = idInstituicao,
                        idJornada = idJornada
                    )

                    service.criarVinculoEtapa(request)
                        .enqueue(object : Callback<CriarVinculoEtapaResponse> {

                            override fun onResponse(
                                call: Call<CriarVinculoEtapaResponse>,
                                response: Response<CriarVinculoEtapaResponse>
                            ) {
                                criandoVinculo = false

                                if (
                                    response.isSuccessful &&
                                    response.body()?.status == true
                                ) {
                                    Log.i(
                                        "Jornada",
                                        "Vínculo criado: ${response.body()?.response?.id}"
                                    )
                                    onSucesso()
                                } else {
                                    Log.e(
                                        "Jornada",
                                        "Erro ao criar vínculo: HTTP ${response.code()}"
                                    )
                                    onErro("Não foi possível criar o vínculo.")
                                }
                            }

                            override fun onFailure(
                                call: Call<CriarVinculoEtapaResponse>,
                                t: Throwable
                            ) {
                                criandoVinculo = false
                                Log.e("Jornada", "Falha no POST", t)
                                onErro("Falha de conexão ao criar o vínculo.")
                            }
                        })
                }

                override fun onFailure(
                    call: Call<VinculoEtapaDoadoraResponse>,
                    t: Throwable
                ) {
                    criandoVinculo = false
                    Log.e("Jornada", "Falha no GET de vínculos", t)
                    onErro("Falha de conexão ao verificar o vínculo.")
                }
            })
    }

    private fun verificarVinculoPrimeiraEtapa(
        idDoadora: Int,
        idJornada: Int,
        idInstituicao: Int,
        idEtapa: Int,
        onResultado: (Boolean) -> Unit,
        onErro: (String) -> Unit
    ) {
        _agendamentosAceitosPorEtapa.value = emptyMap()

        MaternaRetrofitFactory(applicationContext)
            .getVinculoEtapaDoadoraService()
            .buscarVinculosDoadora()
            .enqueue(object : Callback<VinculoEtapaDoadoraResponse> {

                override fun onResponse(
                    call: Call<VinculoEtapaDoadoraResponse>,
                    response: Response<VinculoEtapaDoadoraResponse>
                ) {
                    val erroApi = response.errorBody()?.string().orEmpty()

                    Log.d(
                        "JornadaVinculo",
                        "HTTP: ${response.code()} | " +
                            "Status: ${response.body()?.status} | " +
                            "Erro: $erroApi"
                    )

                    if (
                        response.code() == 404 &&
                        erroApi.contains(
                            "\"status_code\"\\s*:\\s*404".toRegex()
                        ) &&
                        erroApi.contains("Não foram encontrados dados")
                    ) {
                        Log.i(
                            "Jornada",
                            "Nenhum vínculo encontrado. Liberando a Jornada."
                        )

                        etapasInstitucionaisConcluidas = emptySet()
                        ciclosRestantesPorEtapa = emptyMap()
                        documentosInstituicaoPorEtapa = emptyMap()
                        _vinculosPorEtapa.value = emptyMap()
                        associarDocumentosEtapas()

                        viewModelScope.launch {
                            val marcador = withContext(Dispatchers.IO) {
                                jornadaLocalProgressDao
                                    .buscarMarcadorFinalizacaoDaJornada(idDoadora, idJornada)
                            }

                            if (marcador != null) {
                                exibirFinalizada(idDoadora, marcador)
                            } else {
                                onResultado(false)
                            }
                        }
                        return
                    }
              
                    val semVinculos =
                        response.code() == 404 &&
                        erroApi.contains(
                            "\"status_code\"\\s*:\\s*404".toRegex()
                        ) &&
                        erroApi.contains("Não foram encontrados dados")

                    if (
                        !semVinculos &&
                        (!response.isSuccessful || response.body()?.status != true)
                    ) {
                        criandoVinculo = false

                        Log.e(
                            "JornadaVinculo",
                            "Falha ao consultar vínculos: HTTP ${response.code()} | $erroApi"
                        )

                        onErro("Não foi possível verificar os vínculos existentes.")
                        return
                    }

                    if (semVinculos) {
                        Log.i(
                            "JornadaVinculo",
                            "Doadora sem vínculos. Criando primeiro vínculo."
                        )
                    }

                    Log.d(
                        "JornadaVinculo",
                        "IDs esperados: jornada=$idJornada, instituicao=$idInstituicao, etapa=$idEtapa"
                    )

                    response.body()?.response?.jornadas?.forEach { jornada ->
                        Log.d(
                            "JornadaVinculo",
                            "Jornada recebida: ${jornada.id} | Instituição: ${jornada.instituicao.id}"
                        )

                        jornada.etapas.forEach { etapa ->
                            Log.d(
                                "JornadaVinculo",
                                "Etapa recebida: ${etapa.id} | Vínculos: ${etapa.vinculos.size}"
                            )

                            etapa.vinculos.forEach { vinculo ->
                                Log.d(
                                    "JornadaVinculo",
                                    """
                                            ==============================
                                            Jornada: ${jornada.id}
                                            Instituição: ${jornada.instituicao.id}
                                            Etapa: ${etapa.id}
                                            ID do vínculo: ${vinculo.id}
                                            Ciclo: ${vinculo.ciclo}
                                            Status: ${vinculo.status}
                                            Encerrado: ${vinculo.encerrado}
                                            Data de conclusão: ${vinculo.dataConclusao}
                                            ==============================
                                            """.trimIndent()
                                )
                            }
                        }
                    }

                    val jornadaDaDoadora = response.body()
                        ?.response
                        ?.jornadas
                        .orEmpty()
                        .firstOrNull {
                            it.id == idJornada &&
                                    it.instituicao.id == idInstituicao
                        }

                    val etapasDaJornada = jornadaDaDoadora
                        ?.etapas
                        .orEmpty()

                    documentosInstituicaoPorEtapa = etapasDaJornada
                        .mapNotNull { etapa ->
                            val documento = etapa.documento
                                ?.trim()
                                ?.takeIf { it.isNotEmpty() }
                                ?: etapa.vinculos
                                    .sortedByDescending { it.id }
                                    .firstNotNullOfOrNull { vinculo ->
                                        vinculo.documento
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() }
                                    }

                            documento?.let { etapa.id to it }
                        }
                        .toMap()

//                    Verifica se o vínculo já existiu, mesmo que esteja encerrado.
                    val possuiVinculo = etapasDaJornada.any { etapa ->
                        etapa.id == idEtapa &&
                                etapa.vinculos.isNotEmpty()
                    }

                    etapasInstitucionaisConcluidas = etapasDaJornada
                        .filter { etapa ->
                            val repetivel = jornadaCarregada?.etapas?.any {
                                it.id == etapa.id && it.isRepetivel == 1
                            } == true

                            if (repetivel) {
                                etapa.vinculos.any { it.encerrado == 1 }
                            } else {
                                jornadaCarregada?.etapas?.any {
                                    it.id == etapa.id && it.isRepetivel == 0
                                } == true &&
                                        etapa.vinculos.any { vinculo ->
                                            vinculo.status == "concluida" &&
                                                    !vinculo.dataConclusao.isNullOrBlank()
                                        }
                            }
                        }
                        .map { etapa ->
                            "instituicao_${etapa.id}"
                        }
                        .toSet()

                    // O vínculo repetível mantém o número de ciclos restantes em `ciclo`.
                    ciclosRestantesPorEtapa = etapasDaJornada
                        .filter { etapa ->
                            jornadaCarregada?.etapas?.any {
                                it.id == etapa.id && it.isRepetivel == 1
                            } == true
                        }
                        .mapNotNull { etapa ->
                            etapa.vinculos
                                .takeIf { it.isNotEmpty() }
                                ?.let { vinculos ->
                                    val cicloAtivo = vinculos
                                        .filter { it.encerrado == 0 }
                                        .maxByOrNull { it.id }
                                    etapa.id to (cicloAtivo?.ciclo ?: 0)
                                }
                        }
                        .toMap()

                    Log.d(
                        "JornadaVinculo",
                        "Etapas institucionais concluídas: $etapasInstitucionaisConcluidas"
                    )

                    val vinculos = response.body()
                        ?.response
                        ?.jornadas
                        .orEmpty()
                        .firstOrNull {
                            it.id == idJornada &&
                                    it.instituicao.id == idInstituicao
                        }
                        ?.etapas
                        .orEmpty()
                        .mapNotNull { etapa ->

                            val repetivel = jornadaCarregada?.etapas?.any {
                                it.id == etapa.id && it.isRepetivel == 1
                            } == true

                            val vinculoAtivo = if (repetivel) {
                                etapa.vinculos
                                    .filter { it.encerrado == 0 }
                                    .maxByOrNull { it.id }
                            } else {
                                etapa.vinculos
                                    .filter { isVinculoAtivo(it) }
                                    .maxByOrNull { it.id }
                            }

                            vinculoAtivo?.let {
                                "instituicao_${etapa.id}" to it.id
                            }
                        }
                        .toMap()

                    _vinculosPorEtapa.value = vinculos

                    associarDocumentosEtapas()

                    Log.d(
                        "DOCUMENTOS_API",
                        "Vínculos por etapa: $vinculos"
                    )

                    val etapasAgendaveisComVinculo = etapasDaJornada
                        .filter { etapaVinculada ->
                            jornadaCarregada?.etapas?.any { etapa ->
                                etapa.id == etapaVinculada.id && etapa.isAgendavel == 1
                            } == true && etapaVinculada.vinculos.isNotEmpty()
                        }

                    if (etapasAgendaveisComVinculo.isEmpty()) {
                        _agendamentosAceitosPorEtapa.value = emptyMap()
                        _agendamentoIdsAceitosPorEtapa.value = emptyMap()
                        onResultado(possuiVinculo)
                        return
                    }

                    MaternaRetrofitFactory(applicationContext)
                        .getAgendamentoService()
                        .listarAgendamentosDoadora()
                        .enqueue(object : Callback<AgendamentosDoadoraResponse> {
                            override fun onResponse(
                                call: Call<AgendamentosDoadoraResponse>,
                                response: Response<AgendamentosDoadoraResponse>
                            ) {
                                if (call.isCanceled) return

                                if (response.code() == 404) {
                                    _agendamentosAceitosPorEtapa.value = emptyMap()
                                    _agendamentoIdsAceitosPorEtapa.value = emptyMap()
                                    onResultado(possuiVinculo)
                                    return
                                }

                                val body = response.body()
                                if (!response.isSuccessful || body?.status != true) {
                                    val erroApi = response.errorBody()?.string().orEmpty()
                                    Log.e(
                                        "JornadaAgendamento",
                                        "Falha ao consultar agendamentos: HTTP ${response.code()} | $erroApi"
                                    )
                                    onErro("Não foi possível verificar a confirmação do agendamento.")
                                    return
                                }

                                val vinculoPorId = etapasAgendaveisComVinculo
                                    .mapNotNull { etapaVinculada ->
                                        val vinculoAtivo = etapaVinculada.vinculos
                                            .filter { it.encerrado == 0 }
                                            .maxByOrNull { it.id }
                                        vinculoAtivo?.id?.let { idVinculo ->
                                            idVinculo to "instituicao_${etapaVinculada.id}"
                                        }
                                    }
                                    .toMap()

                                val agendamentosAceitos = body.response
                                    ?.agendamento
                                    .orEmpty()
                                    .filter { agendamento ->
                                        agendamento.idInstituicao == idInstituicao &&
                                                agendamento.idVinculo in vinculoPorId.keys &&
                                                agendamento.statusAgendamento.equals(
                                                    "Aceito",
                                                    ignoreCase = true
                                                )
                                    }

                                viewModelScope.launch {
                                    val consumidosPorVinculo = withContext(Dispatchers.IO) {
                                        vinculoPorId.keys.associateWith { idVinculo ->
                                            jornadaLocalProgressDao.listarAgendamentosCicloConcluidos(
                                                idDoadora = idDoadora,
                                                idJornada = idJornada,
                                                idVinculo = idVinculo
                                            ).toSet()
                                        }
                                    }
                                    val consumidos = consumidosPorVinculo.mapValues { (idVinculo, ids) ->
                                        ids + _agendamentosConcluidosPorVinculo.value
                                            .orEmpty()[idVinculo].orEmpty()
                                    }
                                    _agendamentosConcluidosPorVinculo.value = consumidos

                                    val agendamentoAtualPorVinculo = agendamentosAceitos
                                        .filter { agendamento ->
                                            agendamento.idAgendamento !in consumidos
                                                .getOrDefault(agendamento.idVinculo, emptySet())
                                        }
                                        .groupBy { it.idVinculo }
                                        .mapValues { (_, itens) -> itens.maxByOrNull(AgendamentoDoadoraItem::idAgendamento)!! }

                                    _agendamentosAceitosPorEtapa.value = agendamentoAtualPorVinculo
                                        .mapNotNull { (idVinculo, _) ->
                                            vinculoPorId[idVinculo]?.let { it to idVinculo }
                                        }
                                        .toMap()
                                    _agendamentoIdsAceitosPorEtapa.value = agendamentoAtualPorVinculo
                                        .mapNotNull { (idVinculo, agendamento) ->
                                            vinculoPorId[idVinculo]?.let { it to agendamento.idAgendamento }
                                        }
                                        .toMap()

                                    onResultado(possuiVinculo)
                                }
                            }

                            override fun onFailure(
                                call: Call<AgendamentosDoadoraResponse>,
                                t: Throwable
                            ) {
                                if (call.isCanceled) return

                                Log.e(
                                    "JornadaAgendamento",
                                    "Falha de conexão ao consultar agendamentos.",
                                    t
                                )
                                onErro("Não foi possível verificar a confirmação do agendamento.")
                            }
                        })
                }

                override fun onFailure(
                    call: Call<VinculoEtapaDoadoraResponse>,
                    t: Throwable
                ) {
                    if (call.isCanceled) return

                    Log.e("Jornada", "Erro ao verificar vínculo", t)

                    onErro(
                        "Não foi possível verificar o vínculo. Tente novamente."
                    )
                }
            })
    }

    fun recarregarJornada() {
        if (ignorarProximaRecargaAposSeletorDocumento) {
            ignorarProximaRecargaAposSeletorDocumento = false
            return
        }

        if (
            _cancelandoJornada.value == true ||
            _jornadaCancelada.value == true ||
            _documentosEmRegistro.value.orEmpty().isNotEmpty() ||
            criandoVinculo ||
            concluindoEtapa
        ) return

        if (cancelamentoConfirmadoApi) {
            _cancelandoJornada.value = true
            _erroCancelamento.value = null

            finalizarCancelamentoLocal()
            return
        }

        val idInstituicao = idInstituicaoSelecionada ?: run {
            _estado.value = JornadaEstado.SEM_BANCO
            return
        }

        if (_estado.value == JornadaEstado.CARREGANDO) return

        _estado.value = JornadaEstado.CARREGANDO
        _mensagemErro.value = ""

        testarBuscaInstituicao(idInstituicao)
    }

    fun informarAberturaSeletorDocumento() {
        ignorarProximaRecargaAposSeletorDocumento = true
    }

    private val _documentosEnviados = MutableLiveData<Map<String, String>>(emptyMap())
    val documentosEnviados: LiveData<Map<String, String>> = _documentosEnviados

    private val _documentosDoadora = MutableLiveData<List<DocumentoDoadoraResponse>>(emptyList())
    val documentosDoadora: LiveData<List<DocumentoDoadoraResponse>> = _documentosDoadora

    private val _vinculosPorEtapa = MutableLiveData<Map<String, Int>>(emptyMap())
    val vinculosPorEtapa: LiveData<Map<String, Int>> = _vinculosPorEtapa

    private val _documentosPorEtapa = MutableLiveData<Map<String, DocumentoDoadoraResponse>>(emptyMap())
    val documentosPorEtapa: LiveData<Map<String, DocumentoDoadoraResponse>> = _documentosPorEtapa

    private val _estadoDocumentos = MutableLiveData(DocumentoEstado.INICIAL)
    val estadoDocumentos: LiveData<DocumentoEstado> = _estadoDocumentos

    private val _documentosEmRegistro = MutableLiveData<Set<String>>(emptySet())
    val documentosEmRegistro: LiveData<Set<String>> = _documentosEmRegistro

    private val _erroDocumentos = MutableLiveData<String?>(null)
    val erroDocumentos: LiveData<String?> = _erroDocumentos

    private val _errosRegistroDocumento = MutableLiveData<Map<String, String>>(emptyMap())
    val errosRegistroDocumento: LiveData<Map<String, String>> = _errosRegistroDocumento

    private val _documentosEmAvanco = MutableLiveData<Set<String>>(emptySet())
    val documentosEmAvanco: LiveData<Set<String>> = _documentosEmAvanco

    private val _errosAvancoDocumento = MutableLiveData<Map<String, String>>(emptyMap())
    val errosAvancoDocumento: LiveData<Map<String, String>> = _errosAvancoDocumento

    private val _agendamentosAceitosPorEtapa = MutableLiveData<Map<String, Int>>(emptyMap())
    val agendamentosAceitosPorEtapa: LiveData<Map<String, Int>> = _agendamentosAceitosPorEtapa

    private val _agendamentoIdsAceitosPorEtapa = MutableLiveData<Map<String, Int>>(emptyMap())
    val agendamentoIdsAceitosPorEtapa: LiveData<Map<String, Int>> = _agendamentoIdsAceitosPorEtapa

    private val _agendamentosConcluidosPorVinculo = MutableLiveData<Map<Int, Set<Int>>>(emptyMap())
    val agendamentosConcluidosPorVinculo: LiveData<Map<Int, Set<Int>>> = _agendamentosConcluidosPorVinculo

    private val _agendamentosEmAvanco = MutableLiveData<Set<String>>(emptySet())
    val agendamentosEmAvanco: LiveData<Set<String>> = _agendamentosEmAvanco

    private val _errosAvancoAgendamento = MutableLiveData<Map<String, String>>(emptyMap())
    val errosAvancoAgendamento: LiveData<Map<String, String>> = _errosAvancoAgendamento

    private var consultaDocumentosAtual: Call<DocumentosDoadoraResponse>? = null

    fun continuarAposAgendamento(etapaId: String) {
        if (etapaId in _agendamentosEmAvanco.value.orEmpty()) return

        val etapa = _etapas.value.orEmpty().firstOrNull { it.id == etapaId }
        val idVinculoAceito = _agendamentosAceitosPorEtapa.value.orEmpty()[etapaId]
        val idAgendamentoAceito = _agendamentoIdsAceitosPorEtapa.value.orEmpty()[etapaId]
        val repetivel = etapa?.isRepetivel == 1

        val erro = when {
            etapa == null ->
                "Não foi possível localizar esta etapa."
            etapa.status != JornadaStatus.ATUAL ->
                "Esta etapa não está disponível para continuação."
            etapa.isAgendavel != 1 ->
                "Esta etapa não pode avançar pelo aceite do agendamento."
            idVinculoAceito == null ||
                    _vinculosPorEtapa.value.orEmpty()[etapaId] != idVinculoAceito ->
                "O aceite do agendamento ainda não foi confirmado."
            repetivel && (etapa.ciclosRestantes == null || etapa.ciclosRestantes <= 0) ->
                "Esta etapa não possui ciclos restantes."
            repetivel && idAgendamentoAceito == null ->
                "Não foi possível identificar o agendamento deste ciclo."
            else -> null
        }

        if (erro != null) {
            _errosAvancoAgendamento.value =
                _errosAvancoAgendamento.value.orEmpty() + (etapaId to erro)
            return
        }

        _errosAvancoAgendamento.value = _errosAvancoAgendamento.value.orEmpty() - etapaId
        _agendamentosEmAvanco.value = _agendamentosEmAvanco.value.orEmpty() + etapaId

        concluirEtapaInstitucional(
            etapaId = etapaId,
            idVinculoConcluido = idVinculoAceito.takeIf { repetivel },
            idAgendamentoCiclo = idAgendamentoAceito.takeIf { repetivel },
            onSucesso = {
                _agendamentosEmAvanco.value = _agendamentosEmAvanco.value.orEmpty() - etapaId
                _errosAvancoAgendamento.value = _errosAvancoAgendamento.value.orEmpty() - etapaId
            },
            onErro = { mensagem ->
                _agendamentosEmAvanco.value = _agendamentosEmAvanco.value.orEmpty() - etapaId
                _errosAvancoAgendamento.value =
                    _errosAvancoAgendamento.value.orEmpty() + (etapaId to mensagem)
            }
        )
    }

    fun continuarAposAceite(etapaId: String) {
        if (etapaId in _documentosEmAvanco.value.orEmpty()) return

        fun registrarErro(mensagem: String) {
            _errosAvancoDocumento.value =
                _errosAvancoDocumento.value.orEmpty() + (etapaId to mensagem)
        }

        val etapa = _etapas.value.orEmpty().firstOrNull { it.id == etapaId }
        if (etapa == null) {
            registrarErro("Não foi possível localizar esta etapa.")
            return
        }

        val documento = _documentosPorEtapa.value.orEmpty()[etapaId]
        if (documento == null) {
            registrarErro("Não foi possível consultar o documento desta etapa.")
            return
        }

        val idVinculo = _vinculosPorEtapa.value.orEmpty()[etapaId]
        if (idVinculo == null) {
            registrarErro("Não foi possível localizar o vínculo desta etapa.")
            return
        }

        val erro = when {
            etapa.status != JornadaStatus.ATUAL ->
                "Esta etapa não está disponível para continuação."
            etapa.isSolicitaArquivo != 1 || etapa.isAgendavel == 1 ->
                "Esta etapa não pode avançar pelo aceite do documento."
            documento.idStatusDocumento != 2 || documento.idJornadaDoacao != idVinculo ->
                "O aceite do documento ainda não foi confirmado."
            else -> null
        }

        if (erro != null) {
            registrarErro(erro)
            return
        }

        _errosAvancoDocumento.value = _errosAvancoDocumento.value.orEmpty() - etapaId
        _documentosEmAvanco.value = _documentosEmAvanco.value.orEmpty() + etapaId

        avancarEtapaDocumento(
            etapaId = etapaId,
            idVinculo = idVinculo,
            onSucesso = {
                _documentosEmAvanco.value = _documentosEmAvanco.value.orEmpty() - etapaId
                _errosAvancoDocumento.value = _errosAvancoDocumento.value.orEmpty() - etapaId
            },
            onErro = { mensagem ->
                _documentosEmAvanco.value = _documentosEmAvanco.value.orEmpty() - etapaId
                _errosAvancoDocumento.value =
                    _errosAvancoDocumento.value.orEmpty() + (etapaId to mensagem)
            }
        )
    }

    fun registrarDocumentoEnviado(
        etapaId: String,
        url: String
    ) {
        if (
            _cancelandoJornada.value == true ||
            _jornadaCancelada.value == true
        ) return

        if (etapaId in _documentosEmRegistro.value.orEmpty()) {
            Log.w("DocumentoEnvio", "Registro já em andamento.")
            return
        }

        val documentoAtualEtapa = _documentosPorEtapa.value.orEmpty()[etapaId]
        val documentoLocalEnviado = _documentosEnviados.value.orEmpty()[etapaId]
        val documentoRecusado = documentoAtualEtapa?.idStatusDocumento == 3
        val possuiDocumentoNaoRecusado =
            (documentoAtualEtapa != null && !documentoRecusado) ||
                    (documentoLocalEnviado != null &&
                            (!documentoRecusado ||
                                    documentoLocalEnviado != documentoAtualEtapa?.documento))

        if (possuiDocumentoNaoRecusado) {
            finalizarRegistroDocumento(etapaId, "Esta etapa já possui um documento registrado.")
            return
        }

        val idEtapa = obterIdEtapaReal(etapaId)

        val etapa = _etapas.value?.firstOrNull {
            it.id == etapaId
        }

        if (
            idEtapa == null ||
            etapa == null ||
            etapa.status != JornadaStatus.ATUAL ||
            etapa.isSolicitaArquivo != 1
        ) {
            finalizarRegistroDocumento(
                etapaId,
                "Esta etapa não permite o envio de documentos."
            )
            return
        }

        if (_estadoDocumentos.value != DocumentoEstado.SUCESSO) {
            finalizarRegistroDocumento(
                etapaId,
                "Aguarde a consulta dos documentos."
            )
            return
        }

        iniciarRegistroDocumento(etapaId)

        obterVinculoEtapa(
            idEtapa = idEtapa,

            onSucesso = { idVinculo ->

                if (idVinculo != null) {
                    enviarDocumentoMaterna(
                        idVinculo = idVinculo,
                        url = url,
                        onSucesso = { documento ->
                            _documentosEnviados.value = _documentosEnviados.value.orEmpty() + (etapaId to documento.documento)
                            _vinculosPorEtapa.value = _vinculosPorEtapa.value.orEmpty() + (etapaId to idVinculo)

                            buscarDocumentosDoadora()
                            finalizarRegistroDocumento(etapaId)

                            Log.d(
                                "DocumentoEnvio",
                                "Documento registrado na API Materna."
                            )
                        },
                        onErro = { erro ->
                            buscarDocumentosDoadora()

                            finalizarRegistroDocumento(
                                etapaId,
                                erro
                            )
                        }
                    )
                } else {
                    finalizarRegistroDocumento(
                        etapaId,
                        "Nenhum vínculo ativo encontrado."
                    )
                }
            },

            onErro = { erro ->
                finalizarRegistroDocumento(
                    etapaId,
                    erro
                )
            }
        )
    }

    private fun obterIdEtapaReal(etapaId: String): Int? {
        if (!etapaId.startsWith("instituicao_")) {
            return null
        }

        return etapaId.removePrefix("instituicao_").toIntOrNull()
    }

    private fun isVinculoAtivo(vinculo: VinculoEtapa): Boolean {
        return vinculo.encerrado == 0 &&
                vinculo.status == "em_andamento"
    }

    private fun obterVinculoCancelavel(
        onSucesso: (Int?) -> Unit,
        onErro: (String) -> Unit
    ) {
        val idDoadora = idDoadoraAtual
        val idJornada = idJornadaAtual
        val idInstituicao = idInstituicaoSelecionada

        if (idDoadora == null || idJornada == null || idInstituicao == null) {
            onErro("Não foi possível identificar a jornada.")
            return
        }

        val call = MaternaRetrofitFactory(applicationContext)
            .getVinculoEtapaDoadoraService()
            .buscarVinculosDoadora()

        call.enqueue(object : Callback<VinculoEtapaDoadoraResponse> {
            override fun onResponse(
                call: Call<VinculoEtapaDoadoraResponse>,
                response: Response<VinculoEtapaDoadoraResponse>
            ) {
                val body = response.body()

                if (!response.isSuccessful || body?.status != true) {
                    onErro(
                        "Não foi possível consultar os vínculos (HTTP ${response.code()})."
                    )
                    return
                }

                val vinculo = body.response
                    ?.jornadas
                    .orEmpty()
                    .firstOrNull {
                        it.id == idJornada &&
                                it.instituicao.id == idInstituicao
                    }
                    ?.etapas
                    .orEmpty()
                    .flatMap { it.vinculos }
                    .filter { it.encerrado == 0 }.maxByOrNull { it.id }

                Log.d(
                    "JORNADA_CANCELAMENTO",
                    "Vínculo cancelável: ${vinculo?.id}"
                )

                onSucesso(vinculo?.id)
            }

            override fun onFailure(
                call: Call<VinculoEtapaDoadoraResponse>,
                t: Throwable
            ) {
                Log.e(
                    "JORNADA_CANCELAMENTO",
                    "Erro ao consultar vínculos",
                    t
                )

                onErro("Falha de conexão ao consultar os vínculos.")
            }
        })
    }

    private fun obterVinculoEtapa(
        idEtapa: Int,
        onSucesso: (Int?) -> Unit,
        onErro: (String) -> Unit,
        // Chamado quando a API informa que a doadora não tem mais nenhuma jornada ativa (404)
        onSemJornadaAtiva: (() -> Unit)? = null
    ) {
        val idDoadora = idDoadoraAtual
        val idJornada = idJornadaAtual
        val idInstituicao = idInstituicaoSelecionada

        if (
            idDoadora == null ||
            idJornada == null ||
            idInstituicao == null
        ) {
            onErro("Não foi possível identificar a jornada.")
            return
        }

        val service = MaternaRetrofitFactory(applicationContext)
            .getVinculoEtapaDoadoraService()

        service.buscarVinculosDoadora()
            .enqueue(object : Callback<VinculoEtapaDoadoraResponse> {

                override fun onResponse(
                    call: Call<VinculoEtapaDoadoraResponse>,
                    response: Response<VinculoEtapaDoadoraResponse>
                ) {
                    if (
                        !response.isSuccessful ||
                        response.body()?.status != true
                    ) {
                        Log.e(
                            "DocumentoEnvio",
                            "Erro ao buscar vínculo: HTTP ${response.code()}"
                        )

                        if (response.code() == 404 && onSemJornadaAtiva != null) {
                            onSemJornadaAtiva()
                            return
                        }

                        onErro("Não foi possível consultar os vínculos (HTTP ${response.code()}).")
                        return
                    }

                    val vinculo = response.body()
                        ?.response
                        ?.jornadas
                        .orEmpty()
                        .firstOrNull {
                            it.id == idJornada && it.instituicao.id == idInstituicao
                        }
                        ?.etapas
                        ?.firstOrNull { it.id == idEtapa }
                        ?.vinculos
                        .orEmpty()
                        .filter { isVinculoAtivo(it) }
                        .maxByOrNull { it.id }

                    if (vinculo == null) {
                        Log.w(
                            "DocumentoEnvio",
                            "Etapa $idEtapa sem vínculo ativo."
                        )

                        onSucesso(null)
                        return
                    }

                    Log.d(
                        "DocumentoEnvio",
                        "Etapa: $idEtapa | Vínculo: ${vinculo.id}"
                    )

                    onSucesso(vinculo.id)
                }

                override fun onFailure(
                    call: Call<VinculoEtapaDoadoraResponse>,
                    t: Throwable
                ) {
                    Log.e("DocumentoEnvio", "Falha ao buscar vínculo", t)

                    onErro("Falha de conexão ao buscar vínculo.")
                }
            })
    }

    private fun criarVinculoEtapa(
        idEtapa: Int,
        onSucesso: (Int) -> Unit,
        onErro: (String) -> Unit
    ) {
        val idDoadora = idDoadoraAtual
        val idJornada = idJornadaAtual
        val idInstituicao = idInstituicaoSelecionada

        if (
            idDoadora == null ||
            idJornada == null ||
            idInstituicao == null
        ) {
            onErro("Dados da jornada incompletos.")
            return
        }

        if (criandoVinculo) {
            onErro("Aguarde a criação do vínculo.")
            return
        }

        criandoVinculo = true

        val request = CriarVinculoEtapaRequest(
            idDoadora = idDoadora,
            idEtapa = idEtapa,
            idInstituicao = idInstituicao,
            idJornada = idJornada
        )

        MaternaRetrofitFactory(applicationContext)
            .getVinculoEtapaDoadoraService()
            .criarVinculoEtapa(request)
            .enqueue(object : Callback<CriarVinculoEtapaResponse> {

                override fun onResponse(
                    call: Call<CriarVinculoEtapaResponse>,
                    response: Response<CriarVinculoEtapaResponse>
                ) {
                    criandoVinculo = false

                    val idVinculo = response.body()?.response?.id

                    if (
                        response.isSuccessful &&
                        response.body()?.status == true &&
                        idVinculo != null
                    ) {
                        Log.d(
                            "DocumentoEnvio",
                            "Vínculo criado: $idVinculo"
                        )

                        onSucesso(idVinculo)
                    } else {
                        val erroApi = response.errorBody()?.string()
                        val mensagemApi = erroApi?.let { corpo ->
                            try {
                                val json = JSONObject(corpo)
                                listOf(
                                    json.optString("message"),
                                    json.optString("field")
                                )
                                    .filter(String::isNotBlank)
                                    .joinToString(" ")
                                    .takeIf(String::isNotBlank)
                            } catch (exception: JSONException) {
                                Log.w(
                                    "JornadaVinculo",
                                    "Resposta de erro não está em JSON.",
                                    exception
                                )
                                null
                            }
                        }

                        Log.e(
                            "DocumentoEnvio",
                            "Erro ao criar vínculo: HTTP ${response.code()} | $erroApi"
                        )

                        onErro(
                            mensagemApi
                                ?: response.body()?.message
                                ?: "Não foi possível criar o vínculo."
                        )
                    }
                }

                override fun onFailure(
                    call: Call<CriarVinculoEtapaResponse>,
                    t: Throwable
                ) {
                    criandoVinculo = false

                    Log.e(
                        "DocumentoEnvio",
                        "Falha ao criar vínculo",
                        t
                    )

                    onErro("Falha de conexão ao criar vínculo.")
                }
            })
    }

    private fun enviarDocumentoMaterna(
        idVinculo: Int,
        url: String,
        onSucesso: (DocumentoResponse) -> Unit,
        onErro: (String) -> Unit
    ) {
        val idDoadora = idDoadoraAtual

        if (idDoadora == null) {
            onErro("Doadora não identificada.")
            return
        }

        val request = EnviarDocumentoRequest(
            idDoadora = idDoadora,
            documento = url
        )

        MaternaRetrofitFactory(applicationContext)
            .getDocumentoService()
            .enviarDocumento(idVinculo, request)
            .enqueue(object : Callback<EnviarDocumentoResponse> {

                override fun onResponse(
                    call: Call<EnviarDocumentoResponse>,
                    response: Response<EnviarDocumentoResponse>
                ) {
                    Log.d("DocumentoEnvio", "HTTP: ${response.code()}")

                    val retorno = response.body()
                    val documento = retorno?.response

                    if (
                        response.isSuccessful &&
                        retorno?.status == true &&
                        documento != null
                    ) {
                        Log.d("DocumentoEnvio", "ID do documento: ${documento.idDocumento}")
                        Log.d("DocumentoEnvio", "ID do status: ${documento.idStatusDocumento}")
                        Log.d("DocumentoEnvio", "Status: ${documento.status}")
                        Log.d("DocumentoEnvio", "Mensagem: ${retorno.message}")

                        onSucesso(documento)
                    } else {
                        Log.e("DocumentoEnvio", "Falha HTTP ${response.code()}")

                        onErro(
                            retorno?.message ?: "Não foi possível registrar o documento."
                        )
                    }
                }

                override fun onFailure(
                    call: Call<EnviarDocumentoResponse>,
                    t: Throwable
                ) {
                    Log.e("DocumentoEnvio", "Falha na requisição: ${t.javaClass.simpleName}")

                    onErro("Falha na comunicação com a API Materna.")
                }
            })
    }

    private fun avancarEtapaDocumento(
        etapaId: String,
        idVinculo: Int,
        onSucesso: () -> Unit = {},
        onErro: (String) -> Unit = {}
    ) {
        val tag = "JORNADA_DOCUMENTO"

        val etapa = _etapas.value.orEmpty().firstOrNull { it.id == etapaId }

        if (
            etapa == null ||
            etapa.status != JornadaStatus.ATUAL ||
            etapa.isSolicitaArquivo != 1 ||
            etapa.isAgendavel == 1
        ) {
            Log.w(tag, "Etapa não elegível para continuação.")
            onErro("Esta etapa não está elegível para continuar.")
            return
        }

        if (etapa.isRepetivel == 1) {
            concluirEtapaInstitucional(
                etapaId = etapaId,
                idVinculoConcluido = idVinculo,
                onSucesso = onSucesso,
                onErro = onErro
            )
        } else {
            concluirEtapaInstitucional(etapaId, onSucesso = onSucesso, onErro = onErro)
        }
    }

    private fun atualizarStatusEtapas(etapaId: String) {
        val etapas = _etapas.value.orEmpty()

        val indiceAtual = etapas.indexOfFirst {
            it.id == etapaId
        }

        if (indiceAtual == -1) return

        if (etapas[indiceAtual].status != JornadaStatus.ATUAL) {
            return
        }

        _etapas.value = etapas.mapIndexed { index, etapa ->
            when {
                index == indiceAtual -> {
                    etapa.copy(
                        status = JornadaStatus.CONCLUIDA
                    )
                }

                index == indiceAtual + 1 &&
                        etapa.status == JornadaStatus.BLOQUEADA -> {
                    etapa.copy(
                        status = JornadaStatus.ATUAL
                    )
                }

                else -> etapa
            }
        }

        calcularProgresso()

        Log.d("JornadaVinculo", "Etapa concluída: $etapaId")
    }

    private fun encerrarVinculoEtapa(
        idVinculo: Int,
        repetivel: Boolean = false,
        cicloEsperado: Int? = null,
        onSucesso: () -> Unit,
        onErro: (String) -> Unit
    ) {
        val tag = "JORNADA_CONCLUSAO_API"

        val request = ConcluirEtapaRequest(
            dataConclusao = LocalDate.now().toString()
        )

        Log.d(tag, "Encerrando vínculo: $idVinculo")
        Log.d(tag, "Data de conclusão: ${request.dataConclusao}")

        val service = MaternaRetrofitFactory(applicationContext)
            .getVinculoEtapaDoadoraService()
        val call = if (repetivel) {
            val ciclo = cicloEsperado
            if (ciclo == null || ciclo < 1) {
                onErro("Não foi possível confirmar a quantidade de ciclos desta etapa.")
                return
            }
            service.concluirCiclo(
                idVinculo,
                ConcluirCicloRequest(cicloEsperado = ciclo)
            )
        } else {
            service.concluirEtapa(idVinculo, request)
        }

        call.enqueue(object : Callback<ResponseBody> {

                override fun onResponse(
                    call: Call<ResponseBody>,
                    response: Response<ResponseBody>
                ) {
                    Log.d(tag, "HTTP: ${response.code()}")
                    Log.d(tag, "URL: ${call.request().url}")

                    if (response.isSuccessful) {
                        val retorno = response.body()?.string()

                        Log.d(tag, "Resposta: $retorno")

                        onSucesso()
                    } else {
                        val erro = response.errorBody()?.string()

                        Log.e(tag, "Erro: $erro")

                        val mensagemErro = erro?.let { corpo ->
                            try {
                                val json = JSONObject(corpo)
                                listOf(
                                    json.optString("message"),
                                    json.optString("field")
                                )
                                    .filter(String::isNotBlank)
                                    .joinToString(" ")
                                    .takeIf(String::isNotBlank)
                            } catch (exception: JSONException) {
                                Log.w(tag, "Resposta de erro não está em JSON.", exception)
                                null
                            }
                        } ?: "Não foi possível concluir a etapa (HTTP ${response.code()})."

                        onErro(mensagemErro)
                    }
                }

                override fun onFailure(
                    call: Call<ResponseBody>,
                    t: Throwable
                ) {
                    Log.e(tag, "Falha na requisição", t)

                    onErro(
                        "Falha de conexão ao concluir a etapa."
                    )
                }
            })
    }

    private fun concluirEtapaInstitucional(
        etapaId: String,
        idVinculoConcluido: Int? = null,
        idAgendamentoCiclo: Int? = null,
        onSucesso: () -> Unit = {},
        onErro: (String) -> Unit = {}
    ) {
        if (
            _cancelandoJornada.value == true ||
            _jornadaCancelada.value == true
        ) {
            onErro("A jornada está sendo encerrada.")
            return
        }

        val tag = "JORNADA_CONCLUSAO"

        if (concluindoEtapa) {
            Log.w(tag, "Conclusão já em andamento.")
            onErro("Aguarde a conclusão da etapa em andamento.")
            return
        }

        val etapa = _etapas.value.orEmpty()
            .firstOrNull { it.id == etapaId }

        val idEtapa = obterIdEtapaReal(etapaId)

        if (
            etapa == null ||
            idEtapa == null ||
            etapa.status != JornadaStatus.ATUAL ||
            (etapa.isRepetivel != 0 && idVinculoConcluido == null)
        ) {
            Log.w(tag, "Etapa não elegível para conclusão.")
            onErro("Esta etapa não está elegível para conclusão.")
            return
        }

        concluindoEtapa = true

        if (idVinculoConcluido != null) {
            encerrarVinculoEtapa(
                idVinculo = idVinculoConcluido,
                repetivel = true,
                cicloEsperado = etapa.ciclosRestantes,
                onSucesso = {
                    concluindoEtapa = false
                    Log.i(tag, "Ciclo da etapa concluído: $etapaId")

                    if (idAgendamentoCiclo != null) {
                        val idDoadora = idDoadoraAtual
                        val idJornada = idJornadaAtual
                        if (idDoadora != null && idJornada != null) {
                            val consumidosAtuais = _agendamentosConcluidosPorVinculo.value.orEmpty()
                            _agendamentosConcluidosPorVinculo.value = consumidosAtuais + (
                                idVinculoConcluido to
                                        (consumidosAtuais[idVinculoConcluido].orEmpty() + idAgendamentoCiclo)
                                )
                            viewModelScope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        jornadaLocalProgressDao.marcarAgendamentoCicloConcluido(
                                            AgendamentoCicloConcluido(
                                                idDoadora = idDoadora,
                                                idJornada = idJornada,
                                                idVinculo = idVinculoConcluido,
                                                idAgendamento = idAgendamentoCiclo
                                            )
                                        )
                                    }
                                }.onFailure { erro ->
                                    Log.e(tag, "Não foi possível salvar o agendamento concluído localmente.", erro)
                                }
                                onSucesso()
                                recarregarJornada()
                            }
                        } else {
                            onErro("Não foi possível guardar o agendamento concluído deste ciclo.")
                        }
                    } else {
                        onSucesso()
                        recarregarJornada()
                    }
                },
                onErro = { erro ->
                    concluindoEtapa = false
                    Log.e(tag, erro)
                    onErro(erro)
                }
            )
            return
        }

        obterVinculoEtapa(
            idEtapa = idEtapa,

            onSucesso = { idVinculo ->
                if (idVinculo == null) {
                    concluindoEtapa = false

                    Log.w(tag, "Nenhum vínculo ativo encontrado.")

                    onErro("Não foi encontrado o vínculo ativo da etapa.")
                } else {
                    encerrarVinculoEtapa(
                        idVinculo = idVinculo,

                        onSucesso = {
                            concluindoEtapa = false

                            Log.i(tag, "Etapa concluída: $etapaId")

                            onSucesso()
                            recarregarJornada()
                        },

                        onErro = { erro ->
                            concluindoEtapa = false

                            Log.e(tag, erro)
                            onErro(erro)
                        }
                    )
                }
            },

            onErro = { erro ->
                concluindoEtapa = false

                Log.e(tag, erro)
                onErro(erro)
            }
        )
    }

    fun concluirEtapaSimples(etapaId: String) {
        val tag = "JORNADA_ETAPA_SIMPLES"

        val etapa = _etapas.value.orEmpty()
            .firstOrNull { it.id == etapaId }

        if (etapa == null) {
            Log.e(tag, "Etapa não encontrada.")
            return
        }

        val isEtapaSimples =
            etapa.id.startsWith("instituicao_") &&
                    etapa.status == JornadaStatus.ATUAL &&
                    etapa.isAgendavel == 0 &&
                    etapa.isSolicitaArquivo == 0 &&
                    etapa.isPrecisaAprovacao == 0 &&
                    etapa.isRepetivel == 0 &&
                    etapa.isObrigatorio == 1

        if (!isEtapaSimples) {
            Log.w(tag, "Etapa não elegível para conclusão simples.")
            return
        }

        concluirEtapaInstitucional(etapaId)
    }

    fun buscarDocumentosDoadora() {
        if (
            _cancelandoJornada.value == true ||
            _jornadaCancelada.value == true
        ) return

        val tag = "DOCUMENTOS_API"

        val consultaAnterior = consultaDocumentosAtual

        val novaConsulta = MaternaRetrofitFactory(applicationContext)
            .getDocumentoService()
            .buscarDocumentosDoadora()

        consultaDocumentosAtual = novaConsulta

        consultaAnterior?.cancel()

        _estadoDocumentos.value = DocumentoEstado.CARREGANDO
        _erroDocumentos.value = null

        Log.d(tag, "Buscando documentos da doadora...")

        novaConsulta.enqueue(object : Callback<DocumentosDoadoraResponse> {

                override fun onResponse(
                    call: Call<DocumentosDoadoraResponse>,
                    response: Response<DocumentosDoadoraResponse>
                ) {
                    if (call !== consultaDocumentosAtual || call.isCanceled) {
                        return
                    }

                    consultaDocumentosAtual = null

                    val retorno = response.body()
                    val erroApi = response.errorBody()?.string().orEmpty()

                    val semDocumentos =
                        response.code() == 404 &&
                                erroApi.contains(
                                    "\"status_code\"\\s*:\\s*404".toRegex()
                                ) &&
                                erroApi.contains("Não foram encontrados dados")

                    Log.d(tag, "HTTP: ${response.code()}")

                    if (semDocumentos) {
                        _documentosDoadora.value = emptyList()

                        associarDocumentosEtapas()

                        _erroDocumentos.value = null
                        _estadoDocumentos.value = DocumentoEstado.SUCESSO

                        Log.i(
                            tag,
                            "Nenhum documento encontrado. Envio liberado."
                        )

                        return
                    }

                    if (
                        response.isSuccessful &&
                        retorno?.status == true &&
                        retorno.response != null
                    ) {
                        val documentos = retorno.response.orEmpty()

                        _documentosDoadora.value = documentos

                        associarDocumentosEtapas()

                        _estadoDocumentos.value = DocumentoEstado.SUCESSO

                        Log.d(
                            tag,
                            "Documentos encontrados: ${documentos.size}"
                        )

                        documentos.forEach { documento ->
                            Log.d(
                                tag,
                                "ID: ${documento.idDocumento} | " +
                                        "Vínculo: ${documento.idJornadaDoacao} | " +
                                        "ID Status: ${documento.idStatusDocumento} | " +
                                        "Status: ${documento.status}"
                            )
                        }

                    } else {
                        _erroDocumentos.value =
                            "Não foi possível consultar os documentos."

                        _estadoDocumentos.value =
                            DocumentoEstado.ERRO

                        Log.e(
                            tag,
                            "Erro ao buscar documentos: HTTP ${response.code()}"
                        )
                    }
                }

                override fun onFailure(
                    call: Call<DocumentosDoadoraResponse>,
                    t: Throwable
                ) {
                    if (call !== consultaDocumentosAtual || call.isCanceled) {
                        return
                    }

                    consultaDocumentosAtual = null

                    _erroDocumentos.value = "Não foi possível conectar ao servidor."

                    _estadoDocumentos.value = DocumentoEstado.ERRO

                    Log.e(tag, "Falha ao buscar documentos", t)
                }
            })
    }

    private fun associarDocumentosEtapas() {
        val vinculos = _vinculosPorEtapa.value.orEmpty()
        val documentos = _documentosDoadora.value.orEmpty()

        val documentosPorEtapa = vinculos
            .mapNotNull { (etapaId, idVinculo) ->

                val documentoAtual = documentos
                    .filter { it.idJornadaDoacao == idVinculo }
                    .maxByOrNull { it.idDocumento }

                documentoAtual?.let {
                    etapaId to it
                }
            }
            .toMap()

        _documentosPorEtapa.value = documentosPorEtapa

        documentosPorEtapa.forEach { (etapaId, documento) ->
            Log.d(
                "DOCUMENTOS_API",
                "Etapa: $etapaId | Documento: ${documento.idDocumento} | Status: ${documento.status}"
            )
        }
    }

    private fun iniciarRegistroDocumento(etapaId: String) {
        _documentosEmRegistro.value = _documentosEmRegistro.value.orEmpty() + etapaId
        _errosRegistroDocumento.value = _errosRegistroDocumento.value.orEmpty() - etapaId
    }

    private fun finalizarRegistroDocumento(
        etapaId: String,
        erro: String? = null
    ) {
        _documentosEmRegistro.value = _documentosEmRegistro.value.orEmpty() - etapaId

        if (erro != null) {
            _errosRegistroDocumento.value = _errosRegistroDocumento.value.orEmpty() + (etapaId to erro)
            Log.e("DocumentoEnvio", erro)
        }
    }

    fun pularEtapaOpcional(etapaId: String) {
        val tag = "JORNADA_ETAPA_OPCIONAL"

        val etapa = _etapas.value.orEmpty()
            .firstOrNull { it.id == etapaId }

        if (
            etapa == null ||
            !etapa.id.startsWith("instituicao_") ||
            etapa.status != JornadaStatus.ATUAL ||
            etapa.isObrigatorio != 0 ||
            etapa.isRepetivel != 0 ||
            etapa.isAgendavel != 0
        ) {
            Log.w(tag, "Esta etapa não pode ser pulada.")
            return
        }

        Log.d(tag, "Pulando etapa: $etapaId")

        concluirEtapaInstitucional(etapaId)
    }

    fun cancelarJornada() {
        if (
            _cancelandoJornada.value == true ||
            _jornadaCancelada.value == true
        ) return

        val tag = "JORNADA_CANCELAMENTO"

        if (_cancelandoJornada.value == true) return

        _erroCancelamento.value = null

        if (
            _estado.value != JornadaEstado.COM_BANCO ||
            concluindoEtapa ||
            criandoVinculo ||
            _documentosEmRegistro.value.orEmpty().isNotEmpty() ||
            _estadoDocumentos.value == DocumentoEstado.CARREGANDO
        ) {
            _erroCancelamento.value =
                "Aguarde a operação atual ser concluída."
            return
        }

        val idDoadora = idDoadoraAtual

        if (idDoadora == null) {
            _erroCancelamento.value =
                "Não foi possível identificar a doadora."
            return
        }

        _cancelandoJornada.value = true

        Log.d(tag, "Buscando vínculo cancelável da jornada.")

        obterVinculoCancelavel(
            onSucesso = { idVinculo ->
                if (idVinculo == null) {
                    _cancelandoJornada.value = false
                    _erroCancelamento.value =
                        "Nenhum vínculo aberto encontrado nesta jornada."

                    Log.e(tag, "Nenhum vínculo cancelável encontrado.")
                } else {
                    solicitarCancelamentoJornada(
                        idVinculo = idVinculo,
                        idDoadora = idDoadora
                    )
                }
            },
            onErro = { erro ->
                _cancelandoJornada.value = false
                _erroCancelamento.value = erro
                Log.e(tag, erro)
            }
        )
    }

    private fun verificarCancelamentoNaApi(
        idDoadora: Int,
        idJornada: Int,
        onSucesso: () -> Unit,
        onErro: (String) -> Unit
    ) {
        val service = MaternaRetrofitFactory(applicationContext)
            .getVinculoEtapaDoadoraService()

        service.buscarVinculosDoadora()
            .enqueue(object : Callback<VinculoEtapaDoadoraResponse> {

                override fun onResponse(
                    call: Call<VinculoEtapaDoadoraResponse>,
                    response: Response<VinculoEtapaDoadoraResponse>
                ) {
                    if (response.code() == 404) {
                        Log.d(
                            "JORNADA_CANCELAMENTO",
                            "Nenhuma jornada ativa encontrada."
                        )
                        onSucesso()
                        return
                    }

                    val body = response.body()

                    if (!response.isSuccessful || body?.status != true) {
                        onErro(
                            "Não foi possível verificar o cancelamento " +
                                    "(HTTP ${response.code()})."
                        )
                        return
                    }

                    val jornadaAindaAtiva = body.response
                        ?.jornadas
                        .orEmpty()
                        .any { jornada ->
                            jornada.id == idJornada &&
                                    jornada.etapas.any { etapa ->
                                        etapa.vinculos.any { vinculo ->
                                            vinculo.encerrado == 0
                                        }
                                    }
                        }

                    if (jornadaAindaAtiva) {
                        onErro(
                            "A jornada ainda possui vínculos abertos."
                        )
                    } else {
                        onSucesso()
                    }
                }

                override fun onFailure(
                    call: Call<VinculoEtapaDoadoraResponse>,
                    t: Throwable
                ) {
                    Log.e(
                        "JORNADA_CANCELAMENTO",
                        "Erro ao verificar cancelamento",
                        t
                    )

                    onErro(
                        "Falha de conexão ao verificar o cancelamento."
                    )
                }
            })
    }

    private fun solicitarCancelamentoJornada(
        idVinculo: Int,
        idDoadora: Int
    ) {
        val tag = "JORNADA_CANCELAMENTO"
        val idJornadaEsperada = idJornadaAtual

        if (idJornadaEsperada == null) {
            _cancelandoJornada.value = false
            _erroCancelamento.value = "Não foi possível identificar a jornada."
            return
        }

        val request = CancelarJornadaRequest(
            idDoadora = idDoadora
        )

        Log.d(tag, "Iniciando cancelamento.")
        Log.d(tag, "Vínculo: $idVinculo")
        Log.d(tag, "Doadora: $idDoadora")
        Log.d(tag, "Jornada: $idJornadaEsperada")

        MaternaRetrofitFactory(applicationContext)
            .getVinculoEtapaDoadoraService()
            .cancelarJornada(idVinculo, request)
            .enqueue(object : Callback<CancelarJornadaResponse> {

                override fun onResponse(
                    call: Call<CancelarJornadaResponse>,
                    response: Response<CancelarJornadaResponse>
                ) {
                    Log.d(tag, "HTTP: ${response.code()}")
                    Log.d(tag, "URL: ${call.request().url}")

                    val body = response.body()

                    if (!response.isSuccessful || body == null) {
                        val erro = response.errorBody()?.string()

                        Log.e(tag, "Falha no cancelamento: $erro")

                        _cancelandoJornada.value = false
                        _erroCancelamento.value = "Não foi possível cancelar a jornada."

                        return
                    }

                    val dados = body.response

                    val respostaValida = body.status &&
                                body.statusCode == response.code() &&
                                dados != null &&
                                dados.idDoadora == idDoadora &&
                                dados.idJornada == idJornadaEsperada &&
                                dados.registrosEncerrados >= 0

                    if (!respostaValida) {
                        Log.e(tag, "Resposta inválida do cancelamento: $body")

                        _cancelandoJornada.value = false
                        _erroCancelamento.value = body.message ?: "O servidor não confirmou o cancelamento."

                        return
                    }

                    Log.i(tag, "Cancelamento confirmado. Registros encerrados: ${dados.registrosEncerrados}")

                    cancelamentoConfirmadoApi = true

                    verificarCancelamentoNaApi(
                        idDoadora = idDoadora,
                        idJornada = idJornadaEsperada,
                        onSucesso = {
                            Log.i(tag, "Cancelamento confirmado também pela consulta de vínculos.")
                            finalizarCancelamentoLocal()
                        },
                        onErro = { erro ->
                            Log.e(tag, erro)

                            _cancelandoJornada.value = false
                            _erroCancelamento.value = "$erro O cancelamento foi confirmado pelo servidor. Tente atualizar a verificação."
                        }
                    )
                }

                override fun onFailure(
                    call: Call<CancelarJornadaResponse>,
                    t: Throwable
                ) {
                    _cancelandoJornada.value = false
                    _erroCancelamento.value = "Falha de conexão ao cancelar a jornada."
                    Log.e(tag, "Falha na requisição de cancelamento.", t)
                }
            })
    }

    private fun finalizarCancelamentoLocal() {
        val tag = "JORNADA_CANCELAMENTO"

        val idDoadora = idDoadoraAtual
        val idJornada = idJornadaAtual

        if (idDoadora == null || idJornada == null) {
            _cancelandoJornada.value = false
            _erroCancelamento.value =
                "Não foi possível identificar o progresso local."

            Log.e(tag, "Identificadores incompletos.")
            return
        }

        viewModelScope.launch {
            try {
                val registrosExcluidos = withContext(Dispatchers.IO) {
                    val progressoExcluido = jornadaLocalProgressDao.limparProgresso(
                        idDoadora = idDoadora,
                        idJornada = idJornada
                    )
                    jornadaLocalProgressDao.limparAgendamentosCicloConcluidos(
                        idDoadora = idDoadora,
                        idJornada = idJornada
                    )
                    progressoExcluido
                }

                Log.i(
                    tag,
                    "Registros locais excluídos: $registrosExcluidos"
                )

                _jornadaCancelada.value = true

            } catch (e: Exception) {
                Log.e(tag, "Erro ao limpar progresso local.", e)

                _erroCancelamento.value =
                    "Jornada cancelada no servidor, mas não foi possível limpar o progresso local."
            } finally {
                _cancelandoJornada.value = false
            }
        }
    }

    fun confirmarCancelamentoJornada() {
        if (_jornadaCancelada.value != true) return
        if (_cancelandoJornada.value == true) return

        val tag = "JORNADA_CANCELAMENTO"

        val consulta = consultaDocumentosAtual
        consultaDocumentosAtual = null
        consulta?.cancel()

        // Identificadores da jornada
        idInstituicaoSelecionada = null
        idJornadaAtual = null
        idPrimeiraEtapaReal = null
        jornadaCarregada = null

        // Progresso
        etapasInstitucionaisConcluidas = emptySet()
        ciclosRestantesPorEtapa = emptyMap()
        _dataFinalizacao.value = null
        _etapas.value = emptyList()
        _progresso.value = 0
        _nomeInstituicao.value = ""
        _idColeta.value = null

        // Vínculos e documentos
        _vinculosPorEtapa.value = emptyMap()
        _agendamentosAceitosPorEtapa.value = emptyMap()
        _agendamentoIdsAceitosPorEtapa.value = emptyMap()
        _agendamentosConcluidosPorVinculo.value = emptyMap()
        _documentosEnviados.value = emptyMap()
        _documentosDoadora.value = emptyList()
        _documentosPorEtapa.value = emptyMap()
        _documentosEmRegistro.value = emptySet()
        _errosRegistroDocumento.value = emptyMap()
        _estadoDocumentos.value = DocumentoEstado.INICIAL
        _erroDocumentos.value = null

        // Controle de operações
        criandoVinculo = false
        concluindoEtapa = false
        cancelamentoConfirmadoApi = false

        // Estados da interface
        _mensagemErro.value = ""
        _erroCancelamento.value = null
        _cancelandoJornada.value = false
        _jornadaCancelada.value = false
        _estado.value = JornadaEstado.SEM_BANCO

        Log.i(tag, "Estados locais da jornada limpos.")
    }

    override fun onCleared() {
        val consulta = consultaDocumentosAtual
        consultaDocumentosAtual = null
        consulta?.cancel()

        super.onCleared()
    }
}
