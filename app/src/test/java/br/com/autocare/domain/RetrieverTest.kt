package br.com.autocare.domain

import br.com.autocare.data.BaseTecnicaLoader
import br.com.autocare.fakes.registroTeste
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class RetrieverTest {

    private val onix = Modelo.ONIX.valorBase

    // Grupo "oleo" com as três camadas, e um registro de outro grupo.
    private val generica = registroTeste("oleo-gen", "oleo", Camada.GENERICA,
        embedding = floatArrayOf(1f, 0.1f, 0f))
    private val perfil = registroTeste("oleo-perfil", "oleo", Camada.PERFIL,
        aplicaA = AplicaA(usoSevero = true), embedding = floatArrayOf(1f, 0f, 0f))
    private val especifica = registroTeste("oleo-onix", "oleo", Camada.ESPECIFICA,
        aplicaA = AplicaA(modelo = onix), embedding = floatArrayOf(1f, 0.2f, 0f))
    private val freio = registroTeste("freio", "freio", Camada.GENERICA,
        sistema = "freios", embedding = floatArrayOf(0f, 1f, 0f))

    private val base = listOf(generica, perfil, especifica, freio)
    private val retriever = Retriever(base, limiar = 0.5)

    @Test
    fun `cosseno de vetores iguais e 1`() {
        assertEquals(1.0, cosseno(floatArrayOf(1f, 2f, 3f), floatArrayOf(1f, 2f, 3f)), 1e-6)
    }

    @Test
    fun `cosseno de vetores ortogonais e 0`() {
        assertEquals(0.0, cosseno(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)), 1e-6)
    }

    @Test
    fun `cosseno ignora a norma`() {
        assertEquals(1.0, cosseno(floatArrayOf(1f, 1f), floatArrayOf(5f, 5f)), 1e-6)
        assertEquals(0.7071, cosseno(floatArrayOf(1f, 0f), floatArrayOf(3f, 3f)), 1e-4)
    }

    @Test
    fun `melhor registro vem da base inteira`() {
        val r = retriever.recuperar(floatArrayOf(0f, 1f, 0f), Modelo.OUTRO, usoSevero = false)
        assertNotNull(r)
        assertEquals("freio", r!!.melhor.id)
        assertEquals(1.0, r.similaridade, 1e-6)
        assertEquals("freio", r.escolhido.id)
        assertNull(r.notaUsoSevero)
    }

    @Test
    fun `similaridade abaixo do limiar devolve null`() {
        val r = retriever.recuperar(floatArrayOf(0f, 0f, 1f), Modelo.OUTRO, usoSevero = false)
        assertNull(r)
    }

    @Test
    fun `limiar separa similaridades proximas`() {
        // cosseno([1,1,0],[0,1,0]) = 0,70711
        val consulta = floatArrayOf(1f, 1f, 0f)
        assertNotNull(Retriever(listOf(freio), limiar = 0.7071)
            .recuperar(consulta, Modelo.OUTRO, usoSevero = false))
        assertNull(Retriever(listOf(freio), limiar = 0.7072)
            .recuperar(consulta, Modelo.OUTRO, usoSevero = false))
    }

    @Test
    fun `OUTRO sem uso severo com melhor Perfil escolhe a Generica`() {
        val r = retriever.recuperar(floatArrayOf(1f, 0f, 0f), Modelo.OUTRO, usoSevero = false)!!
        assertEquals("oleo-perfil", r.melhor.id)
        assertEquals("oleo-gen", r.escolhido.id)
    }

    @Test
    fun `OUTRO com uso severo escolhe o Perfil`() {
        val r = retriever.recuperar(floatArrayOf(1f, 0.1f, 0f), Modelo.OUTRO, usoSevero = true)!!
        assertEquals("oleo-gen", r.melhor.id)
        assertEquals("oleo-perfil", r.escolhido.id)
    }

    @Test
    fun `ONIX prefere a Especifica sobre Perfil e Generica`() {
        val semUso = retriever.recuperar(floatArrayOf(1f, 0f, 0f), Modelo.ONIX, usoSevero = false)!!
        assertEquals("oleo-onix", semUso.escolhido.id)
        val comUso = retriever.recuperar(floatArrayOf(1f, 0f, 0f), Modelo.ONIX, usoSevero = true)!!
        assertEquals("oleo-onix", comUso.escolhido.id)
    }

    // --- US5: base real, grupo troca_oleo (data-model.md "Compatibilidade", SC-005) ---

    private val baseReal: List<RegistroBase> by lazy {
        File("src/main/assets/base_tecnica.json").inputStream().use(BaseTecnicaLoader::carregar)
    }

    /** Força o melhor registro usando o vetor do próprio registro como consulta. */
    private fun recuperarReal(idMelhor: String, modelo: Modelo, usoSevero: Boolean): Recuperacao {
        val vetor = baseReal.first { it.id == idMelhor }.embedding
        val r = Retriever(baseReal, LIMIAR_SIMILARIDADE).recuperar(vetor, modelo, usoSevero)
        assertNotNull(r)
        assertEquals(idMelhor, r!!.melhor.id)
        return r
    }

    @Test
    fun `troca_oleo OUTRO sem uso severo escolhe lubrificacao-02 sem nota`() {
        val r = recuperarReal("lubrificacao-02", Modelo.OUTRO, usoSevero = false)
        assertEquals("lubrificacao-02", r.escolhido.id)
        assertNull(r.notaUsoSevero)
    }

    @Test
    fun `troca_oleo OUTRO com uso severo escolhe lubrificacao-04 sem nota`() {
        val r = recuperarReal("lubrificacao-02", Modelo.OUTRO, usoSevero = true)
        assertEquals("lubrificacao-04", r.escolhido.id)
        assertNull(r.notaUsoSevero)
    }

    @Test
    fun `troca_oleo ONIX sem uso severo escolhe lubrificacao-05 sem nota`() {
        val r = recuperarReal("lubrificacao-02", Modelo.ONIX, usoSevero = false)
        assertEquals("lubrificacao-05", r.escolhido.id)
        assertNull(r.notaUsoSevero)
    }

    @Test
    fun `troca_oleo ONIX com uso severo escolhe lubrificacao-05 com nota de lubrificacao-04`() {
        val r = recuperarReal("lubrificacao-02", Modelo.ONIX, usoSevero = true)
        assertEquals("lubrificacao-05", r.escolhido.id)
        val perfil = baseReal.first { it.id == "lubrificacao-04" }
        assertEquals(NotaUsoSevero(perfil.orientacao, perfil.fonte), r.notaUsoSevero)
    }

    @Test
    fun `grupo sem Perfil com uso severo nao tem nota`() {
        val r = recuperarReal("motor_ignicao-03", Modelo.ONIX, usoSevero = true)
        assertEquals("motor_ignicao-03", r.escolhido.id)
        assertNull(r.notaUsoSevero)
    }
}
