package br.com.autocare.domain

import java.io.IOException

// Clientes externos (contracts/interfaces-dominio.md). Implementações OkHttp em data/,
// fakes em app/src/test. Toda falha (HTTP != 2xx, timeout, JSON inválido) é exceção.

/**
 * O serviço respondeu com HTTP != 2xx (a conexão funcionou). [cotaDiaria] = 429 por cota diária
 * esgotada, que só volta quando a cota renova (não adianta repetir).
 */
class FalhaHttp(
    val codigo: Int,
    caminho: String,
    val cotaDiaria: Boolean = false,
) : IOException("HTTP $codigo em $caminho" + if (cotaDiaria) " (cota diária)" else "")

interface DecisionsClient {
    /** Uma única chamada com as perguntas sistema, urgencia e bloqueio_oficina. */
    suspend fun classificar(sintoma: String): Classificacao
}

interface EmbeddingClient {
    /** Vetor de 768 dimensões de "task: search result | query: {sintoma}". */
    suspend fun vetorizarConsulta(sintoma: String): FloatArray
}

interface GeminiClient {
    /** Resposta ancorada no trecho; devolve [Resposta.NaoConstaNaBase] se o modelo
     *  responder o marcador SEM_INFORMACAO. */
    suspend fun responder(sintoma: String, trecho: RegistroBase): Resposta
}
