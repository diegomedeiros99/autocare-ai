package br.com.autocare.domain

import kotlin.coroutines.cancellation.CancellationException

/**
 * Orquestra a triagem (contracts/interfaces-dominio.md "Orquestração"):
 * classificar → vetorizar + recuperar → responder. Falha em cada etapa vira [ResultadoTriagem.Erro].
 */
class Triagem(
    private val decisions: DecisionsClient,
    private val embedding: EmbeddingClient,
    private val gemini: GeminiClient,
    private val retriever: Retriever,
    /** Diagnóstico: recebe só valores de decisão e similaridade (nunca chave nem sintoma). */
    private val registrar: (String) -> Unit = {},
) {
    suspend fun consultar(consulta: Consulta): ResultadoTriagem {
        val sintoma = consulta.sintoma.trim()

        // 1. Classificação.
        val classificacao = etapa({
            return ResultadoTriagem.Erro(Etapa.CLASSIFICACAO, causa = it, tipoFalha = tipoFalha(it))
        }) {
            decisions.classificar(sintoma)
        }

        // 2. Fora de escopo: encerra sem outras chamadas, antes de qualquer alerta (FR-005, SC-003).
        if (ActionMap.encerraForaDeEscopo(classificacao)) return ResultadoTriagem.ForaDeEscopo

        // 3. Sinais da classificação: alerta (FR-006, FR-010a) e aviso amarelo (FR-007).
        val avisoAmarelo = ActionMap.avisoAmarelo(classificacao)
        val alertaClassificacao = ActionMap.alertaPorClassificacao(classificacao)
        registrar(
            "classificacao sistema=${classificacao.sistema} " +
                "confianca=${fmt(classificacao.confiancaSistema)} " +
                "noul=${fmt(classificacao.bloqueioOficina)} " +
                "urgencia=${classificacao.urgencia.nome}/${fmt(classificacao.urgencia.probabilidade)} " +
                "avisoAmarelo=$avisoAmarelo " +
                "sinalNoul=${classificacao.bloqueioOficina >= LIMIAR_BLOQUEIO} " +
                "sinalSistemaCritico=${classificacao.sistema in SISTEMAS_CRITICOS &&
                    classificacao.confiancaSistema >= LIMIAR_SISTEMA_CRITICO}"
        )

        // 4. Busca na base.
        val recuperacao = etapa({
            return ResultadoTriagem.Erro(
                Etapa.BUSCA, classificacao, alertaClassificacao, avisoAmarelo, causa = it, tipoFalha = tipoFalha(it),
            )
        }) {
            retriever.recuperar(
                embedding.vetorizarConsulta(sintoma), consulta.modelo, consulta.usoSevero,
            )
        } ?: run {
            registrar("recuperacao sem correspondencia (abaixo do limiar)")
            return ResultadoTriagem.SemInformacao(classificacao, alertaClassificacao, avisoAmarelo)
        }

        val registro = recuperacao.escolhido

        // 5. Alerta final com o registro escolhido (FR-010).
        val alertaVermelho = ActionMap.alertaVermelho(classificacao, registro)
        registrar(
            "recuperacao melhor=${recuperacao.melhor.id} similaridade=${fmt(recuperacao.similaridade)} " +
                "escolhido=${registro.id} camada=${registro.camada} " +
                "sinalRegistroCritico=${registro.critico} alertaVermelho=$alertaVermelho"
        )

        // 6. Resposta: com alerta, orientação curada sem geração (research.md R5).
        val resposta = if (alertaVermelho) {
            Resposta.Seguranca(registro.orientacao, registro.causas)
        } else {
            etapa({
                return ResultadoTriagem.Erro(
                    Etapa.GERACAO, classificacao, alertaVermelho, avisoAmarelo, causa = it, tipoFalha = tipoFalha(it),
                )
            }) {
                gemini.responder(sintoma, registro)
            }
        }

        // 7. Resultado.
        return ResultadoTriagem.Respondido(
            classificacao = classificacao,
            alertaVermelho = alertaVermelho,
            avisoAmarelo = avisoAmarelo,
            registro = registro,
            notaUsoSevero = recuperacao.notaUsoSevero,
            resposta = resposta,
        )
    }

    /** Executa [bloco]; qualquer exceção (exceto cancelamento) desvia para [emFalha]. */
    private inline fun <T> etapa(emFalha: (Exception) -> Nothing, bloco: () -> T): T =
        try {
            bloco()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emFalha(e)
        }

    private fun fmt(v: Double) = "%.4f".format(java.util.Locale.ROOT, v)

    /** Só sem conexão ou timeout é falha de rede; erro HTTP ou conteúdo fora do contrato é do serviço. */
    private fun tipoFalha(e: Exception): TipoFalha = when {
        e is FalhaHttp && e.cotaDiaria -> TipoFalha.COTA_DIARIA
        e is FalhaHttp -> TipoFalha.SERVICO
        e is java.io.IOException -> TipoFalha.REDE
        else -> TipoFalha.SERVICO
    }
}
