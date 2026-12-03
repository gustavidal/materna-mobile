package com.techbridge.materna.components

import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techbridge.materna.R
import com.techbridge.materna.models.domain.JornadaEtapa
import com.techbridge.materna.models.domain.JornadaStatus
import com.techbridge.materna.models.responses.DocumentoDoadoraResponse
import com.techbridge.materna.screens.jornada.DocumentoEstado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URL

@Composable
fun JornadaStepCard(
    etapa: JornadaEtapa,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onDocumentoEnviado: (etapaId: String, url: String) -> Unit = { _, _ -> },
    onEtapaConcluida: (etapaId: String) -> Unit = {},
    onPularEtapa: (etapaId: String) -> Unit = {},
    documentoAtual: DocumentoDoadoraResponse? = null,
    estadoDocumentos: DocumentoEstado = DocumentoEstado.INICIAL,
    registrandoDocumento: Boolean = false,
    erroDocumentos: String? = null,
    erroRegistroDocumento: String? = null,
    continuandoEtapaDocumento: Boolean = false,
    erroContinuarEtapaDocumento: String? = null,
    onContinuarEtapaDocumento: (etapaId: String) -> Unit = {},
    onAbrirSeletorDocumento: () -> Unit = {},
    agendamentoAceito: Boolean = false,
    continuandoEtapaAgendamento: Boolean = false,
    erroContinuarEtapaAgendamento: String? = null,
    onContinuarEtapaAgendamento: (etapaId: String) -> Unit = {},
    onTentarNovamenteDocumentos: () -> Unit = {}
) {
    val atual = etapa.status == JornadaStatus.ATUAL
    val bloqueada = etapa.status == JornadaStatus.BLOQUEADA
    val agendavel = atual &&
            etapa.id.startsWith("instituicao_") &&
            etapa.isAgendavel == 1

    val context = LocalContext.current
    val documentoInstituicao = etapa.documento?.trim()
    val scope = rememberCoroutineScope()
    var urlDocumentoParaBaixar by remember(etapa.id) {
        mutableStateOf<String?>(null)
    }

    val launcherBaixarDocumento = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destino ->
        val url = urlDocumentoParaBaixar
        urlDocumentoParaBaixar = null

        if (destino != null && url != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(destino)
                            ?: throw IOException("Não foi possível criar o arquivo.")

                        URL(url).openStream().use { input ->
                            output.use { input.copyTo(it) }
                        }
                    }

                    Toast.makeText(
                        context,
                        "Documento baixado.",
                        Toast.LENGTH_SHORT
                    ).show()
                } catch (e: Exception) {
                    Log.e("JornadaDocumento", "Erro ao baixar o documento.", e)
                    Toast.makeText(
                        context,
                        "Não foi possível baixar o documento.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    LaunchedEffect(
        etapa.id,
        etapa.titulo,
        etapa.status,
        etapa.isAgendavel
    ) {
        Log.d(
            "JORNADA_AGENDAMENTO",
            "ID: ${etapa.id} | " +
                    "Título: ${etapa.titulo} | " +
                    "Status: ${etapa.status} | " +
                    "Agendável: ${etapa.isAgendavel}"
        )
    }

    var expandido by remember(etapa.id) {
        mutableStateOf(false)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(
                when {
                    atual -> Modifier.border(
                        width = 1.5.dp,
                        color = colorResource(R.color.main_pink),
                        shape = RoundedCornerShape(16.dp)
                    )
                    else -> Modifier
                }
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                bloqueada -> colorResource(R.color.disabled)
                else -> colorResource(R.color.white)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (atual && etapa.id.startsWith("instituicao_")) {
                            Modifier.clickable {
                                expandido = !expandido
                            }
                        } else if (atual) {
                            Modifier.clickable {
                                onClick()
                            }
                        } else {
                            Modifier
                        }
                    ),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (agendavel) {
                    Text(
                        text = "AGENDAMENTO DISPONÍVEL",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorResource(R.color.main_pink),
                        letterSpacing = 1.sp
                    )

                    Text(
                        text = "Escolha um horário",
                        fontSize = 12.sp,
                        color = colorResource(R.color.secundary_gray)
                    )
                } else if (atual) {
                    Text(
                        text = "AÇÃO NECESSÁRIA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorResource(R.color.main_pink),
                        letterSpacing = 1.sp
                    )
                }

                Text(
                    text = etapa.titulo,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (bloqueada) {
                        colorResource(R.color.secundary_gray)
                    } else {
                        colorResource(R.color.main_text_color)
                    }
                )

                if (
                    atual &&
                    etapa.isRepetivel == 1 &&
                    etapa.ciclosRestantes != null
                ) {
                    Text(
                        text = if (etapa.ciclosRestantes > 0) {
                            "${etapa.ciclosRestantes} ciclos restantes"
                        } else {
                            "Nenhum ciclo restante"
                        },
                        modifier = Modifier
                            .background(
                                color = colorResource(R.color.pink_beige),
                                shape = RoundedCornerShape(50)
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colorResource(R.color.main_pink)
                    )
                }

                if (!atual || !etapa.id.startsWith("instituicao_")) {
                    Text(
                        text = etapa.descricao,
                        fontSize = 13.sp,
                        color = colorResource(R.color.secundary_gray),
                        lineHeight = 19.sp
                    )
                } else {
                    AnimatedVisibility(visible = expandido) {
                        Text(
                            text = etapa.descricao,
                            fontSize = 13.sp,
                            color = colorResource(R.color.secundary_gray),
                            lineHeight = 19.sp
                        )
                    }
                }
            }

            if (
                atual &&
                etapa.id.startsWith("instituicao_") &&
                !documentoInstituicao.isNullOrBlank()
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = colorResource(R.color.pink_beige)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Documento da instituição",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colorResource(R.color.main_text_color)
                        )

                        Text(
                            text = "Disponível para consulta",
                            fontSize = 12.sp,
                            color = colorResource(R.color.secundary_gray)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    try {
                                        val uri = Uri.parse(documentoInstituicao)

                                        if (uri.scheme !in listOf("https", "http") ||
                                            uri.host.isNullOrBlank()
                                        ) {
                                            Toast.makeText(
                                                context,
                                                "Documento indisponível.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } else {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, uri)
                                            )
                                        }
                                    } catch (e: Exception) {
                                        Log.e(
                                            "JornadaDocumento",
                                            "Erro ao abrir o documento.",
                                            e
                                        )
                                        Toast.makeText(
                                            context,
                                            "Não foi possível abrir o documento.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorResource(R.color.main_pink),
                                    contentColor = colorResource(R.color.white)
                                )
                            ) {
                                Text(
                                    text = "Abrir",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Button(
                                onClick = {
                                    val uri = Uri.parse(documentoInstituicao)
                                    val nomeArquivo = uri.lastPathSegment
                                        ?.substringAfterLast('/')
                                        ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
                                        ?.takeIf { it.isNotBlank() }
                                        ?: "documento-${etapa.id}.pdf"

                                    if (uri.scheme !in listOf("https", "http") ||
                                        uri.host.isNullOrBlank()
                                    ) {
                                        Toast.makeText(
                                            context,
                                            "Documento indisponível.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        urlDocumentoParaBaixar = documentoInstituicao
                                        launcherBaixarDocumento.launch(nomeArquivo)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorResource(R.color.white),
                                    contentColor = colorResource(R.color.main_pink)
                                )
                            ) {
                                Text(
                                    text = "Baixar",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (agendavel && !agendamentoAceito) {
                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.main_pink),
                        contentColor = colorResource(R.color.white)
                    )
                ) {
                    Text(
                        text = "Agendar atendimento",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (agendavel && agendamentoAceito) {
                Spacer(modifier = Modifier.height(8.dp))

                erroContinuarEtapaAgendamento?.let { erro ->
                    Text(
                        text = erro,
                        fontSize = 12.sp,
                        color = colorResource(R.color.error_red)
                    )
                }

                Button(
                    onClick = {
                        onContinuarEtapaAgendamento(etapa.id)
                    },
                    enabled = !continuandoEtapaAgendamento,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.main_pink),
                        contentColor = colorResource(R.color.white)
                    )
                ) {
                    Text(
                        text = if (continuandoEtapaAgendamento) "Continuando..." else "Continuar",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Área fixa: independente da descrição
            if (
                atual &&
                etapa.id.startsWith("instituicao_") &&
                etapa.isSolicitaArquivo == 1
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                DocumentoEtapa(
                    documentoAtual = documentoAtual,
                    estadoDocumentos = estadoDocumentos,
                    registrandoDocumento = registrandoDocumento,
                    erroDocumentos = erroDocumentos,
                    erroRegistroDocumento = erroRegistroDocumento,
                    continuandoEtapa = continuandoEtapaDocumento,
                    erroContinuarEtapa = erroContinuarEtapaDocumento,
                    onContinuarEtapa = {
                        onContinuarEtapaDocumento(etapa.id)
                    },
                    onAbrirSeletorDocumento = onAbrirSeletorDocumento,
                    onTentarNovamenteDocumentos = onTentarNovamenteDocumentos,
                    onEnviarDocumento = { url ->
                        onDocumentoEnviado(etapa.id, url)
                    }
                )
            }

            // Etapa opcional
            if (
                atual &&
                etapa.id.startsWith("instituicao_") &&
                etapa.isObrigatorio == 0 &&
                etapa.isRepetivel == 0
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        onPularEtapa(etapa.id)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .border(
                            width = 1.dp,
                            color = colorResource(R.color.main_pink),
                            shape = RoundedCornerShape(12.dp)
                        ),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.white),
                        contentColor = colorResource(R.color.main_pink)
                    )
                ) {
                    Text(
                        text = "Pular etapa",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Etapa simples
            if (
                atual &&
                etapa.id.startsWith("instituicao_") &&
                etapa.isAgendavel == 0 &&
                etapa.isSolicitaArquivo == 0 &&
                etapa.isPrecisaAprovacao == 0 &&
                etapa.isRepetivel == 0 &&
                etapa.isObrigatorio == 1
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        onEtapaConcluida(etapa.id)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.main_pink),
                        contentColor = colorResource(R.color.white)
                    )
                ) {
                    Text(
                        text = "Concluir etapa",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
