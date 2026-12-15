package br.com.autocare.ui

import br.com.autocare.domain.Classificacao
import br.com.autocare.domain.FORA_DE_ESCOPO

/** Regras puras de exibição do card de resultado (spec FR-014a e FR-014b). */
object Apresentacao {

    /** Com alerta vermelho, o alerta é a orientação principal e a faixa de urgência some (FR-014a). */
    fun mostraFaixaUrgencia(alertaVermelho: Boolean): Boolean = !alertaVermelho

    /**
     * `fora_de_escopo` só chega ao card quando a confiança ficou abaixo de 0,6 e a consulta
     * continuou; nesse caso o chip mostra "Sistema não identificado", sem porcentagem (FR-014b).
     */
    fun sistemaIdentificado(c: Classificacao): Boolean = c.sistema != FORA_DE_ESCOPO
}
