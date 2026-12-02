package com.techbridge.materna.screens.others

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techbridge.materna.R
import com.techbridge.materna.components.OrientacaoCard
import com.techbridge.materna.data.local.JornadaLocalProgress
import com.techbridge.materna.data.local.JornadaLocalProgressDao
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

data class Orientacao(
    val id: String,
    val titulo: String,
    val descricao: String,
    val conteudo: String,
)

private val orientacoes =
    listOf(
        Orientacao(
            "antes_coleta",
            "Antes da coleta",
            "Preparando o ambiente e a si mesma",
            "Escolha um local limpo e tranquilo. Separe os materiais " +
                "necessários e organize tudo antes de iniciar a coleta.",
        ),
        Orientacao(
            "higiene",
            "Higiene",
            "Cuidados essenciais de limpeza",
            "Lave bem as mãos e os antebraços com água e sabão. " +
                "Utilize recipientes adequados e higienizados.",
        ),
        Orientacao(
            "cuidados",
            "Cuidados",
            "Cuidados durante a ordenha",
            "Realize a retirada do leite com cuidado, evitando " +
                "contato das mãos com a parte interna do recipiente.",
        ),
        Orientacao(
            "armazenamento",
            "Armazenamento",
            "Conservação correta do leite",
            "Armazene o leite em recipiente apropriado, " +
                "identificado e mantido congelado conforme " +
                "as orientações do banco de leite.",
        ),
        Orientacao(
            "transporte",
            "Transporte",
            "Levando até o banco de leite",
            "Mantenha o leite congelado durante o transporte, " +
                "utilizando recipiente térmico adequado.",
        ),
        Orientacao(
            "entrega",
            "Entrega",
            "Finalizando a doação",
            "Combine a entrega com o banco de leite e siga " +
                "as orientações da equipe responsável.",
        ),
    )

@Composable
fun OrientacoesScreen(
    idDoadora: Int?,
    idJornada: Int?,
    progressoDao: JornadaLocalProgressDao,
    onVoltar: () -> Unit,
    onConcluir: () -> Unit,
    modoLeituraLivre: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()

    val podeSalvar = !modoLeituraLivre && idDoadora != null && idDoadora > 0 && idJornada != null && idJornada > 0

    // Estado local apenas para o modo leitura livre (quando não salva no Room)
    val visualizadosLivre = remember { mutableStateMapOf<String, Boolean>() }

    val progresso by
    remember(idDoadora, idJornada, podeSalvar) {
        if (podeSalvar) {
            progressoDao.observarProgresso(
                idDoadora = requireNotNull(idDoadora),
                idJornada = requireNotNull(idJornada),
            )
        } else {
            flowOf(emptyList())
        }
    }
        .collectAsState(initial = emptyList())

    val topicosVisualizados = if (modoLeituraLivre) {
        visualizadosLivre.filterValues { it }.keys
    } else {
        progresso
            .filter { it.concluida && it.idEtapa.startsWith("orientacoes_") }
            .map { it.idEtapa.removePrefix("orientacoes_") }
            .toSet()
    }

    val todosVisualizados = orientacoes.all {
        it.id in topicosVisualizados
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(colorResource(R.color.background_cream))
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "‹  Voltar",
            modifier = Modifier.clickable {
                Log.d("OrientacoesUI", "Voltando da tela de orientações (modoLeituraLivre=$modoLeituraLivre)")
                onVoltar()
            },
            color = colorResource(R.color.main_text_color),
        )

        Text(
            text = "Orientações",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = colorResource(R.color.main_text_color),
        )

        if (!modoLeituraLivre) {
            Text(
                text = "Etapa 2",
                fontSize = 13.sp,
                color = colorResource(R.color.secundary_gray),
            )
        }

        Spacer(modifier = Modifier.padding(8.dp))

        Text(
            text =
                "Toque em cada tema para ler as orientações " +
                        "completas sobre a coleta e a doação do leite humano.",
            fontSize = 14.sp,
            color = colorResource(R.color.main_text_color),
        )

        orientacoes.forEach { orientacao ->
            OrientacaoCard(
                orientacao = orientacao,
                visualizado = orientacao.id in topicosVisualizados,
                onVisualizar = {
                    if (modoLeituraLivre) {
                        Log.d("OrientacoesUI", "Tópico visualizado em modo leitura livre: ${orientacao.id}")
                        visualizadosLivre[orientacao.id] = true
                    } else if (podeSalvar) {
                        Log.d("OrientacoesUI", "Salvando leitura do tópico ${orientacao.id} na jornada $idJornada")
                        scope.launch {
                            progressoDao.salvarConclusao(
                                JornadaLocalProgress(
                                    idDoadora = requireNotNull(idDoadora),
                                    idJornada = requireNotNull(idJornada),
                                    idEtapa = "orientacoes_${orientacao.id}",
                                ),
                            )
                        }
                    }
                },
            )
        }

        if (!modoLeituraLivre) {
            Button(
                onClick = {
                    if (podeSalvar && todosVisualizados) {
                        Log.i("OrientacoesUI", "Concluindo etapa de orientações da jornada $idJornada")
                        scope.launch {
                            progressoDao.salvarConclusao(
                                JornadaLocalProgress(
                                    idDoadora = requireNotNull(idDoadora),
                                    idJornada = requireNotNull(idJornada),
                                    idEtapa = "orientacoes",
                                ),
                            )

                            onConcluir()
                        }
                    }
                },
                enabled = todosVisualizados,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.main_pink),
                    ),
            ) {
                Text(
                    text = "Concluir orientações",
                    color = colorResource(R.color.white),
                )
            }
        }
    }
}