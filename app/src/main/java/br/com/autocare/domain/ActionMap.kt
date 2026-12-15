package br.com.autocare.domain

/** Regras puras de sinalização (data-model.md "Regras (ActionMap)", ADR 0005). */
object ActionMap {

    /**
     * `fora_de_escopo` com confiança >= 0,6 encerra a consulta (FR-005). Prevalece sobre os
     * sinais de alerta; com confiança menor o fluxo segue (com aviso amarelo, US4).
     */
    fun encerraForaDeEscopo(c: Classificacao): Boolean =
        c.sistema == FORA_DE_ESCOPO && c.confiancaSistema >= LIMIAR_FORA_DE_ESCOPO

    /** Confiança do sistema < 0,6 (inclusive `fora_de_escopo` que seguiu o fluxo): pede detalhes (FR-007). */
    fun avisoAmarelo(c: Classificacao): Boolean = c.confiancaSistema < LIMIAR_CONFIANCA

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
