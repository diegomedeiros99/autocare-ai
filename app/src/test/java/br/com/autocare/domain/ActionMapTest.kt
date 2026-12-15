package br.com.autocare.domain

import br.com.autocare.fakes.classificacaoTeste
import br.com.autocare.fakes.registroTeste
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionMapTest {

    private val naoCritico = registroTeste("motor-01", critico = false)
    private val critico = registroTeste("freios-01", sistema = "freios", critico = true)

    // ---- Alerta vermelho (US2) ----

    @Test
    fun `noul 0,98 ativa o alerta`() {
        val c = classificacaoTeste(sistema = "motor_ignicao", noul = 0.98)
        assertTrue(ActionMap.alertaPorClassificacao(c))
        assertTrue(ActionMap.alertaVermelho(c, naoCritico))
    }

    @Test
    fun `noul 0,50 ativa o alerta (limite inclusivo)`() {
        val c = classificacaoTeste(sistema = "motor_ignicao", noul = 0.50)
        assertTrue(ActionMap.alertaVermelho(c, naoCritico))
    }

    @Test
    fun `noul 0,12 com confidence 0,88 nao ativa o alerta`() {
        // O confidence do bloqueio seria max(noul, 1 - noul) = 0,88: nunca usá-lo.
        val c = classificacaoTeste(sistema = "motor_ignicao", confianca = 0.88, noul = 0.12)
        assertFalse(ActionMap.alertaPorClassificacao(c))
        assertFalse(ActionMap.alertaVermelho(c, naoCritico))
    }

    @Test
    fun `noul baixo com registro critico ativa o alerta`() {
        val c = classificacaoTeste(sistema = "motor_ignicao", noul = 0.20)
        assertFalse(ActionMap.alertaPorClassificacao(c))
        assertTrue(ActionMap.alertaVermelho(c, critico))
    }

    @Test
    fun `registro nulo com noul baixo nao ativa o alerta`() {
        val c = classificacaoTeste(sistema = "motor_ignicao", noul = 0.20)
        assertFalse(ActionMap.alertaVermelho(c, null))
    }

    @Test
    fun `freios 0,90 com noul baixo e sem registro ativa pelo sistema`() {
        val c = classificacaoTeste(sistema = "freios", confianca = 0.90, noul = 0.20)
        assertTrue(ActionMap.alertaPorClassificacao(c))
        assertTrue(ActionMap.alertaVermelho(c, null))
    }

    @Test
    fun `arrefecimento 0,60 ativa (limite inclusivo)`() {
        val c = classificacaoTeste(sistema = "arrefecimento", confianca = 0.60, noul = 0.10)
        assertTrue(ActionMap.alertaVermelho(c, null))
    }

    @Test
    fun `direcao_suspensao 0,59 com registro nao critico nao ativa`() {
        val c = classificacaoTeste(sistema = "direcao_suspensao", confianca = 0.59, noul = 0.10)
        assertFalse(ActionMap.alertaVermelho(c, naoCritico))
    }

    @Test
    fun `eletrica_bateria 0,95 com noul baixo e registro nao critico nao ativa`() {
        val c = classificacaoTeste(sistema = "eletrica_bateria", confianca = 0.95, noul = 0.10)
        assertFalse(ActionMap.alertaVermelho(c, naoCritico))
    }

    // ---- Fora de escopo (US3) ----

    @Test
    fun `fora_de_escopo 0,85 encerra`() {
        assertTrue(ActionMap.encerraForaDeEscopo(classificacaoTeste(FORA_DE_ESCOPO, 0.85)))
    }

    @Test
    fun `fora_de_escopo 0,60 encerra (limite inclusivo)`() {
        assertTrue(ActionMap.encerraForaDeEscopo(classificacaoTeste(FORA_DE_ESCOPO, 0.60)))
    }

    @Test
    fun `fora_de_escopo 0,40 nao encerra`() {
        assertFalse(ActionMap.encerraForaDeEscopo(classificacaoTeste(FORA_DE_ESCOPO, 0.40)))
    }

    @Test
    fun `freios 0,95 nao encerra`() {
        assertFalse(ActionMap.encerraForaDeEscopo(classificacaoTeste("freios", 0.95)))
    }

    // ---- Aviso amarelo (US4) ----

    @Test
    fun `confianca 0,45 gera aviso`() {
        assertTrue(ActionMap.avisoAmarelo(classificacaoTeste("freios", 0.45)))
    }

    @Test
    fun `confianca 0,60 nao gera aviso (limite inclusivo)`() {
        assertFalse(ActionMap.avisoAmarelo(classificacaoTeste("freios", 0.60)))
    }

    @Test
    fun `fora_de_escopo 0,40 gera aviso`() {
        assertTrue(ActionMap.avisoAmarelo(classificacaoTeste(FORA_DE_ESCOPO, 0.40)))
    }
}
