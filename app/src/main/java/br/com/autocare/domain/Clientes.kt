package br.com.autocare.domain

// Clientes externos (contracts/interfaces-dominio.md). Implementações OkHttp em data/,
// fakes em app/src/test. Toda falha (HTTP != 2xx, timeout, JSON inválido) é exceção.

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
