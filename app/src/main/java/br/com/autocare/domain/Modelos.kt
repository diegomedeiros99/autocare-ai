package br.com.autocare.domain

// Modelos do domínio da triagem (specs/001-triagem-sintomas/data-model.md).

/** Modelo do veículo escolhido na tela; [valorBase] é o texto de `aplica_a.modelo` na base. */
enum class Modelo(val valorBase: String?) {
    ONIX("Onix 1.0 2020-2024"),
    OUTRO(null),
}

/** Camada da base técnica; [ordem] menor = mais preferida (Específica > Perfil > Genérica). */
enum class Camada(val rotulo: String, val ordem: Int) {
    ESPECIFICA("Específica", 0),
    PERFIL("Perfil", 1),
    GENERICA("Genérica", 2),
}

data class Consulta(
    val modelo: Modelo = Modelo.OUTRO,
    val usoSevero: Boolean = false,
    val sintoma: String,
)

/** Restrições de um registro; `null` = qualquer. */
data class AplicaA(
    val modelo: String? = null,
    val usoSevero: Boolean? = null,
)

class RegistroBase(
    val id: String,
    val grupo: String,
    val camada: Camada,
    val sistema: String,
    val aplicaA: AplicaA,
    val sintoma: String,
    val causas: List<String>,
    val orientacao: String,
    val urgencia: String,
    val critico: Boolean,
    val fonte: String,
    val embedding: FloatArray,
) {
    override fun toString() = "RegistroBase($id)"
}

data class NivelUrgencia(
    val nome: String,
    val indice: Int,
    val probabilidade: Double,
)

data class Classificacao(
    val sistema: String,
    val confiancaSistema: Double,
    val probSistemas: Map<String, Double>,
    val urgencia: NivelUrgencia,
    /** `answers.bloqueio_oficina.noul`; nunca o `confidence`. */
    val bloqueioOficina: Double,
)

data class NotaUsoSevero(
    val texto: String,
    val fonte: String,
)

data class Recuperacao(
    val melhor: RegistroBase,
    val similaridade: Double,
    val escolhido: RegistroBase,
    val notaUsoSevero: NotaUsoSevero?,
)

sealed interface Resposta {
    data class Gerada(val texto: String) : Resposta
    /** O modelo respondeu o marcador SEM_INFORMACAO (research.md R6). */
    data object NaoConstaNaBase : Resposta
    /** Alerta vermelho: orientação curada, sem geração (research.md R5). */
    data class Seguranca(val orientacao: String, val causas: List<String>) : Resposta
}

enum class Etapa { CLASSIFICACAO, BUSCA, GERACAO }

/**
 * Natureza da falha, para a mensagem da tela: [REDE] = sem conexão ou timeout;
 * [SERVICO] = o serviço respondeu com erro HTTP ou com conteúdo fora do contrato;
 * [COTA_DIARIA] = o limite diário de requisições da API foi atingido.
 */
enum class TipoFalha { REDE, SERVICO, COTA_DIARIA }

sealed interface ResultadoTriagem {
    data object ForaDeEscopo : ResultadoTriagem

    data class Respondido(
        val classificacao: Classificacao,
        val alertaVermelho: Boolean,
        val avisoAmarelo: Boolean,
        val registro: RegistroBase,
        val notaUsoSevero: NotaUsoSevero?,
        val resposta: Resposta,
    ) : ResultadoTriagem

    data class SemInformacao(
        val classificacao: Classificacao,
        val alertaVermelho: Boolean,
        val avisoAmarelo: Boolean,
    ) : ResultadoTriagem

    data class Erro(
        val etapa: Etapa,
        val classificacao: Classificacao? = null,
        val alertaVermelho: Boolean = false,
        val avisoAmarelo: Boolean = false,
        /** Exceção original, só para diagnóstico (log em debug); a tela não a exibe. */
        val causa: Throwable? = null,
        val tipoFalha: TipoFalha = TipoFalha.REDE,
    ) : ResultadoTriagem
}

// Limiares (data-model.md "Regras (ActionMap)"). LIMIAR_SIMILARIDADE fica em LimiarSimilaridade.kt.
const val LIMIAR_FORA_DE_ESCOPO = 0.6
const val LIMIAR_CONFIANCA = 0.6
const val LIMIAR_BLOQUEIO = 0.5
const val LIMIAR_SISTEMA_CRITICO = 0.6

const val FORA_DE_ESCOPO = "fora_de_escopo"

/** Sistemas críticos (constituição v1.1.0, Princípio I). */
val SISTEMAS_CRITICOS = setOf("freios", "direcao_suspensao", "arrefecimento")

/** As 7 chaves de sistema do Decisions. */
val SISTEMAS = setOf(
    "freios", "arrefecimento", "lubrificacao", "motor_ignicao",
    "direcao_suspensao", "eletrica_bateria", FORA_DE_ESCOPO,
)

/** As 6 chaves válidas em `RegistroBase.sistema` (sem fora_de_escopo). */
val SISTEMAS_BASE = SISTEMAS - FORA_DE_ESCOPO
