package com.techbridge.materna.screens.agendamento

import android.content.Context
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.techbridge.materna.models.requests.AgendamentoRequest
import com.techbridge.materna.models.requests.CancelarAgendamentoRequest
import com.techbridge.materna.models.responses.AgendamentoDoadoraItem
import com.techbridge.materna.models.responses.AgendamentoResponse
import com.techbridge.materna.models.responses.AgendamentosDoadoraResponse
import com.techbridge.materna.models.responses.CancelarAgendamentoResponse
import com.techbridge.materna.models.responses.HorarioAgenda
import com.techbridge.materna.models.responses.HorariosAgendaResponse
import com.techbridge.materna.services.materna.MaternaRetrofitFactory
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class AgendamentoScreenViewModel : ViewModel() {
    private val _tipoAtendimento = MutableLiveData<String>()
    val tipoAtendimento: LiveData<String> = _tipoAtendimento

    private val _tiposPermitidos = MutableLiveData<List<String>>(emptyList())
    val tiposPermitidos: LiveData<List<String>> = _tiposPermitidos

    private val _dataSelecionada = MutableLiveData<String?>()
    val dataSelecionada: LiveData<String?> = _dataSelecionada

    private val _horarioSelecionado = MutableLiveData<Int?>()
    val horarioSelecionado: LiveData<Int?> = _horarioSelecionado

    private val _isFormularioValido = MutableLiveData(false)
    val isFormularioValido: LiveData<Boolean> = _isFormularioValido

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _mensagemErro = MutableLiveData<String?>()
    val mensagemErro: LiveData<String?> = _mensagemErro

    private val _horarios = MutableLiveData<List<HorarioAgenda>>(emptyList())
    val horarios: LiveData<List<HorarioAgenda>> = _horarios

    private val _agendamentoExistente = MutableLiveData<HorarioAgenda?>(null)
    val agendamentoExistente: LiveData<HorarioAgenda?> = _agendamentoExistente

    private val _agendamentosDoadora = MutableLiveData<List<AgendamentoDoadoraItem>>(emptyList())
    val agendamentosDoadora: LiveData<List<AgendamentoDoadoraItem>> = _agendamentosDoadora

    private val _isBuscandoHorarios = MutableLiveData(false)
    val isBuscandoHorarios: LiveData<Boolean> = _isBuscandoHorarios

    private val _isCancelandoAgendamento = MutableLiveData(false)
    val isCancelandoAgendamento: LiveData<Boolean> = _isCancelandoAgendamento

    private val _erroCancelamento = MutableLiveData<String?>(null)
    val erroCancelamento: LiveData<String?> = _erroCancelamento

    private var consultaHorariosAtual: Call<HorariosAgendaResponse>? = null
    private var consultaAgendamentosAtual: Call<AgendamentosDoadoraResponse>? = null
    private var consultaHorariosConcluida = false
    private var requisicaoAgendamentoAtual: Call<AgendamentoResponse>? = null
    private var requisicaoCancelamentoAtual: Call<CancelarAgendamentoResponse>? = null

    private fun isHorarioLivre(item: HorarioAgenda): Boolean {
        return item.disponivel == 1 &&
                item.isProximo == 1 &&
                (item.idAgendamento == null || item.idStatus in listOf(3, 4))
    }

    private fun extrairDataIso(dataBruta: String): String? {
        return runCatching {
            if (dataBruta.contains("T")) {
                Instant.parse(dataBruta)
                    .atZone(ZoneId.of("America/Sao_Paulo"))
                    .toLocalDate()
                    .toString()
            } else {
                LocalDate.parse(dataBruta.take(10)).toString()
            }
        }.getOrNull()
    }

    fun configurarTipoColeta(idColeta: Int) {
        val tipos = when (idColeta) {
            1 -> listOf("domiciliar")
            2 -> listOf("presencial")
            3 -> listOf("presencial", "domiciliar")
            else -> emptyList()
        }

        if (_tiposPermitidos.value == tipos) return

        _tiposPermitidos.value = tipos
        _tipoAtendimento.value = tipos.singleOrNull().orEmpty()
        _dataSelecionada.value = null
        _horarioSelecionado.value = null
        validarFormulario()
    }

    fun onTipoAtendimentoChanged(tipo: String) {
        if (tipo !in _tiposPermitidos.value.orEmpty()) return
        if (_tipoAtendimento.value == tipo) return

        _tipoAtendimento.value = tipo
        _dataSelecionada.value = null
        _horarioSelecionado.value = null
        validarFormulario()
    }

    fun onDataChanged(data: String) {
        if (_dataSelecionada.value == data) return
        _dataSelecionada.value = data
        _horarioSelecionado.value = null
        validarFormulario()
    }

    fun onHorarioChanged(idHorario: Int) {
        if (!consultaHorariosConcluida ||
            _isBuscandoHorarios.value == true ||
            _isLoading.value == true ||
            _agendamentoExistente.value != null ||
            _mensagemErro.value != null ||
            _dataSelecionada.value.isNullOrBlank()
        ) return

        val horarioValido = _horarios.value.orEmpty().any {
            it.idHorario == idHorario && isHorarioLivre(it)
        }

        if (!horarioValido) return

        _horarioSelecionado.value = idHorario
        validarFormulario()
    }

    private fun validarFormulario() {
        val idHorario = _horarioSelecionado.value
        val horarioValido = _horarios.value.orEmpty().any {
            it.idHorario == idHorario && isHorarioLivre(it)
        }

        _isFormularioValido.value =
            consultaHorariosConcluida &&
                    _isBuscandoHorarios.value != true &&
                    _isLoading.value != true &&
                    _mensagemErro.value == null &&
                    _agendamentoExistente.value == null &&
                    _tipoAtendimento.value in _tiposPermitidos.value.orEmpty() &&
                    !_dataSelecionada.value.isNullOrBlank() &&
                    horarioValido &&
                    _isCancelandoAgendamento.value != true
    }

    fun testarBuscaHorarios(
        idInstituicao: Int,
        idJornada: Int,
        idEtapa: Int,
        idDoadora: Int,
        idJornadaDoacao: Int,
        context: Context,
        preservarAgendamento: Boolean = false,
        agendamentosConcluidos: Set<Int> = emptySet(),
    ) {
        val tag = "AGENDAMENTO_API"
        val appContext = context.applicationContext

        consultaHorariosAtual?.cancel()
        consultaAgendamentosAtual?.cancel()
        consultaHorariosConcluida = false

        _isBuscandoHorarios.value = true
        _mensagemErro.value = null
        _horarios.value = emptyList()
        _dataSelecionada.value = null
        _horarioSelecionado.value = null
        if (!preservarAgendamento) {
            _agendamentoExistente.value = null
        }
        validarFormulario()

        val retrofit = MaternaRetrofitFactory(appContext)

        // 1. Consulta oficial dos agendamentos da doadora
        val reqAgendamentos = retrofit
            .getAgendamentoService()
            .listarAgendamentosDoadora()
        consultaAgendamentosAtual = reqAgendamentos

        reqAgendamentos.enqueue(object : Callback<AgendamentosDoadoraResponse> {
            override fun onResponse(
                call: Call<AgendamentosDoadoraResponse>,
                response: Response<AgendamentosDoadoraResponse>
            ) {
                if (call.isCanceled || consultaAgendamentosAtual != call) return
                consultaAgendamentosAtual = null

                val listaAgendamentos = when {
                    response.isSuccessful && response.body()?.status == true ->
                        response.body()?.response?.agendamento.orEmpty()
                    response.code() == 404 -> emptyList()
                    else -> {
                        consultaHorariosConcluida = false
                        _isBuscandoHorarios.value = false
                        _mensagemErro.value = response.body()?.message
                            ?: "Não foi possível consultar seus agendamentos (HTTP ${response.code()})."
                        validarFormulario()
                        return
                    }
                }
                _agendamentosDoadora.value = listaAgendamentos

                // 2. Consulta dos horários livres da instituição (id_doadora = "null")
                consultarHorariosLivres(
                    retrofit = retrofit,
                    idInstituicao = idInstituicao,
                    idJornada = idJornada,
                    idEtapa = idEtapa,
                    idDoadora = idDoadora,
                    idJornadaDoacao = idJornadaDoacao,
                    agendamentosDoadora = listaAgendamentos,
                    preservarAgendamento = preservarAgendamento,
                    agendamentosConcluidos = agendamentosConcluidos,
                    tag = tag
                )
            }

            override fun onFailure(call: Call<AgendamentosDoadoraResponse>, t: Throwable) {
                if (call.isCanceled || consultaAgendamentosAtual != call) return
                consultaAgendamentosAtual = null
                consultaHorariosConcluida = false
                _isBuscandoHorarios.value = false
                _mensagemErro.value = "Falha de conexão ao consultar seus agendamentos."
                validarFormulario()
            }
        })
    }

    private fun consultarHorariosLivres(
        retrofit: MaternaRetrofitFactory,
        idInstituicao: Int,
        idJornada: Int,
        idEtapa: Int,
        idDoadora: Int,
        idJornadaDoacao: Int,
        agendamentosDoadora: List<AgendamentoDoadoraItem>,
        preservarAgendamento: Boolean,
        agendamentosConcluidos: Set<Int>,
        tag: String
    ) {
        val requisicao = retrofit
            .getHorarioService()
            .buscarHorariosDisponiveis(
                idInstituicao = idInstituicao,
                isProximo = true,
                idDoadora = "null"
            )

        consultaHorariosAtual = requisicao

        requisicao.enqueue(object : Callback<HorariosAgendaResponse> {
            override fun onResponse(
                call: Call<HorariosAgendaResponse>,
                response: Response<HorariosAgendaResponse>
            ) {
                if (call.isCanceled || consultaHorariosAtual != call) return
                consultaHorariosAtual = null
                _isBuscandoHorarios.value = false

                val body = response.body()

                // Verifica agendamento ativo retornado por GET /agendamento/doadora/{id}
                val agendamentoOficial = agendamentosDoadora.firstOrNull { item ->
                    item.idInstituicao == idInstituicao &&
                            item.idVinculo == idJornadaDoacao &&
                            item.idAgendamento !in agendamentosConcluidos &&
                            item.statusAgendamento.lowercase() in setOf("pendente", "aceito")
                }

                if (agendamentoOficial != null) {
                    val idStatusMapeado = if (agendamentoOficial.statusAgendamento.equals("Aceito", ignoreCase = true)) 2 else 1
                    _agendamentoExistente.value = HorarioAgenda(
                        idHorario = 0,
                        data = agendamentoOficial.dataAgendamento,
                        hora = agendamentoOficial.horario,
                        disponivel = 0,
                        idStatus = idStatusMapeado,
                        status = agendamentoOficial.statusAgendamento,
                        idEtapa = idEtapa,
                        etapa = agendamentoOficial.tipoAtendimento,
                        idJornada = idJornada,
                        idAgendamento = agendamentoOficial.idAgendamento,
                        idJornadaDoacao = idJornadaDoacao,
                        encerrado = 0,
                        idDoadora = idDoadora,
                        isProximo = 1
                    )
                } else if (!preservarAgendamento) {
                    _agendamentoExistente.value = null
                }

                if (response.isSuccessful && body?.status == true) {
                    val horariosRecebidos = body.response?.horario.orEmpty()
                    val horariosDisponiveis = horariosRecebidos
                        .filter {
                            isHorarioLivre(it) &&
                                    it.idJornada == idJornada &&
                                    it.idEtapa == idEtapa
                        }
                        .sortedWith(compareBy<HorarioAgenda> { it.data }.thenBy { it.hora })

                    _horarios.value = horariosDisponiveis
                    consultaHorariosConcluida = true
                    validarFormulario()
                } else if (response.code() == 404) {
                    // 404 da API significa apenas ausência de horários cadastrados para os filtros
                    _horarios.value = emptyList()
                    consultaHorariosConcluida = true
                    validarFormulario()
                    Log.i(tag, "Nenhum horário disponível encontrado (HTTP 404).")
                } else {
                    _mensagemErro.value = body?.message ?: "Não foi possível buscar os horários."
                    validarFormulario()
                }
            }

            override fun onFailure(call: Call<HorariosAgendaResponse>, t: Throwable) {
                if (call.isCanceled || consultaHorariosAtual != call) return
                consultaHorariosAtual = null
                _isBuscandoHorarios.value = false
                _mensagemErro.value = "Falha na comunicação com o servidor."
                validarFormulario()
            }
        })
    }

    fun criarAgendamento(
        idInstituicao: Int,
        idJornada: Int,
        idEtapa: Int,
        idDoadora: Int,
        idJornadaDoacao: Int,
        context: Context,
        agendamentosConcluidos: Set<Int> = emptySet(),
    ) {
        validarFormulario()
        if (_isFormularioValido.value != true || requisicaoAgendamentoAtual != null) return

        val horario = _horarios.value.orEmpty().firstOrNull {
            it.idHorario == _horarioSelecionado.value &&
                    it.idJornada == idJornada &&
                    it.idEtapa == idEtapa &&
                    isHorarioLivre(it)
        } ?: return

        val dataHorario = extrairDataIso(horario.data)
        if (dataHorario == null || dataHorario != _dataSelecionada.value) return

        val request = AgendamentoRequest(
            idCadastroHorario = horario.idHorario,
            idJornadaDoacao = idJornadaDoacao,
            idStatusAgendamento = 1
        )

        _isLoading.value = true
        _mensagemErro.value = null
        validarFormulario()

        val requisicao = MaternaRetrofitFactory(context.applicationContext)
            .getAgendamentoService()
            .criarAgendamento(request)

        requisicaoAgendamentoAtual = requisicao

        requisicao.enqueue(object : Callback<AgendamentoResponse> {
            override fun onResponse(
                call: Call<AgendamentoResponse>,
                response: Response<AgendamentoResponse>
            ) {
                if (call.isCanceled || requisicaoAgendamentoAtual != call) return
                requisicaoAgendamentoAtual = null
                consultaHorariosConcluida = false

                val body = response.body()
                val agendamentoCriado = body?.response

                val retornoValido = response.isSuccessful &&
                        body?.status == true &&
                        body.statusCode == response.code() &&
                        agendamentoCriado != null &&
                        agendamentoCriado.id > 0 &&
                        agendamentoCriado.idCadastroHorario == horario.idHorario &&
                        agendamentoCriado.idJornadaDoacao == idJornadaDoacao &&
                        agendamentoCriado.idStatusAgendamento == 1

                if (retornoValido && agendamentoCriado != null) {
                    _agendamentoExistente.value = horario.copy(
                        idAgendamento = agendamentoCriado.id,
                        idJornadaDoacao = idJornadaDoacao,
                        idDoadora = idDoadora,
                        idStatus = 1,
                        status = "Pendente",
                        encerrado = 0
                    )
                    _horarios.value = emptyList()
                    _dataSelecionada.value = null
                    _horarioSelecionado.value = null
                    _isLoading.value = false
                    validarFormulario()

                    testarBuscaHorarios(
                        idInstituicao = idInstituicao,
                        idJornada = idJornada,
                        idEtapa = idEtapa,
                        idDoadora = idDoadora,
                        idJornadaDoacao = idJornadaDoacao,
                        context = context.applicationContext,
                        preservarAgendamento = true,
                        agendamentosConcluidos = agendamentosConcluidos
                    )
                } else {
                    _isLoading.value = false
                    _mensagemErro.value = body?.message
                        ?.takeIf { it.isNotBlank() }
                        ?: extrairMensagemErro(response.errorBody()?.string())
                        ?: "Não foi possível confirmar o agendamento. HTTP ${response.code()}."
                    validarFormulario()
                }
            }

            override fun onFailure(call: Call<AgendamentoResponse>, t: Throwable) {
                if (call.isCanceled || requisicaoAgendamentoAtual != call) return
                requisicaoAgendamentoAtual = null
                consultaHorariosConcluida = false
                _isLoading.value = false
                _mensagemErro.value = "Falha de comunicação ao solicitar agendamento."
                validarFormulario()
            }
        })
    }

    private fun extrairMensagemErro(corpo: String?): String? {
        if (corpo.isNullOrBlank()) return null

        return try {
            val json = JSONObject(corpo)
            val mensagem = json.optString("message").takeIf { it.isNotBlank() }
            val campo = json.optString("field").takeIf { it.isNotBlank() }
            listOfNotNull(mensagem, campo).joinToString(" ").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            corpo.trim().takeIf { it.isNotBlank() }
        }
    }

    fun cancelarAgendamento(
        idInstituicao: Int,
        idJornada: Int,
        idEtapa: Int,
        idDoadora: Int,
        idJornadaDoacao: Int,
        context: Context,
        agendamentosConcluidos: Set<Int> = emptySet(),
    ) {
        if (!consultaHorariosConcluida ||
            _isCancelandoAgendamento.value == true ||
            _isLoading.value == true ||
            _isBuscandoHorarios.value == true ||
            requisicaoCancelamentoAtual != null
        ) return

        val agendamento = _agendamentoExistente.value ?: return
        val idAgendamento = agendamento.idAgendamento ?: return

        if (idAgendamento <= 0 || agendamento.idStatus !in listOf(1, 2)) {
            _erroCancelamento.value = "Agendamento inválido para cancelamento."
            return
        }

        _isCancelandoAgendamento.value = true
        _erroCancelamento.value = null
        consultaHorariosConcluida = false
        validarFormulario()

        val request = CancelarAgendamentoRequest(
            idDoadora = idDoadora,
            idStatusAgendamento = 4
        )

        val requisicao = MaternaRetrofitFactory(context.applicationContext)
            .getAgendamentoService()
            .cancelarAgendamento(idAgendamento = idAgendamento, request = request)

        requisicaoCancelamentoAtual = requisicao

        requisicao.enqueue(object : Callback<CancelarAgendamentoResponse> {
            override fun onResponse(
                call: Call<CancelarAgendamentoResponse>,
                response: Response<CancelarAgendamentoResponse>
            ) {
                if (call.isCanceled || requisicaoCancelamentoAtual != call) return
                requisicaoCancelamentoAtual = null

                val body = response.body()
                val cancelamento = body?.response
                val retornoValido = response.isSuccessful &&
                        body?.status == true &&
                        body.statusCode == response.code() &&
                        cancelamento?.id == idAgendamento &&
                        cancelamento.idStatusAgendamento == 4 &&
                        cancelamento.idDoadora == idDoadora

                if (retornoValido) {
                    _agendamentoExistente.value = null
                    _horarios.value = emptyList()
                    _dataSelecionada.value = null
                    _horarioSelecionado.value = null
                    _isCancelandoAgendamento.value = false
                    validarFormulario()

                    testarBuscaHorarios(
                        idInstituicao = idInstituicao,
                        idJornada = idJornada,
                        idEtapa = idEtapa,
                        idDoadora = idDoadora,
                        idJornadaDoacao = idJornadaDoacao,
                        context = context.applicationContext,
                        agendamentosConcluidos = agendamentosConcluidos
                    )
                } else {
                    _isCancelandoAgendamento.value = false
                    _erroCancelamento.value = body?.message
                        ?: "O servidor não confirmou o cancelamento do agendamento."
                    validarFormulario()
                }
            }

            override fun onFailure(call: Call<CancelarAgendamentoResponse>, t: Throwable) {
                if (call.isCanceled || requisicaoCancelamentoAtual != call) return
                requisicaoCancelamentoAtual = null
                _isCancelandoAgendamento.value = false
                _erroCancelamento.value = "Falha na comunicação ao cancelar o agendamento."
                validarFormulario()
            }
        })
    }

    override fun onCleared() {
        consultaHorariosAtual?.cancel()
        consultaAgendamentosAtual?.cancel()
        requisicaoAgendamentoAtual?.cancel()
        requisicaoCancelamentoAtual?.cancel()
        super.onCleared()
    }
}
