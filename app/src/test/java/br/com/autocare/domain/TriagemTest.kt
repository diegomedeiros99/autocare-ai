package br.com.autocare.domain

import br.com.autocare.fakes.FakeDecisions
import br.com.autocare.fakes.FakeEmbedding
import br.com.autocare.fakes.FakeGemini
import br.com.autocare.fakes.classificacaoTeste
import br.com.autocare.fakes.registroTeste
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class TriagemTest {

    private val vetorComum = floatArrayOf(1f, 0f, 0f)
    private val vetorSemCorrespondencia = floatArrayOf(0f, 0f, 1f)

    private val registro = registroTeste(
        "motor-01", sistema = "motor_ignicao", embedding = vetorComum,
        orientacao = "leve a uma oficina", causas = listOf("vela", "bobina"),
    )

    private val decisions = FakeDecisions()
    private val embedding = FakeEmbedding(resposta = vetorComum)
    private val gemini = FakeGemini(resposta = Resposta.Gerada("texto gerado"))

    private fun triagem(base: List<RegistroBase> = listOf(registro)) =
        Triagem(decisions, embedding, gemini, Retriever(base, limiar = 0.74))

    private val consulta = Consulta(sintoma = "  motor falhando  ")

    // ---- US1 ----

    @Test
    fun `classificacao comum e registro nao critico geram Respondido com resposta gerada`() = runTest {
        val r = triagem().consultar(consulta) as ResultadoTriagem.Respondido

        assertSame(decisions.resposta, r.classificacao)
        assertEquals("motor-01", r.registro.id)
        assertEquals(Camada.GENERICA, r.registro.camada)
        assertEquals("fonte de motor-01", r.registro.fonte)
        assertEquals(Resposta.Gerada("texto gerado"), r.resposta)
        assertFalse(r.alertaVermelho)
        assertEquals(1, decisions.chamadas)
        assertEquals(1, embedding.chamadas)
        assertEquals(1, gemini.chamadas)
        assertSame(registro, gemini.ultimoTrecho)
    }

    @Test
    fun `gemini sem informacao vira NaoConstaNaBase mantendo camada e fonte`() = runTest {
        gemini.resposta = Resposta.NaoConstaNaBase

        val r = triagem().consultar(consulta) as ResultadoTriagem.Respondido

        assertEquals(Resposta.NaoConstaNaBase, r.resposta)
        assertEquals(Camada.GENERICA, r.registro.camada)
        assertEquals("fonte de motor-01", r.registro.fonte)
    }

    @Test
    fun `sem correspondencia na base gera SemInformacao sem chamar o gemini`() = runTest {
        embedding.resposta = vetorSemCorrespondencia

        val r = triagem().consultar(consulta)

        assertTrue(r is ResultadoTriagem.SemInformacao)
        assertEquals(0, gemini.chamadas)
    }

    @Test
    fun `falha no Decisions gera Erro de classificacao sem outras chamadas`() = runTest {
        decisions.erro = IOException("rede")

        val r = triagem().consultar(consulta) as ResultadoTriagem.Erro

        assertEquals(Etapa.CLASSIFICACAO, r.etapa)
        assertEquals(0, embedding.chamadas)
        assertEquals(0, gemini.chamadas)
    }

    @Test
    fun `falha no embedding gera Erro de busca sem chamar o gemini`() = runTest {
        embedding.erro = IOException("rede")

        val r = triagem().consultar(consulta) as ResultadoTriagem.Erro

        assertEquals(Etapa.BUSCA, r.etapa)
        assertSame(decisions.resposta, r.classificacao)
        assertEquals(0, gemini.chamadas)
    }

    @Test
    fun `falha no gemini gera Erro de geracao`() = runTest {
        gemini.erro = IOException("rede")

        val r = triagem().consultar(consulta) as ResultadoTriagem.Erro

        assertEquals(Etapa.GERACAO, r.etapa)
        assertEquals(1, gemini.chamadas)
    }

    @Test
    fun `sintoma vai aparado para o Decisions`() = runTest {
        var recebido = ""
        val decisionsQueGuarda = object : DecisionsClient {
            override suspend fun classificar(sintoma: String): Classificacao {
                recebido = sintoma
                return classificacaoTeste()
            }
        }
        Triagem(decisionsQueGuarda, embedding, gemini, Retriever(listOf(registro), 0.74))
            .consultar(consulta)
        assertEquals("motor falhando", recebido)
    }
}
