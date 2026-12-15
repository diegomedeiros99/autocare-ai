package br.com.autocare.data

import br.com.autocare.domain.GeminiClient
import br.com.autocare.domain.RegistroBase
import br.com.autocare.domain.Resposta
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Resposta ancorada no trecho da base (contracts/apis-externas.md §3, research.md R1 e R6).
 * Só é chamado sem alerta vermelho (R5).
 */
class GeminiClientHttp(private val http: GeminiHttp) : GeminiClient {

    override suspend fun responder(sintoma: String, trecho: RegistroBase): Resposta {
        val corpo = buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") { addJsonObject { put("text", INSTRUCAO_SISTEMA) } }
            }
            putJsonArray("contents") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("parts") {
                        addJsonObject { put("text", montarPergunta(sintoma, trecho)) }
                    }
                }
            }
            putJsonObject("generationConfig") {
                putJsonObject("thinkingConfig") { put("thinkingLevel", "low") }
            }
        }.toString()

        val resposta = http.postJson("models/$MODELO_GERACAO:generateContent", corpo)
        val texto = http.json.decodeFromString<GerarRespostaDto>(resposta)
            .candidates.firstOrNull()
            ?.content?.parts.orEmpty()
            .joinToString("") { it.text.orEmpty() }
            .trim()

        check(texto.isNotEmpty()) { "Gemini devolveu texto vazio" }
        return if (texto == MARCADOR_SEM_INFORMACAO) Resposta.NaoConstaNaBase
        else Resposta.Gerada(texto)
    }

    private fun montarPergunta(sintoma: String, r: RegistroBase): String = buildString {
        appendLine("<TRECHO>")
        appendLine("Sintoma: ${r.sintoma}")
        appendLine("Causas: ${r.causas.joinToString("; ")}")
        appendLine("Orientação: ${r.orientacao}")
        appendLine("Fonte: ${r.fonte}")
        appendLine("</TRECHO>")
        append("Pergunta: $sintoma")
    }

    @Serializable
    private data class GerarRespostaDto(val candidates: List<CandidatoDto> = emptyList())

    @Serializable
    private data class CandidatoDto(val content: ConteudoDto? = null)

    @Serializable
    private data class ConteudoDto(val parts: List<ParteDto> = emptyList())

    @Serializable
    private data class ParteDto(val text: String? = null)

    companion object {
        const val MODELO_GERACAO = "gemini-3.5-flash-lite" // ADR 0007
        const val MARCADOR_SEM_INFORMACAO = "SEM_INFORMACAO"

        private val INSTRUCAO_SISTEMA = """
            Você é o assistente de triagem automotiva do AutoCare.
            Responda em português do Brasil, em até 4 frases, para um motorista leigo.
            Use somente as informações do texto entre <TRECHO> e </TRECHO>; não use conhecimento externo.
            Nunca sugira reparo caseiro em freios, direção ou superaquecimento do motor; nesses casos, oriente a procurar uma oficina.
            Se a resposta à pergunta não estiver no trecho, responda exatamente $MARCADOR_SEM_INFORMACAO e nada mais.
        """.trimIndent()
    }
}
