package br.com.autocare.domain

import kotlin.math.sqrt

/** Cosseno completo (divide pelas normas; não depende de vetores normalizados, research.md R2). */
fun cosseno(a: FloatArray, b: FloatArray): Double {
    require(a.size == b.size) { "Vetores com dimensões diferentes: ${a.size} e ${b.size}" }
    var produto = 0.0
    var normaA = 0.0
    var normaB = 0.0
    for (i in a.indices) {
        produto += a[i].toDouble() * b[i]
        normaA += a[i].toDouble() * a[i]
        normaB += b[i].toDouble() * b[i]
    }
    if (normaA == 0.0 || normaB == 0.0) return 0.0
    return produto / (sqrt(normaA) * sqrt(normaB))
}

/**
 * Busca o registro mais parecido na base inteira e troca pela variante mais específica do mesmo
 * grupo compatível com a consulta (data-model.md "Compatibilidade", ADR 0002).
 */
class Retriever(
    private val base: List<RegistroBase>,
    private val limiar: Double,
) {
    /** null quando a melhor similaridade fica abaixo do limiar (FR-017). */
    fun recuperar(vetorConsulta: FloatArray, modelo: Modelo, usoSevero: Boolean): Recuperacao? {
        val (melhor, similaridade) = base
            .map { it to cosseno(vetorConsulta, it.embedding) }
            .maxByOrNull { it.second }
            ?: return null
        if (similaridade < limiar) return null

        val escolhido = base
            .filter { it.grupo == melhor.grupo && compativel(it, modelo, usoSevero) }
            .minByOrNull { it.camada.ordem }
            ?: melhor

        // A nota de uso severo (FR-009a) entra na US5.
        return Recuperacao(melhor, similaridade, escolhido, notaUsoSevero = null)
    }

    private fun compativel(r: RegistroBase, modelo: Modelo, usoSevero: Boolean): Boolean =
        (r.aplicaA.modelo == null || r.aplicaA.modelo == modelo.valorBase) &&
            (r.aplicaA.usoSevero == null || r.aplicaA.usoSevero == usoSevero)
}
