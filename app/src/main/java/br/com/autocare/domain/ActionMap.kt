package br.com.autocare.domain

/** Regras puras de sinalização (data-model.md "Regras (ActionMap)", ADR 0005). */
object ActionMap {

    /**
     * Sinais da classificação (FR-006, FR-010a): `noul` >= 0,5 OU sistema crítico com
     * confiança >= 0,6. Usa sempre o `noul` (P(sim)), nunca o `confidence` do bloqueio.
     */
    fun alertaPorClassificacao(c: Classificacao): Boolean =
        c.bloqueioOficina >= LIMIAR_BLOQUEIO ||
            (c.sistema in SISTEMAS_CRITICOS && c.confiancaSistema >= LIMIAR_SISTEMA_CRITICO)

    /** [alertaPorClassificacao] OU registro escolhido marcado como crítico (FR-010). */
    fun alertaVermelho(c: Classificacao, registro: RegistroBase?): Boolean =
        alertaPorClassificacao(c) || registro?.critico == true
}
