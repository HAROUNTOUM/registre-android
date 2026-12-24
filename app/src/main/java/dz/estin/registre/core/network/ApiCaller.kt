package dz.estin.registre.core.network

import dz.estin.registre.core.session.SessionStore
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

sealed interface ApiError {
    /** Refused by the server, with a message written for the user. */
    data class Refused(val code: String, val message: String) : ApiError
    data object Offline : ApiError
    /** The address answers, but not as a Registre server: wrong address, or a server without the mobile API. */
    data object NotRegistre : ApiError
    data object Server : ApiError
}

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Failure(val error: ApiError) : ApiResult<Nothing>
}

/** Runs API calls: turns every failure into an [ApiError] and signs out when the token is refused. */
class ApiCaller(private val api: RegistreApi, private val sessions: SessionStore) {

    suspend fun <T> call(block: suspend RegistreApi.() -> T): ApiResult<T> {
        val token = sessions.state.value?.session?.token
        return try {
            ApiResult.Success(api.block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (e.code() == 401 && token != null) sessions.signOut(expectedToken = token)
            ApiResult.Failure(e.toApiError())
        } catch (_: IOException) {
            ApiResult.Failure(ApiError.Offline)
        } catch (_: SerializationException) {
            ApiResult.Failure(ApiError.NotRegistre)
        }
    }

    private fun HttpException.toApiError(): ApiError {
        val body = response()?.errorBody()?.string().orEmpty()
        val envelope = runCatching { ApiJson.decodeFromString<ErrorEnvelope>(body) }.getOrNull()
        return when {
            envelope != null -> ApiError.Refused(envelope.error.code, envelope.error.message)
            code() >= 500 -> ApiError.Server
            else -> ApiError.NotRegistre
        }
    }
}
