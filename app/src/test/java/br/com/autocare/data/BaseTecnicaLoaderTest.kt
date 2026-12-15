package br.com.autocare.data

import br.com.autocare.domain.Camada
import br.com.autocare.domain.FORA_DE_ESCOPO
import br.com.autocare.domain.RegistroBase
import br.com.autocare.domain.SISTEMAS_BASE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** Carrega a base real (o diretório de trabalho do teste JVM é o módulo `app/`). */
class BaseTecnicaLoaderTest {

    companion object {
        private lateinit var base: List<RegistroBase>

        @BeforeClass
        @JvmStatic
        fun carregar() {
            base = File("src/main/assets/base_tecnica.json").inputStream()
                .use(BaseTecnicaLoader::carregar)
        }
    }

    @Test
    fun `base tem 17 registros`() {
        assertEquals(17, base.size)
    }

    @Test
    fun `todo embedding tem 768 posicoes`() {
        base.forEach { assertEquals(it.id, 768, it.embedding.size) }
    }

    @Test
    fun `todo grupo tem ao menos um registro generico`() {
        base.groupBy { it.grupo }.forEach { (grupo, registros) ->
            assertTrue(grupo, registros.any { it.camada == Camada.GENERICA })
        }
    }

    @Test
    fun `aplica_a null vira qualquer e valores preenchidos sao lidos`() {
        val freios01 = base.single { it.id == "freios-01" }
        assertNull(freios01.aplicaA.modelo)
        assertNull(freios01.aplicaA.usoSevero)

        val perfil = base.single { it.id == "lubrificacao-04" }
        assertEquals(Camada.PERFIL, perfil.camada)
        assertNull(perfil.aplicaA.modelo)
        assertEquals(true, perfil.aplicaA.usoSevero)

        val especifica = base.single { it.id == "lubrificacao-05" }
        assertEquals(Camada.ESPECIFICA, especifica.camada)
        assertEquals("Onix 1.0 2020-2024", especifica.aplicaA.modelo)
        assertNull(especifica.aplicaA.usoSevero)
    }

    @Test
    fun `todo sistema esta nas 6 chaves sem fora_de_escopo`() {
        assertEquals(6, SISTEMAS_BASE.size)
        base.forEach {
            assertTrue(it.id, it.sistema in SISTEMAS_BASE)
            assertFalse(it.id, it.sistema == FORA_DE_ESCOPO)
        }
    }

    @Test
    fun `grupo sem generica gera excecao`() {
        val json = """[${registroJson("x-01", camada = "perfil")}]"""
        assertThrows(IllegalStateException::class.java) { carregarTexto(json) }
    }

    @Test
    fun `embedding com dimensao errada gera excecao`() {
        val json = """[${registroJson("x-01", dimensoes = 3)}]"""
        assertThrows(IllegalStateException::class.java) { carregarTexto(json) }
    }

    @Test
    fun `sistema fora das 6 chaves gera excecao`() {
        val json = """[${registroJson("x-01", sistema = FORA_DE_ESCOPO)}]"""
        assertThrows(IllegalStateException::class.java) { carregarTexto(json) }
    }

    private fun carregarTexto(json: String) =
        BaseTecnicaLoader.carregar(json.byteInputStream(Charsets.UTF_8))

    private fun registroJson(
        id: String,
        camada: String = "generica",
        sistema: String = "freios",
        dimensoes: Int = 768,
    ) = """
        {"id":"$id","grupo":"g","camada":"$camada","sistema":"$sistema",
         "aplica_a":{"modelo":null,"uso_severo":null},"sintoma":"s","causas":["c"],
         "orientacao":"o","urgencia":"Alta","critico":false,"fonte":"f",
         "embedding":[${List(dimensoes) { "0.1" }.joinToString(",")}]}
    """.trimIndent()
}
