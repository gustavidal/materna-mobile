package com.techbridge.materna.screens.editarperfil

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.techbridge.materna.R
import com.techbridge.materna.components.CadastroField
import com.techbridge.materna.components.MaternaErrorDialog
import com.techbridge.materna.components.SenhaConfirmacao
import com.techbridge.materna.components.SenhaRequisitos
import com.techbridge.materna.screens.cadastro.CadastroCampos
import kotlinx.coroutines.delay

@Composable
fun EditarPerfilScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    editarPerfilScreenViewModel: EditarPerfilScreenViewModel
) {
    val nome                 by editarPerfilScreenViewModel.nome.observeAsState("")
    val email                by editarPerfilScreenViewModel.email.observeAsState("")
    val cpf                  by editarPerfilScreenViewModel.cpf.observeAsState("")
    val cep                  by editarPerfilScreenViewModel.cep.observeAsState("")
    val estado               by editarPerfilScreenViewModel.siglaEstado.observeAsState("")
    val cidade               by editarPerfilScreenViewModel.cidade.observeAsState("")
    val bairro               by editarPerfilScreenViewModel.bairro.observeAsState("")
    val logradouro           by editarPerfilScreenViewModel.logradouro.observeAsState("")
    val numero               by editarPerfilScreenViewModel.numero.observeAsState("")
    val complemento          by editarPerfilScreenViewModel.complemento.observeAsState("")
    val dataNascimento       by editarPerfilScreenViewModel.dataNascimento.observeAsState("")
    val telefone             by editarPerfilScreenViewModel.telefone.observeAsState("")
    val senha                by editarPerfilScreenViewModel.senha.observeAsState("")
    val confirmarSenha       by editarPerfilScreenViewModel.confirmarSenha.observeAsState("")
    val mostrarSenha         by editarPerfilScreenViewModel.mostrarSenha.observeAsState(false)
    val mostrarConfirmacao   by editarPerfilScreenViewModel.mostrarConfirmacao.observeAsState(false)

    val consultandoCep       by editarPerfilScreenViewModel.consultandoCep.observeAsState(false)
    val erroCep              by editarPerfilScreenViewModel.erroCep.observeAsState(null)

    val carregando           by editarPerfilScreenViewModel.carregando.observeAsState(false)
    val perfilCarregado      by editarPerfilScreenViewModel.perfilCarregado.observeAsState(false)
    val salvando             by editarPerfilScreenViewModel.salvando.observeAsState(false)
    val mensagemErro         by editarPerfilScreenViewModel.mensagemErro.observeAsState(null)

    val atualizacaoConcluida by editarPerfilScreenViewModel.atualizacaoConcluida.observeAsState(false)

    val camposVisitados      by editarPerfilScreenViewModel.camposVisitados.observeAsState(emptySet())



    LaunchedEffect(mostrarSenha) {
        if (mostrarSenha) {
            delay(3000)
            editarPerfilScreenViewModel.ocultarSenha()
        }
    }
    LaunchedEffect(mostrarConfirmacao) {
        if (mostrarConfirmacao) {
            delay(3000)
            editarPerfilScreenViewModel.ocultarConfirmacao()
        }
    }

    LaunchedEffect(atualizacaoConcluida) {
        if (atualizacaoConcluida) {
            navController.previousBackStackEntry
                ?.savedStateHandle
                ?.set("perfil_atualizado", true)

            navController.popBackStack()
        }
    }
    if (!carregando && !perfilCarregado && mensagemErro != null) {
        MaternaErrorDialog(
            titulo = "Não foi possível carregar seu perfil",
            mensagem = mensagemErro.orEmpty(),
            onTentarNovamente = {
                editarPerfilScreenViewModel.recarregarPerfil()
            },
            onVoltar = {
                navController.popBackStack()
            }
        )
    }


    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_cream))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(
                        color = colorResource(R.color.background_gray),
                        shape = CircleShape
                    )
                    .clickable {
                        navController.popBackStack()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Voltar",
                    tint = colorResource(R.color.main_text_color)
                )
            }

            Spacer(modifier = Modifier.size(16.dp))

            Column {
                Text(
                    text = "Editar informações",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.main_text_color)
                )

                Text(
                    text = "Atualize seus dados pessoais",
                    fontSize = 14.sp,
                    color = colorResource(R.color.secundary_gray)
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        if (carregando) {
            Column(
                modifier = Modifier
                    .fillMaxSize(),
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally),
                    color = colorResource(R.color.main_pink)
                )
            }
        } else if (perfilCarregado) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CadastroField(
                    label = "Nome completo",
                    value = nome,
                    onValueChange = editarPerfilScreenViewModel::onNomeChanged,
                    placeholder = "Nome completo",
                    icon = painterResource(R.drawable.ic_profile),
                    capitalization = KeyboardCapitalization.Words,
                    maxLength = 100,
                    onFocusLost = {
                        editarPerfilScreenViewModel.onCampoPerdeuFoco(
                            CadastroCampos.NOME
                        )
                    }
                )
                if (CadastroCampos.NOME in camposVisitados) {
                    editarPerfilScreenViewModel.erroNome()?.let { erro ->
                        Text(
                            text = erro,
                            fontSize = 12.sp,
                            color = colorResource(R.color.red)
                        )
                    }
                }



                CadastroField(
                    label = "E-mail",
                    value = email,
                    onValueChange = editarPerfilScreenViewModel::onEmailChanged,
                    placeholder = "seu@email.com",
                    icon = painterResource(R.drawable.ic_mail),
                    keyboardType = KeyboardType.Email,
                    onFocusLost = {
                        editarPerfilScreenViewModel.onCampoPerdeuFoco(
                            CadastroCampos.EMAIL
                        )
                    }
                )
                if (CadastroCampos.EMAIL in camposVisitados) {
                    editarPerfilScreenViewModel.erroEmail()?.let { erro ->
                        Text(
                            text = erro,
                            fontSize = 12.sp,
                            color = colorResource(R.color.red)
                        )
                    }
                }



                CadastroField(
                    label = "CPF",
                    value = cpf,
                    onValueChange = editarPerfilScreenViewModel::onCpfChanged,
                    placeholder = "000.000.000-00",
                    icon = painterResource(R.drawable.ic_document),
                    keyboardType = KeyboardType.Number,
                    onFocusLost = {
                        editarPerfilScreenViewModel.onCampoPerdeuFoco(
                            CadastroCampos.CPF
                        )
                    }
                )
                if (CadastroCampos.CPF in camposVisitados) {
                    editarPerfilScreenViewModel.erroCpf()?.let { erro ->
                        Text(
                            text = erro,
                            fontSize = 12.sp,
                            color = colorResource(R.color.red)
                        )
                    }
                }



                CadastroField(
                    label = "CEP",
                    value = cep,
                    onValueChange = editarPerfilScreenViewModel::onCepChanged,
                    placeholder = "00000-000",
                    icon = painterResource(R.drawable.ic_pin_location),
                    keyboardType = KeyboardType.Number,
                    onFocusLost = {
                        editarPerfilScreenViewModel.onCampoPerdeuFoco(
                            CadastroCampos.CEP
                        )
                    }
                )
                if (CadastroCampos.CEP in camposVisitados) {
                    editarPerfilScreenViewModel.erroCepPreenchimento()?.let { erro ->
                        Text(
                            text = erro,
                            fontSize = 12.sp,
                            color = colorResource(R.color.red)
                        )
                    }
                }
                erroCep?.let { erro ->
                    Text(
                        text = erro,
                        fontSize = 12.sp,
                        color = colorResource(R.color.red)
                    )
                }


                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(Modifier.weight(0.8f)) {
                        CadastroField(
                            label = "Estado",
                            value = estado,
                            onValueChange = editarPerfilScreenViewModel::onSiglaEstadoChanged,
                            placeholder = "UF",
                            enabled = false
                        )
                    }

                    Box(Modifier.weight(1.6f)) {
                        CadastroField(
                            label = "Cidade",
                            value = cidade,
                            onValueChange = editarPerfilScreenViewModel::onCidadeChanged,
                            placeholder = "Sua cidade",
                            icon = painterResource(R.drawable.ic_building),
                            enabled = false
                        )
                    }
                }

                CadastroField(
                    label = "Bairro",
                    value = bairro,
                    onValueChange = editarPerfilScreenViewModel::onBairroChanged,
                    placeholder = "Seu bairro",
                    icon = painterResource(R.drawable.ic_neighborhood),
                    enabled = false
                )

                CadastroField(
                    label = "Endereço",
                    value = logradouro,
                    onValueChange = editarPerfilScreenViewModel::onLogradouroChanged,
                    placeholder = "Rua, Avenida, etc.",
                    icon = painterResource(R.drawable.ic_house),
                    enabled = false
                )


                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(0.8f)
                    ) {
                        CadastroField(
                            label = "Número",
                            value = numero,
                            onValueChange = editarPerfilScreenViewModel::onNumeroChanged,
                            placeholder = "123",
                            keyboardType = KeyboardType.Number,
                            onFocusLost = {
                                editarPerfilScreenViewModel.onCampoPerdeuFoco(
                                    CadastroCampos.NUMERO
                                )
                            }
                        )
                        if (CadastroCampos.NUMERO in camposVisitados) {
                            editarPerfilScreenViewModel.erroNumero()?.let { erro ->
                                Text(
                                    text = erro,
                                    fontSize = 12.sp,
                                    color = colorResource(R.color.red)
                                )
                            }
                        }
                    }



                    Box(
                        modifier = Modifier.weight(1.6f)
                    ) {
                        CadastroField(
                            label = "Complemento",
                            value = complemento,
                            onValueChange = editarPerfilScreenViewModel::onComplementoChanged,
                            placeholder = "Apto, Bloco, etc.",
                            capitalization = KeyboardCapitalization.Words,
                            maxLength = 50
                        )
                    }
                }



                CadastroField(
                    label = "Data de nascimento",
                    value = dataNascimento,
                    onValueChange = editarPerfilScreenViewModel::onDataNascimentoChanged,
                    placeholder = "dd/mm/aaaa",
                    icon = painterResource(R.drawable.ic_calendar),
                    keyboardType = KeyboardType.Number,
                    onFocusLost = {
                        editarPerfilScreenViewModel.onCampoPerdeuFoco(
                            CadastroCampos.DATA_NASCIMENTO
                        )
                    }
                )
                if (CadastroCampos.DATA_NASCIMENTO in camposVisitados) {
                    editarPerfilScreenViewModel.erroDataNascimento()?.let { erro ->
                        Text(
                            text = erro,
                            fontSize = 12.sp,
                            color = colorResource(R.color.red)
                        )
                    }
                }



                CadastroField(
                    label = "Telefone",
                    value = telefone,
                    onValueChange = editarPerfilScreenViewModel::onTelefoneChanged,
                    placeholder = "(11) 90000-0000",
                    icon = painterResource(R.drawable.ic_phone),
                    keyboardType = KeyboardType.Phone,
                    onFocusLost = {
                        editarPerfilScreenViewModel.onCampoPerdeuFoco(
                            CadastroCampos.TELEFONE
                        )
                    }
                )
                if (CadastroCampos.TELEFONE in camposVisitados) {
                    editarPerfilScreenViewModel.erroTelefone()?.let { erro ->
                        Text(
                            text = erro,
                            fontSize = 12.sp,
                            color = colorResource(R.color.red)
                        )
                    }
                }




                CadastroField(
                    label = "Senha",
                    value = senha,
                    onValueChange = editarPerfilScreenViewModel::onSenhaChanged,
                    placeholder = "Digite sua senha",
                    icon = painterResource(R.drawable.ic_lock),
                    isPassword = !mostrarSenha,
                    trailingIcon = if (mostrarSenha) {
                        painterResource(R.drawable.ic_visibility_off)
                    } else {
                        painterResource(R.drawable.ic_visibility_on)
                    },
                    onTrailingClick = {
                        editarPerfilScreenViewModel.toggleMostrarSenha()
                    },
                    keyboardType = KeyboardType.Password
                )
                SenhaRequisitos(senha = senha)




                CadastroField(
                    label = "Confirmar senha",
                    value = confirmarSenha,
                    onValueChange = editarPerfilScreenViewModel::onConfirmarSenhaChanged,
                    placeholder = "Confirme sua senha",
                    icon = painterResource(R.drawable.ic_lock),
                    isPassword = !mostrarConfirmacao,
                    trailingIcon = if (mostrarConfirmacao) painterResource(R.drawable.ic_visibility_off) else painterResource(R.drawable.ic_visibility_on),
                    onTrailingClick = {
                        editarPerfilScreenViewModel.toggleMostrarConfirmacao()
                    },
                    keyboardType = KeyboardType.Password,
                    onFocusLost = {
                        editarPerfilScreenViewModel.onCampoPerdeuFoco(
                            CadastroCampos.CONFIRMAR_SENHA
                        )
                    }
                )
                SenhaConfirmacao(
                    senha = senha,
                    confirmacao = confirmarSenha,
                    campoVisitado = CadastroCampos.CONFIRMAR_SENHA in camposVisitados
                )



                if (mensagemErro != null) {
                    Text(
                        text = mensagemErro.orEmpty(),
                        fontSize = 13.sp,
                        color = colorResource(R.color.red)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        editarPerfilScreenViewModel.atualizarDoadora()
                    },
                    enabled = editarPerfilScreenViewModel.podeConfirmar(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.main_pink),
                        contentColor = colorResource(R.color.white),
                        disabledContainerColor = colorResource(R.color.main_pink).copy(alpha = 0.4f),
                        disabledContentColor = colorResource(R.color.disabled)
                    )
                ) {
                    if (salvando) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = colorResource(R.color.white),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Confirmar",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
