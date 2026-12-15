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
    fun `Erro guarda a excecao original para diagnostico`() = runTest {
        val falha = IllegalStateException("JSON fora do contrato")
        decisions.erro = falha

        val r = triagem().consultar(consulta) as ResultadoTriagem.Erro

        assertSame(falha, r.causa)
        assertEquals(TipoFalha.SERVICO, r.tipoFalha)
    }

    @Test
    fun `erro HTTP do servico e classificado como SERVICO`() = runTest {
        gemini.erro = FalhaHttp(503, "models/x:generateContent")

        val r = triagem().consultar(consulta) as ResultadoTriagem.Erro

        assertEquals(Etapa.GERACAO, r.etapa)
        assertEquals(TipoFalha.SERVICO, r.tipoFalha)
    }

    @Test
    fun `429 de cota diaria e classificado como COTA_DIARIA`() = runTest {
        gemini.erro = FalhaHttp(429, "models/x:generateContent", cotaDiaria = true)

        val r = triagem().consultar(consulta) as ResultadoTriagem.Erro

        assertEquals(TipoFalha.COTA_DIARIA, r.tipoFalha)
    }

    @Test
    fun `falha de conexao e classificada como REDE`() = runTest {
        embedding.erro = IOException("Unable to resolve host")

        val r = triagem().consultar(consulta) as ResultadoTriagem.Erro

        assertEquals(TipoFalha.REDE, r.tipoFalha)
    }

    // ---- US2: alerta vermelho ----

    @Test
    fun `alerta por noul responde com Seguranca sem chamar o gemini`() = runTest {
        decisions.resposta = classificacaoTeste(sistema = "motor_ignicao", noul = 0.98)

        val r = triagem().consultar(consulta) as ResultadoTriagem.Respondido

        assertTrue(r.alertaVermelho)
        assertEquals(
            Resposta.Seguranca("leve a uma oficina", listOf("vela", "bobina")),
            r.resposta,
        )
        assertEquals("fonte de motor-01", r.registro.fonte)
        assertEquals(0, gemini.chamadas)
    }

    @Test
    fun `alerta so pelo registro critico responde com Seguranca sem chamar o gemini`() = runTest {
        decisions.resposta = classificacaoTeste(sistema = "motor_ignicao", noul = 0.20)
        val critico = registroTeste(
            "freios-01", sistema = "freios", critico = true, embedding = vetorComum,
            orientacao = "não dirija; procure uma oficina", causas = listOf("pastilha"),
        )

        val r = triagem(listOf(critico)).consultar(consulta) as ResultadoTriagem.Respondido

        assertTrue(r.alertaVermelho)
        assertEquals(
            Resposta.Seguranca("não dirija; procure uma oficina", listOf("pastilha")),
            r.resposta,
        )
        assertEquals(0, gemini.chamadas)
    }

    @Test
    fun `alerta so pelo sistema e sem correspondencia gera SemInformacao com alerta`() = runTest {
        decisions.resposta = classificacaoTeste(sistema = "freios", confianca = 0.90, noul = 0.40)
        embedding.resposta = vetorSemCorrespondencia

        val r = triagem().consultar(consulta) as ResultadoTriagem.SemInformacao

        assertTrue(r.alertaVermelho)
        assertEquals(0, gemini.chamadas)
    }

    @Test
    fun `erro na busca depois de alerta por noul preserva o alerta`() = runTest {
        decisions.resposta = classificacaoTeste(sistema = "motor_ignicao", noul = 0.90)
        embedding.erro = IOException("rede")

        val r = triagem().consultar(consulta) as ResultadoTriagem.Erro

        assertEquals(Etapa.BUSCA, r.etapa)
        assertTrue(r.alertaVermelho)
        assertEquals(0, gemini.chamadas)
    }

    // ---- US3: fora de escopo ----

    @Test
    fun `fora_de_escopo 0,85 encerra sem embedding nem gemini`() = runTest {
        decisions.resposta = classificacaoTeste(sistema = FORA_DE_ESCOPO, confianca = 0.85)

        val r = triagem().consultar(consulta)

        assertSame(ResultadoTriagem.ForaDeEscopo, r)
        assertEquals(1, decisions.chamadas)
        assertEquals(0, embedding.chamadas)
        assertEquals(0, gemini.chamadas)
    }

    @Test
    fun `fora_de_escopo prevalece sobre noul alto`() = runTest {
        decisions.resposta =
            classificacaoTeste(sistema = FORA_DE_ESCOPO, confianca = 0.85, noul = 0.90)

        val r = triagem().consultar(consulta)

        assertSame(ResultadoTriagem.ForaDeEscopo, r)
        assertEquals(0, embedding.chamadas)
        assertEquals(0, gemini.chamadas)
    }

    @Test
    fun `fora_de_escopo 0,40 segue o fluxo ate Respondido`() = runTest {
        decisions.resposta = classificacaoTeste(sistema = FORA_DE_ESCOPO, confianca = 0.40)

        val r = triagem().consultar(consulta)

        assertTrue(r is ResultadoTriagem.Respondido)
        assertEquals(1, embedding.chamadas)
        assertEquals(1, gemini.chamadas)
    }

    // ---- US4: aviso amarelo ----

    @Test
    fun `confianca 0,45 gera aviso e segue ate a resposta gerada`() = runTest {
        decisions.resposta = classificacaoTeste(sistema = "motor_ignicao", confianca = 0.45)

        val r = triagem().consultar(consulta) as ResultadoTriagem.Respondido

        assertTrue(r.avisoAmarelo)
        assertFalse(r.alertaVermelho)
        assertEquals(Resposta.Gerada("texto gerado"), r.resposta)
        assertEquals(1, gemini.chamadas)
    }

    @Test
    fun `confianca 0,45 com noul 0,90 gera aviso e alerta juntos`() = runTest {
        decisions.resposta =
            classificacaoTeste(sistema = "motor_ignicao", confianca = 0.45, noul = 0.90)

        val r = triagem().consultar(consulta) as ResultadoTriagem.Respondido

        assertTrue(r.avisoAmarelo)
        assertTrue(r.alertaVermelho)
        assertTrue(r.resposta is Resposta.Seguranca)
        assertEquals(0, gemini.chamadas)
    }

    @Test
    fun `aviso preservado em SemInformacao`() = runTest {
        decisions.resposta = classificacaoTeste(sistema = "motor_ignicao", confianca = 0.45)
        embedding.resposta = vetorSemCorrespondencia

        val r = triagem().consultar(consulta) as ResultadoTriagem.SemInformacao

        assertTrue(r.avisoAmarelo)
    }

    @Test
    fun `aviso preservado em Erro de busca e de geracao`() = runTest {
        decisions.resposta = classificacaoTeste(sistema = "motor_ignicao", confianca = 0.45)
        embedding.erro = IOException("rede")
        val busca = triagem().consultar(consulta) as ResultadoTriagem.Erro
        assertEquals(Etapa.BUSCA, busca.etapa)
        assertTrue(busca.avisoAmarelo)

        embedding.erro = null
        gemini.erro = IOException("rede")
        val geracao = triagem().consultar(consulta) as ResultadoTriagem.Erro
        assertEquals(Etapa.GERACAO, geracao.etapa)
        assertTrue(geracao.avisoAmarelo)
    }

    @Test
    fun `caso barulho estranho gera aviso, alerta pelo registro critico e sem gemini`() = runTest {
        // Valores reais do log: fora_de_escopo 0,4886, noul 0,4255, freios-01 crítico.
        decisions.resposta =
            classificacaoTeste(sistema = FORA_DE_ESCOPO, confianca = 0.4886, noul = 0.4255)
        val freios01 = registroTeste(
            "freios-01", sistema = "freios", critico = true, embedding = vetorComum,
        )

        val r = triagem(listOf(freios01)).consultar(consulta) as ResultadoTriagem.Respondido

        assertTrue(r.avisoAmarelo)
        assertTrue(r.alertaVermelho)
        assertEquals(0, gemini.chamadas)
    }

    // ---- Diagnóstico ----

    @Test
    fun `log de diagnostico traz sinais e similaridade, sem o sintoma`() = runTest {
        val logs = mutableListOf<String>()
        decisions.resposta = classificacaoTeste(sistema = "motor_ignicao", confianca = 0.9, noul = 0.2)

        Triagem(decisions, embedding, gemini, Retriever(listOf(registro), 0.74), logs::add)
            .consultar(consulta)

        val tudo = logs.joinToString("\n")
        assertTrue(tudo.contains("noul=0.2000"))
        assertTrue(tudo.contains("sinalNoul=false"))
        assertTrue(tudo.contains("melhor=motor-01 similaridade=1.0000"))
        assertTrue(tudo.contains("sinalRegistroCritico=false"))
        assertFalse(tudo.contains("motor falhando"))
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

    // ---- US5 ----

    @Test
    fun `nota de uso severo chega ao Respondido sem mudar o registro escolhido`() = runTest {
        val generica = registroTeste("oleo-gen", "oleo", embedding = vetorComum)
        val perfil = registroTeste("oleo-perfil", "oleo", Camada.PERFIL,
            aplicaA = AplicaA(usoSevero = true), embedding = floatArrayOf(0f, 1f, 0f))
        val onix = registroTeste("oleo-onix", "oleo", Camada.ESPECIFICA,
            aplicaA = AplicaA(modelo = Modelo.ONIX.valorBase), embedding = floatArrayOf(0f, 1f, 0f))

        val r = triagem(listOf(generica, perfil, onix))
            .consultar(Consulta(sintoma = "troca de oleo", modelo = Modelo.ONIX, usoSevero = true))
            as ResultadoTriagem.Respondido

        assertEquals("oleo-onix", r.registro.id)
        assertEquals(NotaUsoSevero("orientacao de oleo-perfil", "fonte de oleo-perfil"), r.notaUsoSevero)
        assertSame(onix, gemini.ultimoTrecho)
    }
}
