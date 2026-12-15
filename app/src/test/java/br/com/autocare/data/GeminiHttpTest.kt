package br.com.autocare.data

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import br.com.autocare.domain.FalhaHttp
import java.io.IOException
import java.util.concurrent.TimeUnit

class GeminiHttpTest {

    private val chave = "chave-de-teste-123"
    private val server = MockWebServer()
    private val logs = mutableListOf<String>()
    private lateinit var http: GeminiHttp

    @Before
    fun iniciar() {
        server.start()
        http = GeminiHttp(chave, server.url("/v1beta").toString(), registrar = { logs += it })
    }

    @After
    fun parar() {
        server.close()
    }

    @Test
    fun `resposta 2xx devolve o corpo e envia a chave no header`() = runTest {
        server.enqueue(MockResponse.Builder().code(200).body("""{"ok":true}""").build())

        val corpo = http.postJson("decisions", "{}")

        assertEquals("""{"ok":true}""", corpo)
        val req = server.takeRequest()
        assertEquals("/v1beta/decisions", req.url.encodedPath)
        assertEquals(chave, req.headers["x-goog-api-key"])
        assertTrue(logs.isEmpty())
    }

    @Test
    fun `resposta 4xx lanca excecao com o codigo e registra o corpo sem a chave`() = runTest {
        val erroGoogle = """{"error":{"code":404,"message":"model not found; key=$chave","status":"NOT_FOUND"}}"""
        server.enqueue(MockResponse.Builder().code(404).body(erroGoogle).build())

        try {
            http.postJson("models/x:generateContent", "{}")
            fail("deveria lançar IOException")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("HTTP 404"))
            assertTrue(e.message!!.contains("models/x:generateContent"))
        }

