package br.com.autocare.data

import android.util.Log
import br.com.autocare.BuildConfig
import br.com.autocare.domain.FalhaHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit

/**
 * Infraestrutura HTTP compartilhada pelos clientes Gemini (contracts/apis-externas.md).
 * A chave vem de quem constrói (BuildConfig.GEMINI_API_KEY) e nunca é registrada em log:
 * headers não são logados e todo texto de log passa por [mascararChave].
 *
 * Prazo por tentativa: [timeoutMs] tanto no `callTimeout` quanto no `readTimeout` (o padrão de
 * leitura do OkHttp, 10 s, cortava antes).
 *
 * Novas tentativas (no máximo [esperasMs].size, esperando cada valor da lista antes):
 * - HTTP 503 e HTTP 429 de limite por minuto: até o máximo;
 * - timeout: no máximo [MAX_TENTATIVAS_TIMEOUT], porque cada tentativa pode consumir cota;
 * - HTTP 429 de cota diária, outros 4xx/5xx e outras falhas de rede: nenhuma.
 *
 * [registrar] recebe as mensagens de diagnóstico; o padrão escreve no logcat só em debug.
 * [esperar] e [timeoutMs] existem para os testes.
 */
class GeminiHttp(
    private val chave: String,
    private val baseUrl: String = BASE_URL,
    private val registrar: (String) -> Unit = ::registrarNoLogcat,
    private val esperasMs: List<Long> = ESPERAS_PADRAO_MS,
    private val esperar: suspend (Long) -> Unit = { delay(it) },
    timeoutMs: Long = TIMEOUT_PADRAO_MS,
) {
    init {
        require(esperasMs.size <= MAX_NOVAS_TENTATIVAS) {
            "No máximo $MAX_NOVAS_TENTATIVAS novas tentativas"
        }
    }

    val json = Json { ignoreUnknownKeys = true }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
        .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
        .addInterceptor(Interceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("x-goog-api-key", chave)
                    .header("Content-Type", TIPO_JSON)
                    .build()
            )
        })
        .build()

    /** POST de [corpo] (JSON) em [caminho] relativo à base; devolve o corpo da resposta. */
    suspend fun postJson(caminho: String, corpo: String): String {
        var novasTentativas = 0
        var tentativasTimeout = 0
        while (true) {
            try {
                return withContext(Dispatchers.IO) { executar(caminho, corpo) }
            } catch (e: IOException) {
                val timeout = e is InterruptedIOException
                val repetir = novasTentativas < esperasMs.size && when {
                    e is FalhaHttp -> !e.cotaDiaria && (e.codigo == 503 || e.codigo == 429)
                    timeout -> tentativasTimeout < MAX_TENTATIVAS_TIMEOUT
                    else -> false
                }
                if (!repetir) throw e
                val espera = esperasMs[novasTentativas]
                novasTentativas++
                if (timeout) tentativasTimeout++
                registrar(
                    "Nova tentativa $novasTentativas/${esperasMs.size} em $caminho " +
                        "após ${descrever(e)}, esperando $espera ms"
                )
                esperar(espera)
            }
        }
    }

    private fun executar(caminho: String, corpo: String): String {
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/" + caminho.trimStart('/'))
            .post(corpo.toRequestBody(TIPO_JSON.toMediaType()))
            .build()
        val resposta = try {
            client.newCall(request).execute()
        } catch (e: IOException) {
            registrar(
                mascararChave(
                    "Falha de rede em $caminho: ${e::class.java.simpleName}: ${e.message}", chave,
                )
            )
            throw e
        }
        resposta.use {
            if (!it.isSuccessful) {
                val erro = it.body.string()
                registrar(
                    mascararChave("HTTP ${it.code} em $caminho: ${erro.take(LIMITE_CORPO_LOG)}", chave)
                )
                throw FalhaHttp(it.code, caminho, cotaDiaria = it.code == 429 && cotaDiaria(erro))
            }
            return it.body.string()
        }
    }

    private fun descrever(e: IOException): String =
        if (e is FalhaHttp) "HTTP ${e.codigo}" else "timeout"

    companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        const val TAG = "AutoCare/HTTP"
        const val MAX_NOVAS_TENTATIVAS = 3
        const val MAX_TENTATIVAS_TIMEOUT = 1
        val ESPERAS_PADRAO_MS = listOf(1_000L, 2_000L, 4_000L)
        const val TIMEOUT_PADRAO_MS = 15_000L
        private const val TIPO_JSON = "application/json"
        private const val LIMITE_CORPO_LOG = 500
    }
}

/**
 * O 429 da Gemini API traz a métrica e a descrição da cota na mensagem, por exemplo
 * "Generate content requests per day limit exceeded" ou um id de cota terminado em "PerDay".
 */
internal fun cotaDiaria(corpoErro: String): Boolean =
    corpoErro.contains("per day", ignoreCase = true) || corpoErro.contains("PerDay")

private val PADRAO_CHAVE_GOOGLE = Regex("AIza[0-9A-Za-z_-]{20,}")

/** Troca a [chave] e qualquer chave no formato `AIza…` por `***` antes de registrar [texto]. */
fun mascararChave(texto: String, chave: String): String {
    var r = texto
    if (chave.isNotBlank()) r = r.replace(chave, "***")
    return r.replace(PADRAO_CHAVE_GOOGLE, "***")
}

private fun registrarNoLogcat(mensagem: String) {
    if (BuildConfig.DEBUG) Log.w(GeminiHttp.TAG, mensagem)
}
