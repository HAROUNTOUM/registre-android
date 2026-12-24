package dz.estin.registre.core.network

import java.util.concurrent.TimeUnit
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@OptIn(ExperimentalSerializationApi::class)
val ApiJson = Json {
    ignoreUnknownKeys = true
    namingStrategy = JsonNamingStrategy.SnakeCase
}

/** Where requests go and with which token; read again for each request because the user may change server. */
data class Connection(val serverUrl: String, val token: String?)

private class ConnectionInterceptor(private val connection: () -> Connection?) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val target = connection() ?: throw java.io.IOException("Session not loaded yet")
        val server = target.serverUrl.toHttpUrl()
        val original = chain.request()
        val url = original.url.newBuilder().scheme(server.scheme).host(server.host).port(server.port).build()
        val request = original.newBuilder().url(url).header("Accept", "application/json")
        target.token?.let { request.header("Authorization", "Bearer $it") }
        return chain.proceed(request.build())
    }
}

fun createApi(connection: () -> Connection?): RegistreApi {
    val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS) // photos over a slow mobile network
        .followRedirects(false) // the API never redirects: the token must not follow one elsewhere
        .addInterceptor(ConnectionInterceptor(connection))
        .build()
    return Retrofit.Builder()
        .baseUrl("https://server.invalid/api/v1/") // replaced by the interceptor
        .client(client)
        .addConverterFactory(ApiJson.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(RegistreApi::class.java)
}
