package br.com.autocare.fakes

import br.com.autocare.domain.AplicaA
import br.com.autocare.domain.Camada
import br.com.autocare.domain.Classificacao
import br.com.autocare.domain.DecisionsClient
import br.com.autocare.domain.EmbeddingClient
import br.com.autocare.domain.GeminiClient
import br.com.autocare.domain.NivelUrgencia
import br.com.autocare.domain.RegistroBase
import br.com.autocare.domain.Resposta

// Fakes manuais das interfaces de domain/Clientes.kt (sem Hilt nem mocks).
// Cada fake devolve `resposta`, ou lança `erro` se não for null, e conta as chamadas.

class FakeDecisions(
    var resposta: Classificacao = classificacaoTeste(),
    var erro: Throwable? = null,
) : DecisionsClient {
    var chamadas = 0
        private set

    override suspend fun classificar(sintoma: String): Classificacao {
        chamadas++
        erro?.let { throw it }
        return resposta
    }
}

class FakeEmbedding(
    var resposta: FloatArray = floatArrayOf(1f, 0f, 0f),
    var erro: Throwable? = null,
) : EmbeddingClient {
    var chamadas = 0
        private set

    override suspend fun vetorizarConsulta(sintoma: String): FloatArray {
        chamadas++
        erro?.let { throw it }
        return resposta
    }
}

class FakeGemini(
    var resposta: Resposta = Resposta.Gerada("resposta de teste"),
    var erro: Throwable? = null,
) : GeminiClient {
    var chamadas = 0
        private set
    var ultimoTrecho: RegistroBase? = null
        private set

    override suspend fun responder(sintoma: String, trecho: RegistroBase): Resposta {
        chamadas++
        ultimoTrecho = trecho
        erro?.let { throw it }
        return resposta
    }
}

/** Classificação de teste; por padrão sistema não crítico, confiança alta e noul baixo. */
fun classificacaoTeste(
    sistema: String = "motor_ignicao",
    confianca: Double = 0.9,
    noul: Double = 0.1,
    urgencia: NivelUrgencia = NivelUrgencia("Média", 1, 0.7),
): Classificacao = Classificacao(
    sistema = sistema,
    confiancaSistema = confianca,
    probSistemas = mapOf(sistema to confianca),
    urgencia = urgencia,
    bloqueioOficina = noul,
)

/** Registro de teste com vetor pequeno e controlado. */
fun registroTeste(
    id: String,
    grupo: String = id,
    camada: Camada = Camada.GENERICA,
    sistema: String = "motor_ignicao",
    aplicaA: AplicaA = AplicaA(),
    critico: Boolean = false,
    embedding: FloatArray = floatArrayOf(1f, 0f, 0f),
    orientacao: String = "orientacao de $id",
    causas: List<String> = listOf("causa de $id"),
    fonte: String = "fonte de $id",
): RegistroBase = RegistroBase(
    id = id,
    grupo = grupo,
    camada = camada,
    sistema = sistema,
    aplicaA = aplicaA,
    sintoma = "sintoma de $id",
    causas = causas,
    orientacao = orientacao,
    urgencia = "Média",
    critico = critico,
    fonte = fonte,
    embedding = embedding,
)
