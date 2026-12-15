package br.com.autocare.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Infraestrutura HTTP compartilhada pelos clientes Gemini (contracts/apis-externas.md).
 * A chave vem de quem constrói (BuildConfig.GEMINI_API_KEY) e nunca é registrada em log.
 */
class GeminiHttp(
    chave: String,
    private val baseUrl: String = BASE_URL,
) {
    val json = Json { ignoreUnknownKeys = true }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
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
    suspend fun postJson(caminho: String, corpo: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/" + caminho.trimStart('/'))
            .post(corpo.toRequestBody(TIPO_JSON.toMediaType()))
            .build()
        client.newCall(request).execute().use { resposta ->
            if (!resposta.isSuccessful) {
                throw IOException("HTTP ${resposta.code} em $caminho")
            }
            resposta.body.string()
        }
    }

    companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        private const val TIPO_JSON = "application/json"
    }
}
