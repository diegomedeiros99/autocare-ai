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

        val compativeis = base.filter { it.grupo == melhor.grupo && compativel(it, modelo, usoSevero) }
        val escolhido = compativeis.minByOrNull { it.camada.ordem } ?: melhor

        return Recuperacao(melhor, similaridade, escolhido, notaUsoSevero(escolhido, compativeis, usoSevero))
    }

    /**
     * FR-009a, research.md R7: com uso severo marcado e o escolhido fora da camada Perfil, a nota
     * traz a orientação e a fonte da variante Perfil compatível do mesmo grupo. O escolhido não muda.
     */
    private fun notaUsoSevero(
        escolhido: RegistroBase,
        compativeis: List<RegistroBase>,
        usoSevero: Boolean,
    ): NotaUsoSevero? {
        if (!usoSevero || escolhido.camada == Camada.PERFIL) return null
        val perfil = compativeis.firstOrNull { it.camada == Camada.PERFIL } ?: return null
        return NotaUsoSevero(perfil.orientacao, perfil.fonte)
    }

    private fun compativel(r: RegistroBase, modelo: Modelo, usoSevero: Boolean): Boolean =
        (r.aplicaA.modelo == null || r.aplicaA.modelo == modelo.valorBase) &&
            (r.aplicaA.usoSevero == null || r.aplicaA.usoSevero == usoSevero)
}
