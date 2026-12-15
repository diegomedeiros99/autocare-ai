package br.com.autocare.domain

/**
 * Similaridade (cosseno) mínima do melhor registro para considerar que a base cobre o sintoma
 * (FR-017). Calibrado por scripts/calibrar_similaridade.py; resultado e justificativa em
 * specs/001-triagem-sintomas/research.md, R4 "Resultado".
 */
const val LIMIAR_SIMILARIDADE = 0.74
