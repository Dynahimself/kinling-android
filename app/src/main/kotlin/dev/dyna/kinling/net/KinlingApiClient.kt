package dev.dyna.kinling.net

import java.io.IOException
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class ApiError(
    val status: Int,
    val code: String,
    val detail: String,
    cause: Throwable? = null,
    /** What it would have cost and what's in the jar, for `insufficient_coins`. */
    val required: Int? = null,
    val balance: Int? = null,
    /** False only when nothing was written, so the server can't have acted on it. */
    val sent: Boolean = true,
) : IOException(detail, cause)

/** Asked right before a request is written, on OkHttp's thread. Saying no keeps it from being sent at all. */
private class Gate(private val claim: () -> Boolean) {
    @Volatile var passed = false
        private set

    fun pass() {
        if (!claim()) throw IOException("Somebody else is already sending this.")
        passed = true
    }
}

/** The address each server last answered on. */
private val answering = ConcurrentHashMap<String, InetAddress>()

// Runs once there's a working connection. Until then every failure, even a timeout, is harmless.
private val doorway = Interceptor { chain ->
    chain.connection()?.route()?.socketAddress?.address?.let { answering[chain.request().url.host] = it }
    chain.request().tag(Gate::class.java)?.pass()
    chain.proceed(chain.request())
}

fun normalizeUrl(input: String): String {
    val trimmed = input.trim().trimEnd('/')
    val address = if ("://" in trimmed) trimmed else "http://$trimmed"
    val url = address.toHttpUrlOrNull()
    if (
        url == null ||
            url.username.isNotEmpty() ||
            url.password.isNotEmpty() ||
            url.query != null ||
            url.fragment != null ||
            '\\' in trimmed ||
            trimmed.any { it.isWhitespace() }
    ) {
        throw ApiError(0, "invalid_url", "Enter your server address, including its port if needed.")
    }
    return url.toString().trimEnd('/').removeSuffix("/api/v1")
}

internal val transport =
    OkHttpClient.Builder()
        .connectionPool(ConnectionPool(5, 3, TimeUnit.SECONDS))
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .followRedirects(false)
        .retryOnConnectionFailure(false)
        .build()

