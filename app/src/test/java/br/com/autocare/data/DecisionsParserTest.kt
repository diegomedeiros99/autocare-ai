package br.com.autocare.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Lê a resposta real do Decisions (docs/exemplos/decisions_resposta.json). */
class DecisionsParserTest {

    private val json = javaClass.classLoader!!
        .getResource("decisions_resposta.json")!!
        .readText(Charsets.UTF_8)

    private val classificacao = parseClassificacao(json)

    @Test
    fun `sistema e confianca vem de answers sistema`() {
        assertEquals("freios", classificacao.sistema)
        assertEquals(0.9993, classificacao.confiancaSistema, 1e-4)
        assertEquals(7, classificacao.probSistemas.size)
        assertEquals(0.00023735, classificacao.probSistemas.getValue("direcao_suspensao"), 1e-8)
    }

    @Test
    fun `urgencia e o argmax das probabilidades com a legend, nao o score`() {
        // score = 2,515 arredondaria para "Alta"; o argmax é "3" = "Crítica".
        assertEquals("Crítica", classificacao.urgencia.nome)
        assertEquals(3, classificacao.urgencia.indice)
        assertEquals(0.5655, classificacao.urgencia.probabilidade, 1e-4)
    }

    @Test
    fun `bloqueio de oficina vem de noul`() {
        assertEquals(0.9756, classificacao.bloqueioOficina, 1e-4)
    }

    @Test
    fun `mapas sao lidos por chave independente da ordem`() {
        val reordenado = """
            {"answers":{
              "sistema":{"choice":"lubrificacao","confidence":0.8,
                "probabilities":{"lubrificacao":0.8,"freios":0.2},"type":"choice"},
              "bloqueio_oficina":{"confidence":0.8763,"noul":0.1237,"type":"noul"},
              "urgencia":{"confidence":0.6,"score":0.5,"type":"score",
                "probabilities":{"2":0.1,"0":0.6,"1":0.3},
                "legend":{"1":"Média","2":"Alta","0":"Baixa"}}}}
        """.trimIndent()
        val c = parseClassificacao(reordenado)
        assertEquals("Baixa", c.urgencia.nome)
        assertEquals(0, c.urgencia.indice)
        assertEquals(0.1237, c.bloqueioOficina, 1e-6)
    }

    @Test
    fun `sistema fora das 7 chaves gera excecao`() {
        val invalido = json.replace("\"choice\": \"freios\"", "\"choice\": \"pneus\"")
        assertThrows(IllegalStateException::class.java) { parseClassificacao(invalido) }
    }
}
