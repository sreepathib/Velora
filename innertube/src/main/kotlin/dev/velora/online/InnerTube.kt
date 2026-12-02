package dev.velora.online

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import moe.rukamori.archivetune.innertube.models.Context
import moe.rukamori.archivetune.innertube.models.ResponseContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** One provider-issued visitor session per configured client revision. */
internal class InnerTube(private val version: String, private val http: OkHttpClient) {
    private val gson = Gson()
    @Volatile private var visitor: String? = null

    fun context(): Context {
        if (version.isBlank()) throw IOException("YouTube Music access is not configured for this build")
        return Context(Context.Client("WEB_REMIX", version, "en", visitor))
    }

    fun post(endpoint: String, body: Any, searchContinuation: String? = null): JsonObject {
        val url = "https://music.youtube.com/youtubei/v1/$endpoint".toHttpUrl().newBuilder()
        if (searchContinuation != null) {
            url.addQueryParameter("continuation", searchContinuation)
            url.addQueryParameter("ctoken", searchContinuation)
        }
        val request = Request.Builder()
            .url(url.build())
            .post(gson.toJson(body).toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("YouTube Music returned HTTP ${response.code}")
            val source = response.body?.source() ?: throw IOException("Empty YouTube Music response")
            if (source.request(2L * 1024 * 1024 + 1)) throw IOException("Provider response exceeds size limit")
            val data = try {
                JsonParser.parseString(source.readUtf8()).asJsonObject
            } catch (e: RuntimeException) {
                throw IOException("Invalid YouTube Music response", e)
            }
            if (data["error"]?.isJsonNull == false) throw IOException("YouTube Music rejected the request")
            data.obj("responseContext")?.let {
                val context = try {
                    gson.fromJson(it, ResponseContext::class.java)
                } catch (e: JsonParseException) {
                    throw IOException("Invalid provider session", e)
                }
                context.visitorData?.takeIf { value -> value.length in 1..8192 }?.let { value -> visitor = value }
            }
            return data
        }
    }

    companion object {
        fun client(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .build()
    }
}
