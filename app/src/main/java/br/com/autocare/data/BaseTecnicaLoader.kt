package br.com.autocare.data

import br.com.autocare.domain.AplicaA
import br.com.autocare.domain.Camada
import br.com.autocare.domain.RegistroBase
import br.com.autocare.domain.SISTEMAS_BASE
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream

/** Lê `assets/base_tecnica.json` e aplica as validações de data-model.md. */
object BaseTecnicaLoader {

    const val DIMENSOES = 768

    private val json = Json { ignoreUnknownKeys = true }

    /** Lança [IllegalStateException] se a base violar alguma validação. */
    fun carregar(entrada: InputStream): List<RegistroBase> {
        val texto = entrada.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val registros = json.decodeFromString<List<RegistroDto>>(texto).map { it.paraDominio() }
        validar(registros)
        return registros
    }

    private fun validar(registros: List<RegistroBase>) {
        registros.forEach { r ->
            check(r.embedding.size == DIMENSOES) {
                "Registro ${r.id}: embedding com ${r.embedding.size} posições (esperado $DIMENSOES)"
            }
            check(r.sistema in SISTEMAS_BASE) {
                "Registro ${r.id}: sistema '${r.sistema}' fora das chaves $SISTEMAS_BASE"
            }
        }
        registros.groupBy { it.grupo }.forEach { (grupo, doGrupo) ->
            check(doGrupo.any { it.camada == Camada.GENERICA }) {
                "Grupo '$grupo' sem registro de camada genérica"
            }
        }
    }

    private fun RegistroDto.paraDominio() = RegistroBase(
        id = id,
        grupo = grupo,
        camada = when (camada) {
            "especifica" -> Camada.ESPECIFICA
            "perfil" -> Camada.PERFIL
            "generica" -> Camada.GENERICA
            else -> error("Registro $id: camada desconhecida '$camada'")
        },
        sistema = sistema,
        aplicaA = AplicaA(modelo = aplicaA?.modelo, usoSevero = aplicaA?.usoSevero),
        sintoma = sintoma,
        causas = causas,
        orientacao = orientacao,
        urgencia = urgencia,
        critico = critico,
        fonte = fonte,
        embedding = embedding.toFloatArray(),
    )

    @Serializable
    private data class RegistroDto(
        val id: String,
        val grupo: String,
        val camada: String,
        val sistema: String,
        @SerialName("aplica_a") val aplicaA: AplicaADto? = null,
        val sintoma: String,
        val causas: List<String>,
        val orientacao: String,
        val urgencia: String,
        val critico: Boolean,
        val fonte: String,
        val embedding: List<Float>,
    )

    @Serializable
    private data class AplicaADto(
        val modelo: String? = null,
        @SerialName("uso_severo") val usoSevero: Boolean? = null,
    )
}