        assertEquals(1, logs.size)
        val log = logs.single()
        assertTrue(log.contains("HTTP 404 em models/x:generateContent"))
        assertTrue(log.contains("NOT_FOUND"))
        assertFalse(log.contains(chave))
    }

    // ---- Novas tentativas: só 503, 429 e timeout, no máximo 3 ----

    private val esperas = mutableListOf<Long>()

    private fun httpComTentativas(timeoutMs: Long = 5_000) = GeminiHttp(
        chave, server.url("/v1beta").toString(),
        registrar = { logs += it },
        esperasMs = listOf(10L, 20L, 40L),
        esperar = { esperas += it },
        timeoutMs = timeoutMs,
    )

    private fun responder(codigo: Int, corpo: String = "{}") =
        server.enqueue(MockResponse.Builder().code(codigo).body(corpo).build())

    @Test
    fun `503 seguido de 200 tem sucesso na segunda requisicao`() = runTest {
        responder(503)
        responder(200, """{"ok":true}""")

        val corpo = httpComTentativas().postJson("decisions", "{}")

        assertEquals("""{"ok":true}""", corpo)
        assertEquals(2, server.requestCount)
        assertEquals(listOf(10L), esperas)
    }

    @Test
    fun `429 tambem e repetido`() = runTest {
        responder(429)
        responder(200)

        httpComTentativas().postJson("decisions", "{}")

        assertEquals(2, server.requestCount)
    }

    @Test
    fun `quatro 503 seguidos esgotam as 3 novas tentativas`() = runTest {
        repeat(4) { responder(503) }

        val e = runCatching { httpComTentativas().postJson("decisions", "{}") }.exceptionOrNull()

        assertTrue(e is FalhaHttp)
        assertEquals(503, (e as FalhaHttp).codigo)
        assertEquals(4, server.requestCount)
        assertEquals(listOf(10L, 20L, 40L), esperas)
    }

    @Test
    fun `404 e outros 4xx falham sem nova tentativa`() = runTest {
        for (codigo in listOf(400, 401, 403, 404)) {
            responder(codigo)
            val e = runCatching { httpComTentativas().postJson("decisions", "{}") }.exceptionOrNull()
            assertEquals(codigo, (e as FalhaHttp).codigo)
        }
        assertEquals(4, server.requestCount)
        assertTrue(esperas.isEmpty())
    }

    @Test
    fun `500 falha sem nova tentativa`() = runTest {
        responder(500)

        val e = runCatching { httpComTentativas().postJson("decisions", "{}") }.exceptionOrNull()

        assertEquals(500, (e as FalhaHttp).codigo)
        assertEquals(1, server.requestCount)
    }

    private fun responderLento(segundos: Long = 2) = server.enqueue(
        MockResponse.Builder().code(200).body("{}")
            .headersDelay(segundos, TimeUnit.SECONDS).build()
    )

    @Test
    fun `timeout e repetido uma vez`() = runTest {
        responderLento()
        responder(200, """{"ok":true}""")

        val corpo = httpComTentativas(timeoutMs = 300).postJson("decisions", "{}")

        assertEquals("""{"ok":true}""", corpo)
        assertEquals(2, server.requestCount)
        assertTrue(logs.any { it.contains("Nova tentativa 1/3") && it.contains("timeout") })
    }

    @Test
    fun `segundo timeout falha sem nova tentativa`() = runTest {
        responderLento()
        responderLento()
        responder(200) // não deve ser alcançado

        val e = runCatching {
            httpComTentativas(timeoutMs = 300).postJson("decisions", "{}")
        }.exceptionOrNull()

        assertTrue(e is java.io.InterruptedIOException)
        assertEquals(2, server.requestCount)
        assertEquals(listOf(10L), esperas)
    }

    @Test
    fun `timeout seguido de 503 ainda usa as tentativas restantes`() = runTest {
        responderLento()
        responder(503)
        responder(200, """{"ok":true}""")

        val corpo = httpComTentativas(timeoutMs = 300).postJson("decisions", "{}")

        assertEquals("""{"ok":true}""", corpo)
        assertEquals(3, server.requestCount)
        assertEquals(listOf(10L, 20L), esperas)
    }

    @Test
    fun `429 de cota diaria falha na hora`() = runTest {
        responder(
            429,
            """{"error":{"code":429,"message":"You exceeded your current quota. Quota exceeded for metric: generate_content_free_tier_requests, limit: 20, description: Generate content requests per day limit exceeded","status":"RESOURCE_EXHAUSTED"}}""",
        )

        val e = runCatching { httpComTentativas().postJson("decisions", "{}") }.exceptionOrNull()

        assertEquals(429, (e as FalhaHttp).codigo)
        assertTrue(e.cotaDiaria)
        assertEquals(1, server.requestCount)
        assertTrue(esperas.isEmpty())
    }

    @Test
    fun `429 de limite por minuto e repetido`() = runTest {
        responder(
            429,
            """{"error":{"code":429,"message":"Quota exceeded for metric: generate_content_free_tier_requests, quotaId: GenerateRequestsPerMinutePerProjectPerModel-FreeTier","status":"RESOURCE_EXHAUSTED"}}""",
        )
        responder(200)

        httpComTentativas().postJson("decisions", "{}")

        assertEquals(2, server.requestCount)
    }

    @Test
    fun `cotaDiaria reconhece per day e PerDay`() {
        assertTrue(cotaDiaria("Generate content requests per day limit exceeded"))
        assertTrue(cotaDiaria("quotaId: GenerateRequestsPerDayPerProjectPerModel-FreeTier"))
        assertFalse(cotaDiaria("quotaId: GenerateRequestsPerMinutePerProjectPerModel-FreeTier"))
    }

    @Test
    fun `mascararChave remove a chave e qualquer chave AIza`() {
        val outra = "AIza" + "B".repeat(35)
        val texto = "a=$chave b=$outra fim"

        val mascarado = mascararChave(texto, chave)

        assertFalse(mascarado.contains(chave))
        assertFalse(mascarado.contains(outra))
        assertEquals("a=*** b=*** fim", mascarado)
    }

    @Test
    fun `mascararChave com chave vazia nao altera o texto comum`() {
        assertEquals("HTTP 500 em decisions", mascararChave("HTTP 500 em decisions", ""))
    }
}
