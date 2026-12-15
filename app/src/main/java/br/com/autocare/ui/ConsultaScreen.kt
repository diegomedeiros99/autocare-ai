package br.com.autocare.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import br.com.autocare.R
import br.com.autocare.domain.Camada
import br.com.autocare.domain.Classificacao
import br.com.autocare.domain.Modelo
import br.com.autocare.domain.NotaUsoSevero
import br.com.autocare.domain.RegistroBase
import br.com.autocare.domain.Resposta
import br.com.autocare.domain.ResultadoTriagem
import br.com.autocare.domain.TipoFalha
import br.com.autocare.ui.theme.Alerta
import br.com.autocare.ui.theme.AlertaContainer
import br.com.autocare.ui.theme.AlertaTexto
import br.com.autocare.ui.theme.Aviso
import br.com.autocare.ui.theme.AvisoContainer
import br.com.autocare.ui.theme.AvisoTexto
import kotlin.math.roundToInt

/** Tela única da triagem (contracts/ui-consulta.md). */
@Composable
fun ConsultaScreen(viewModel: ConsultaViewModel) {
    val estado by viewModel.estado.collectAsState()
    ConsultaConteudo(
        estado = estado,
        aoEscolherModelo = viewModel::escolherModelo,
        aoAlternarUsoSevero = viewModel::alternarUsoSevero,
        aoEditarSintoma = viewModel::editarSintoma,
        aoConsultar = viewModel::consultar,
        aoTentarDeNovo = viewModel::tentarDeNovo,
        aoAbrirAjuda = viewModel::abrirAjuda,
        aoFecharAjuda = viewModel::fecharAjuda,
    )
}

@Composable
private fun ConsultaConteudo(
    estado: ConsultaUiState,
    aoEscolherModelo: (Modelo) -> Unit,
    aoAlternarUsoSevero: (Boolean) -> Unit,
    aoEditarSintoma: (String) -> Unit,
    aoConsultar: () -> Unit,
    aoTentarDeNovo: () -> Unit,
    aoAbrirAjuda: () -> Unit,
    aoFecharAjuda: () -> Unit,
) {
    if (estado.ajudaAberta) DialogoAjuda(aoFecharAjuda)

    Scaffold(
        topBar = { BarraSuperior() },
        containerColor = MaterialTheme.colorScheme.background,
    ) { margens ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(margens)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val resultado = estado.resultado
            val alerta = resultado.alertaVermelho()

            // Bloco 2
            if (alerta) BlocoAlerta()

            // Bloco 3 (+ 4 no botão)
            CardConsulta(
                estado, aoEscolherModelo, aoAlternarUsoSevero, aoEditarSintoma, aoConsultar,
                aoAbrirAjuda,
            )

            // Bloco 5: junto com o resultado e, se houver, com o alerta vermelho
            if (resultado.avisoAmarelo()) BlocoAviso()

            when (val r = resultado) {
                null -> Unit
                is ResultadoTriagem.Respondido -> CardResultado(r.classificacao, alerta) {
                    BlocoResposta(r.resposta)
                    r.notaUsoSevero?.let { BlocoNotaUsoSevero(it) }
                    Selo(r.registro)
                }
                is ResultadoTriagem.SemInformacao -> CardResultado(r.classificacao, alerta) {
                    Text(stringResource(R.string.sem_informacao_base))
                }
                is ResultadoTriagem.Erro -> BlocoErro(r.tipoFalha, aoTentarDeNovo)
                // Bloco 6: só a mensagem, sem urgência, alertas, selo ou resposta (FR-015).
                ResultadoTriagem.ForaDeEscopo -> CardBorda {
                    Text(stringResource(R.string.fora_de_escopo))
                }
            }
        }
    }
}

// ---- Bloco 1 ----

@Composable
private fun BarraSuperior() {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_directions_car), contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(R.string.titulo),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
    }
}

// ---- Bloco 2 ----

@Composable
private fun BlocoAlerta() {
    CardBorda(cor = AlertaContainer, borda = Alerta) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                painterResource(R.drawable.ic_emergency), contentDescription = null,
                tint = Alerta,
            )
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.alerta_titulo),
                    color = AlertaTexto,
                    fontWeight = FontWeight.Bold,
                )
                Text(stringResource(R.string.alerta_texto), color = AlertaTexto)
            }
        }
    }
}