class KinlingApiClient(
    server: String,
    private val token: String? = null,
    http: OkHttpClient = transport,
) {
    // The server hangs up on a quiet connection after a few seconds. Only the next request finds out, and looking twice harms nobody.
    internal val readHttp = http.newBuilder().addNetworkInterceptor(doorway).retryOnConnectionFailure(true).build()

    // Whatever changes something is sent once, because a lost reply may still have paid, fed or hatched. So it never
    // borrows a connection that was lying around: that may be dead already, which shows only after the claim is made.
    private val http = http.newBuilder()
        .connectionPool(ConnectionPool(0, 1, TimeUnit.NANOSECONDS))
        // Without retries only a name's first address is tried, and a server may not listen on that one. Looks know better.
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                val last = answering[hostname]
                return http.dns.lookup(hostname).sortedBy { it != last }
            }
        })
        .addNetworkInterceptor(doorway)
        .retryOnConnectionFailure(false)
        .build()
    private val base = normalizeUrl(server) + "/api/v1"

    // Care has already been applied when the server starts composing its reply.
    internal val careHttp = this.http.newBuilder()
        .readTimeout(75, TimeUnit.SECONDS)
        .callTimeout(95, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .build()

    private fun id(value: String): String {
        require(value.isNotBlank() && value != "." && value != "..")
        return HttpUrl.Builder()
            .scheme("http")
            .host("localhost")
            .addPathSegment(value)
            .build()
            .encodedPath
            .drop(1)
    }

    private suspend fun <T> request(
        path: String,
        read: (JSONObject) -> T,
        method: String = "GET",
        body: JSONObject? = null,
        public: Boolean = false,
        params: Map<String, String?> = emptyMap(),
        claim: () -> Boolean = { true },
    ): T {
        val gate = Gate(claim)
        val url = (base + path).toHttpUrlOrNull()!!.newBuilder()
        for ((key, value) in params) if (value != null) url.addQueryParameter(key, value)
        val builder =
            Request.Builder()
                .url(url.build())
                .tag(Gate::class.java, gate)
                .method(method, body?.toString()?.toRequestBody("application/json".toMediaType()))
        if (!public)
            builder.header(
                "Authorization",
                "Bearer ${token ?: throw ApiError(401, "no_session", "Please sign in again.")}",
            )
        // Nobody will use this connection again, so the server needn't keep it either.
        if (method != "GET") builder.header("Connection", "close")
        val care = path.endsWith("/interact") || path.endsWith("/hatch")
        val client = if (method == "GET") readHttp else if (care) careHttp else http
        val call = client.newCall(builder.build())
        if (public) call.timeout().timeout(12, TimeUnit.SECONDS)
        return suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        continuation.resumeWithException(
                            ApiError(
                                0,
                                "unreachable",
                                "Couldn’t reach your household. Check the address and connection.",
                                e,
                                sent = gate.passed,
                            )
                        )
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.use {
                            try {
                                val text = it.body?.string().orEmpty()
                                if (!it.isSuccessful) throw httpError(it.code, text)
                                continuation.resume(read(JSONObject(text)))
                            } catch (e: Exception) {
                                continuation.resumeWithException(
                                    e as? ApiError
                                        ?: ApiError(
                                            it.code,
                                            "invalid_response",
                                            "We couldn’t read that reply. Check your Kinling server version.",
                                            e,
                                        )
                                )
                            }
                        }
                    }
                }
            )
        }
    }

    private fun httpError(status: Int, body: String): ApiError {
        val error = runCatching { JSONObject(body) }.getOrNull()
        val code =
            if (error != null && !error.isNull("code")) error.optString("code") else null
        val message =
            when (val detail = error?.opt("detail")) {
                is String -> detail
                is JSONArray -> detail.optJSONObject(0)?.opt("msg") as? String
                else -> null
            }
        return ApiError(
            status,
            code?.takeIf { it.isNotBlank() } ?: "http_error",
            message?.takeIf { it.isNotBlank() } ?: "Server returned $status. Please try again.",
            required = (error?.opt("required") as? Number)?.toInt(),
            balance = (error?.opt("balance") as? Number)?.toInt(),
        )
    }

    private fun ok(json: JSONObject) = json.getBoolean("ok")

    suspend fun health() = request("/health", Wire::health, public = true)

    suspend fun verify(password: String) =
        request(
            "/auth/verify",
            Wire::verified,
            "POST",
            JSONObject().put("password", password),
            true,
        )

    suspend fun session(
        password: String,
        parentId: String? = null,
        create: ParentFields? = null,
    ): Session {
        require((parentId == null) != (create == null))
        return request(
            "/auth/session",
            Wire::session,
            "POST",
            JSONObject()
                .put("password", password)
                .put("parent_id", parentId)
                .put("create_parent", create?.json()),
            true,
        )
    }

    suspend fun logout() = request("/auth/logout", ::ok, "POST", JSONObject())

    suspend fun parents() = request("/parents", Wire::parents)

    suspend fun updateParent(fields: ParentFields) =
        request("/parents/me", Wire::parent, "PATCH", fields.json())

    suspend fun kids() = request("/kids", Wire::nursery)

    suspend fun adopt(fields: Adopt) = request("/kids", Wire::adoption, "POST", fields.json())

    suspend fun kid(kidId: String) = request("/kids/${id(kidId)}", Wire::detail)

    suspend fun updateKid(kidId: String, fields: KidPatch) =
        request("/kids/${id(kidId)}", Wire::detail, "PATCH", fields.json())

    suspend fun hatch(kidId: String) =
        request("/kids/${id(kidId)}/hatch", Wire::interaction, "POST", JSONObject())

    suspend fun archive(kidId: String) = request("/kids/${id(kidId)}", ::ok, "DELETE")

    // The server defines the catalog keys and option shapes dynamically.
    suspend fun catalog() = request("/catalog", { it })

    suspend fun interact(kidId: String, fields: Interaction, claim: () -> Boolean = { true }) =
        request("/kids/${id(kidId)}/interact", Wire::interaction, "POST", fields.json(), claim = claim)

    suspend fun memories(kidId: String) = request("/kids/${id(kidId)}/memories", Wire::memories)

    suspend fun addMemory(kidId: String, fields: MemoryFields) =
        request("/kids/${id(kidId)}/memories", Wire::memory, "POST", fields.json())

    suspend fun updateMemory(kidId: String, memoryId: String, fields: MemoryFields) =
        request("/kids/${id(kidId)}/memories/${id(memoryId)}", Wire::memory, "PATCH", fields.json())

    suspend fun deleteMemory(kidId: String, memoryId: String) =
        request("/kids/${id(kidId)}/memories/${id(memoryId)}", ::ok, "DELETE")

    /** New in 1.1. An older server answers 404. */
    suspend fun world(kidId: String) = request("/kids/${id(kidId)}/world", Wire::world)

    /** Whatever is left out stays as it is. */
    suspend fun updatePromise(
        kidId: String,
        promiseId: String,
        status: PromiseStatus? = null,
        note: String? = null,
    ) =
        request(
            "/kids/${id(kidId)}/promises/${id(promiseId)}",
            Wire::promise,
            "PATCH",
            JSONObject().put("status", status?.name).put("note", note),
        )

    suspend fun deletePromise(kidId: String, promiseId: String) =
        request("/kids/${id(kidId)}/promises/${id(promiseId)}", ::ok, "DELETE")

    suspend fun deleteKeepsake(kidId: String, keepsakeId: String) =
        request("/kids/${id(kidId)}/keepsakes/${id(keepsakeId)}", ::ok, "DELETE")

    suspend fun notes(kidId: String) =
        request("/kids/${id(kidId)}/notes", { it.list("notes", Wire::note) })

    suspend fun readNote(kidId: String, noteId: String) =
        request("/kids/${id(kidId)}/notes/${id(noteId)}/read", ::ok, "POST", JSONObject())

    suspend fun journal(kidId: String, limit: Int = 40, beforeId: String? = null) =
        request(
            "/kids/${id(kidId)}/journal",
            Wire::journal,
            params = mapOf("limit" to limit.toString(), "before_id" to beforeId),
        )

    /** New in 1.2, like [earn]. An older server answers 404. */
    suspend fun wallet() = request("/wallet", Wire::wallet)

    /** [claim] is asked at the last moment before sending, when it's still certain that nothing was paid. */
    suspend fun earn(run: EarnRequest, claim: () -> Boolean = { true }) =
        request("/wallet/earn", Wire::earned, "POST", run.json(), claim = claim)

    suspend fun widget(kidId: String? = null) =
        request("/widget", Wire::widget, params = mapOf("kid_id" to kidId))
}
