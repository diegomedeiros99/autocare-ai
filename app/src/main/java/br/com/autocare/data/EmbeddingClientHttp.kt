package br.com.autocare.data

import br.com.autocare.domain.EmbeddingClient
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Embedding de consulta (contracts/apis-externas.md §2). Mesmo modelo, dimensão e formato de
 * consulta usados na calibração (scripts/calibrar_similaridade.py).
 */
class EmbeddingClientHttp(private val http: GeminiHttp) : EmbeddingClient {

    override suspend fun vetorizarConsulta(sintoma: String): FloatArray {
        val corpo = buildJsonObject {
            putJsonObject("content") {
                putJsonArray("parts") {
                    addJsonObject { put("text", "task: search result | query: $sintoma") }
                }
            }
            put("output_dimensionality", DIMENSOES)
        }.toString()

        val resposta = http.postJson("models/$MODELO_EMBEDDING:embedContent", corpo)
        val valores = http.json.decodeFromString<EmbedRespostaDto>(resposta).embedding.values
        check(valores.size == DIMENSOES) {
            "Embedding com ${valores.size} dimensões (esperado $DIMENSOES)"
        }
        return valores.toFloatArray()
    }

    @Serializable
    private data class EmbedRespostaDto(val embedding: ValoresDto)

    @Serializable
    private data class ValoresDto(val values: List<Float>)

    companion object {
        const val MODELO_EMBEDDING = "gemini-embedding-2"
        const val DIMENSOES = 768
    }
}