private fun ResultadoTriagem?.alertaVermelho(): Boolean = when (this) {
    is ResultadoTriagem.Respondido -> alertaVermelho
    is ResultadoTriagem.SemInformacao -> alertaVermelho
    is ResultadoTriagem.Erro -> alertaVermelho
    ResultadoTriagem.ForaDeEscopo, null -> false
}

// ---- Bloco 5 ----

@Composable
private fun BlocoAviso() {
    CardBorda(cor = AvisoContainer, borda = Aviso) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(painterResource(R.drawable.ic_warning), contentDescription = null, tint = Aviso)
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.aviso_titulo),
                    color = AvisoTexto,
                    fontWeight = FontWeight.Bold,
                )
                Text(stringResource(R.string.aviso_texto), color = AvisoTexto)
            }
        }
    }
}

private fun ResultadoTriagem?.avisoAmarelo(): Boolean = when (this) {
    is ResultadoTriagem.Respondido -> avisoAmarelo
    is ResultadoTriagem.SemInformacao -> avisoAmarelo
    is ResultadoTriagem.Erro -> avisoAmarelo
    ResultadoTriagem.ForaDeEscopo, null -> false
}

// ---- Bloco 3 ----

@Composable
private fun CardConsulta(
    estado: ConsultaUiState,
    aoEscolherModelo: (Modelo) -> Unit,
    aoAlternarUsoSevero: (Boolean) -> Unit,
    aoEditarSintoma: (String) -> Unit,
    aoConsultar: () -> Unit,
    aoAbrirAjuda: () -> Unit,
) {
    CardBorda {
        Text(stringResource(R.string.rotulo_modelo), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = estado.modelo == Modelo.ONIX,
                onClick = { aoEscolherModelo(Modelo.ONIX) },
                label = { Text(stringResource(R.string.modelo_onix)) },
                enabled = !estado.carregando,
            )
            FilterChip(
                selected = estado.modelo == Modelo.OUTRO,
                onClick = { aoEscolherModelo(Modelo.OUTRO) },
                label = { Text(stringResource(R.string.modelo_outro)) },
                enabled = !estado.carregando,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.uso_severo))
            IconButton(onClick = aoAbrirAjuda) {
                Icon(
                    painterResource(R.drawable.ic_info),
                    contentDescription = stringResource(R.string.ajuda_uso_severo),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Switch(
                checked = estado.usoSevero,
                onCheckedChange = aoAlternarUsoSevero,
                enabled = !estado.carregando,
            )
        }
        OutlinedTextField(
            value = estado.sintoma,
            onValueChange = aoEditarSintoma,
            label = { Text(stringResource(R.string.campo_sintoma)) },
            placeholder = { Text(stringResource(R.string.dica_sintoma)) },
            minLines = 3,
            enabled = !estado.carregando,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = aoConsultar,
            enabled = estado.podeConsultar,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            if (estado.carregando) {
                // Bloco 4
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.consultando))
            } else {
                Icon(painterResource(R.drawable.ic_search), contentDescription = null,
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.consultar))
            }
        }
    }
}

// ---- Bloco 7 ----

@Composable
private fun CardResultado(
    classificacao: Classificacao,
    alerta: Boolean,
    conteudo: @Composable () -> Unit,
) {
    CardBorda {
        // 7a: fora_de_escopo que seguiu o fluxo vira "Sistema não identificado" (FR-014b)
        Etiqueta(
            if (Apresentacao.sistemaIdentificado(classificacao)) {
                stringResource(
                    R.string.sistema_confianca,
                    stringResource(nomeSistema(classificacao.sistema)),
                    percentual(classificacao.confiancaSistema),
                )
            } else {
                stringResource(R.string.sistema_nao_identificado)
            }
        )
        // 7b: com alerta vermelho a faixa não aparece (FR-014a)
        if (Apresentacao.mostraFaixaUrgencia(alerta)) FaixaUrgencia(classificacao)
        // 7c, 7e
        conteudo()
    }
}

