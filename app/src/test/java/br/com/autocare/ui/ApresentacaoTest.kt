package br.com.autocare.ui

import br.com.autocare.domain.FORA_DE_ESCOPO
import br.com.autocare.fakes.classificacaoTeste
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regras de exibição do card de resultado (spec FR-014a e FR-014b). */
class ApresentacaoTest {

    @Test
    fun `com alerta vermelho a faixa de urgencia nao aparece`() {
        assertFalse(Apresentacao.mostraFaixaUrgencia(alertaVermelho = true))
    }

    @Test
    fun `sem alerta vermelho a faixa de urgencia aparece`() {
        assertTrue(Apresentacao.mostraFaixaUrgencia(alertaVermelho = false))
    }

    @Test
    fun `fora_de_escopo que seguiu o fluxo vira sistema nao identificado`() {
        // Caso real "barulho estranho": fora_de_escopo 0,4886.
        val c = classificacaoTeste(sistema = FORA_DE_ESCOPO, confianca = 0.4886)
        assertFalse(Apresentacao.sistemaIdentificado(c))
    }

    @Test
    fun `sistema do dominio continua identificado, mesmo com confianca baixa`() {
        assertTrue(Apresentacao.sistemaIdentificado(classificacaoTeste("freios", 0.45)))
        assertTrue(Apresentacao.sistemaIdentificado(classificacaoTeste("motor_ignicao", 0.95)))
    }
}
