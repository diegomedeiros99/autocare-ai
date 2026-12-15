package br.com.autocare.data

import br.com.autocare.domain.Classificacao
import br.com.autocare.domain.DecisionsClient
import br.com.autocare.domain.NivelUrgencia
import br.com.autocare.domain.SISTEMAS
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Gemini Decisions (`POST /decisions`, research.md R3). Perguntas, instruções e critérios iguais
 * aos de docs/exemplos/decisions_referencia.md.
 */
class DecisionsClientHttp(private val http: GeminiHttp) : DecisionsClient {

    override suspend fun classificar(sintoma: String): Classificacao {
        val resposta = http.postJson("decisions", corpo(sintoma))
        return parseClassificacao(resposta)
    }

    private fun corpo(sintoma: String): String = buildJsonObject {
        put("model", MODELO_DECISIONS)
        put("input", sintoma)
        putJsonObject("questions") {
            putJsonObject("sistema") {
                put("type", "choice")
                put("instructions", "Qual sistema do veículo o sintoma descreve?")
                putJsonObject("criteria") {
                    put("freios", "pastilhas, discos, pedal, fluido de freio")
                    put("arrefecimento", "temperatura, radiador, ventoinha, líquido de arrefecimento")
                    put("lubrificacao", "óleo do motor, pressão de óleo, vazamento de óleo")
                    put("motor_ignicao", "partida, falhas, engasgos, luz da injeção, marcha lenta")
                    put("direcao_suspensao", "direção, amortecedores, batidas em buracos, carro puxando")
                    put("eletrica_bateria", "bateria, alternador, faróis, fusíveis")
                    put("fora_de_escopo", "texto que não é sobre manutenção de veículos")
                }
            }
            putJsonObject("urgencia") {
                put("type", "score")
                put("instructions", "Quão urgente é procurar atendimento?")
                putJsonArray("criteria") {
                    add("Baixa"); add("Média"); add("Alta"); add("Crítica")
                }
            }
            putJsonObject("bloqueio_oficina") {
                put("type", "noul")
                put(
                    "instructions",
                    "O sintoma exige levar o carro a um mecânico, sem tentativa de reparo " +
                        "caseiro, por risco à segurança?",
                )
            }
        }
    }.toString()

    companion object {
        const val MODELO_DECISIONS = "gemini-decision-1"
    }
}

private val jsonDecisions = Json { ignoreUnknownKeys = true }

/**
 * Converte a resposta do Decisions em [Classificacao] (data-model.md "Classificacao").
 * Urgência = argmax de `probabilities` mapeado por `legend` (nunca `score`); bloqueio = `noul`
 * (nunca `confidence`). Sistema fora das 7 chaves = [IllegalStateException].
 */
fun parseClassificacao(json: String): Classificacao {
    val answers = jsonDecisions.decodeFromString<DecisionsRespostaDto>(json).answers
    val sistema = answers.sistema
    check(sistema.choice in SISTEMAS) { "Sistema desconhecido do Decisions: '${sistema.choice}'" }

    val (chaveNivel, prob) = answers.urgencia.probabilities.maxByOrNull { it.value }
        ?.toPair() ?: error("Urgência sem probabilidades")
    val nome = answers.urgencia.legend[chaveNivel]
        ?: error("Nível de urgência '$chaveNivel' sem legend")

    return Classificacao(
        sistema = sistema.choice,
        confiancaSistema = sistema.confidence,
        probSistemas = sistema.probabilities,
        urgencia = NivelUrgencia(nome = nome, indice = chaveNivel.toInt(), probabilidade = prob),
        bloqueioOficina = answers.bloqueioOficina.noul,
    )
}

@Serializable
private data class DecisionsRespostaDto(val answers: AnswersDto)

@Serializable
private data class AnswersDto(
    val sistema: ChoiceDto,
    val urgencia: ScoreDto,
    @SerialName("bloqueio_oficina") val bloqueioOficina: NoulDto,
)

@Serializable
private data class ChoiceDto(
    val choice: String,
    val confidence: Double,
    val probabilities: Map<String, Double> = emptyMap(),
)

@Serializable
private data class ScoreDto(
    val legend: Map<String, String>,
    val probabilities: Map<String, Double>,
)

@Serializable
private data class NoulDto(val noul: Double)