@Composable
private fun FaixaUrgencia(classificacao: Classificacao) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.urgencia_nivel, classificacao.urgencia.nome),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(stringResource(R.string.percentual, percentual(classificacao.urgencia.probabilidade)))
        }
    }
}

@Composable
private fun BlocoResposta(resposta: Resposta) {
    when (resposta) {
        is Resposta.Gerada -> Text(resposta.texto, style = MaterialTheme.typography.bodyLarge)
        Resposta.NaoConstaNaBase -> Text(stringResource(R.string.sem_informacao_base))
        is Resposta.Seguranca -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(resposta.orientacao, style = MaterialTheme.typography.bodyLarge)
            if (resposta.causas.isNotEmpty()) {
                Text(
                    stringResource(R.string.possiveis_causas),
                    style = MaterialTheme.typography.labelLarge,
                )
                resposta.causas.forEach { Text(stringResource(R.string.item_causa, it)) }
            }
        }
    }
}

// 7d: nota de uso severo, com texto e fonte do registro de Perfil (FR-009a)
@Composable
private fun BlocoNotaUsoSevero(nota: NotaUsoSevero) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(R.string.nota_uso_severo), style = MaterialTheme.typography.labelLarge)
            Text(nota.texto, style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.selo_fonte, nota.fonte),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Selo(registro: RegistroBase) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            painterResource(R.drawable.ic_menu_book), contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                stringResource(R.string.selo_camada, stringResource(nomeCamada(registro.camada))),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                stringResource(R.string.selo_fonte, registro.fonte),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---- Bloco 8 ----

@Composable
private fun BlocoErro(tipo: TipoFalha, aoTentarDeNovo: () -> Unit) {
    CardBorda {
        Text(
            stringResource(
                when (tipo) {
                    TipoFalha.REDE -> R.string.erro_conexao
                    TipoFalha.SERVICO -> R.string.erro_servico
                    TipoFalha.COTA_DIARIA -> R.string.erro_cota_diaria
                }
            )
        )
        OutlinedButton(onClick = aoTentarDeNovo, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.tentar_de_novo))
        }
    }
}

// ---- Diálogo de ajuda do uso severo (FR-002) ----

@Composable
private fun DialogoAjuda(aoFechar: () -> Unit) {
    AlertDialog(
        onDismissRequest = aoFechar,
        confirmButton = {
            TextButton(onClick = aoFechar) { Text(stringResource(R.string.ajuda_fechar)) }
        },
        icon = { Icon(painterResource(R.drawable.ic_info), contentDescription = null) },
        title = { Text(stringResource(R.string.ajuda_titulo)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.ajuda_intro))
                listOf(
                    R.string.ajuda_condicao_1, R.string.ajuda_condicao_2, R.string.ajuda_condicao_3,
                    R.string.ajuda_condicao_4, R.string.ajuda_condicao_5,
                ).forEach { Text(stringResource(it)) }
            }
        },
    )
}

// ---- Auxiliares ----

@Composable
private fun CardBorda(
    cor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    borda: Color = MaterialTheme.colorScheme.outline,
    conteudo: @Composable () -> Unit,
) {
    OutlinedCard(
        colors = CardDefaults.outlinedCardColors(containerColor = cor),
        border = BorderStroke(1.dp, borda),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { conteudo() }
    }
}

@Composable
private fun Etiqueta(texto: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Text(
            texto,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

private fun percentual(p: Double): Int = (p * 100).roundToInt()

@StringRes
private fun nomeSistema(chave: String): Int = when (chave) {
    "freios" -> R.string.sistema_freios
    "arrefecimento" -> R.string.sistema_arrefecimento
    "lubrificacao" -> R.string.sistema_lubrificacao
    "motor_ignicao" -> R.string.sistema_motor_ignicao
    "direcao_suspensao" -> R.string.sistema_direcao_suspensao
    "eletrica_bateria" -> R.string.sistema_eletrica_bateria
    else -> R.string.sistema_nao_identificado
}

@StringRes
private fun nomeCamada(camada: Camada): Int = when (camada) {
    Camada.ESPECIFICA -> R.string.camada_especifica
    Camada.PERFIL -> R.string.camada_perfil
    Camada.GENERICA -> R.string.camada_generica
}
