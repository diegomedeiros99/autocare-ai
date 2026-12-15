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
) {
    suspend fun consultar(consulta: Consulta): ResultadoTriagem {
        val sintoma = consulta.sintoma.trim()

        // 1. Classificação.
        val classificacao = etapa({ return ResultadoTriagem.Erro(Etapa.CLASSIFICACAO) }) {
            decisions.classificar(sintoma)
        }

        // 2. Fora de escopo (US3) entra aqui.

        // 3. Sinais da classificação: alerta (US2) e aviso amarelo (US4).
        val avisoAmarelo = false
        val alertaClassificacao = false

        // 4. Busca na base.
        val recuperacao = etapa({
            return ResultadoTriagem.Erro(
                Etapa.BUSCA, classificacao, alertaClassificacao, avisoAmarelo,
            )
        }) {
            retriever.recuperar(
                embedding.vetorizarConsulta(sintoma), consulta.modelo, consulta.usoSevero,
            )
        } ?: return ResultadoTriagem.SemInformacao(classificacao, alertaClassificacao, avisoAmarelo)

        val registro = recuperacao.escolhido

        // 5. Alerta final com o registro escolhido (US2).
        val alertaVermelho = alertaClassificacao

        // 6. Resposta.
        val resposta = etapa({
            return ResultadoTriagem.Erro(Etapa.GERACAO, classificacao, alertaVermelho, avisoAmarelo)
        }) {
            gemini.responder(sintoma, registro)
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
}
