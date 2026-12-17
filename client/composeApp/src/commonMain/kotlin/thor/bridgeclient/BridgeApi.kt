package thor.bridgeclient

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val REQUEST_TIMEOUT_MS = 18_000L
private const val API_PATH = "/api"
private const val HTTP_PREFIX = "http://"
private const val HOST_LABEL = "[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?"
private val ServerEndpointPattern = Regex("""($HOST_LABEL(?:\.$HOST_LABEL)*\.?|\[[0-9A-Fa-f:.]*:[0-9A-Fa-f:.]*\]):([0-9]+)""")
const val SERVER_PREFERENCE_KEY: String = "server"

fun <T : HttpClientEngineConfig> bridgeHttpClient(
    engine: HttpClientEngineFactory<T>,
    configure: T.() -> Unit = {},
): HttpClient =
    HttpClient(engine) {
        engine(configure)
        followRedirects = false
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 4_000
            requestTimeoutMillis = REQUEST_TIMEOUT_MS
        }
    }

internal fun serverAddress(input: String): String? {
    val match: MatchResult = ServerEndpointPattern.matchEntire(input.trim()) ?: return null
    val host: String = match.groupValues[1]
    val port: Int = match.groupValues[2].toIntOrNull() ?: return null
    return if (port in 1..65535) "$HTTP_PREFIX$host:$port$API_PATH" else null
}

internal fun serverEndpoint(server: String): String {
    val url: Url = Url(server)
    val host: String = if (':' in url.host && !url.host.startsWith('[')) "[${url.host}]" else url.host
    return "$host:${url.port}"
}

internal fun configuredServerAddress(input: String): String? {
    serverAddress(input)?.let { return it }
    val value: String = input.trim().trimEnd('/')
    if ((!value.startsWith(HTTP_PREFIX) && !value.startsWith("https://")) || value.any { it.isWhitespace() || it in "?#@" }) {
        return null
    }
    val authority: String = value.substringAfter("://").substringBefore('/')
    if (authority.isBlank() || runCatching { Url(value).host }.getOrNull().isNullOrBlank()) return null
    return if ('/' in value.substringAfter("://")) value else "$value$API_PATH"
}

class ApiFailure(
    val status: Int,
) : Exception("HTTP $status")

@Serializable
private data class BoardRequest(
    val number: Int,
)

@Serializable
private data class EntryWriteResponse(
    val protocol: List<ScoredEntry>,
)

class BridgeApi(
    private val client: HttpClient,
) {
    suspend fun boards(server: String): List<Board> = client.get("$server/boards").checked().body()

    suspend fun createBoard(
        server: String,
        number: Int,
    ): Int = send("$server/boards", BoardRequest(number))

    suspend fun deleteBoard(
        server: String,
        boardId: Int,
    ) {
        client.delete("$server/boards/$boardId").checked()
    }

    suspend fun protocol(
        server: String,
        id: Int,
        scoring: ScoringMode,
    ): Protocol =
        coroutineScope {
            val board = async { client.get("$server/boards/$id").checked().body<Board>() }
            val entries =
                async {
                    client
                        .get("$server/boards/$id/entries/scores") { parameter("countType", scoring.name) }
                        .checked()
                        .body<List<ScoredEntry>>()
                }
            val players = async { client.get("$server/users").checked().body<List<Player>>() }
            Protocol(board.await(), entries.await(), players.await(), scoring)
        }

    suspend fun saveEntry(
        server: String,
        id: Int,
        player: String,
        entry: EntryRequest,
        scoring: ScoringMode,
    ): List<ScoredEntry> = send<EntryRequest, EntryWriteResponse>("$server/boards/$id/entries/$player/${scoring.writePath}", entry).protocol

    suspend fun deleteEntry(
        server: String,
        boardId: Int,
        entryId: String,
    ) {
        client.delete("$server/boards/$boardId/entries/$entryId").checked()
    }

    suspend fun analysis(
        server: String,
        id: Int,
    ): DealAnalysis? {
        val response: HttpResponse = client.get("$server/boards/$id/minimax")
        return if (response.status == HttpStatusCode.NotFound) null else response.checked().body()
    }

    suspend fun saveDeal(
        server: String,
        id: Int,
        deal: Deal,
    ): DealAnalysis = send("$server/boards/$id/deal", deal)

    suspend fun preview(
        server: String,
        deal: Deal,
    ): TrickTable = send("$server/minimax/preview", deal)

    fun close(): Unit = client.close()

    private suspend inline fun <reified Request, reified Result> send(
        url: String,
        request: Request,
    ): Result =
        client
            .post(url) {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.checked()
            .body()

    private fun HttpResponse.checked(): HttpResponse {
        if (!status.isSuccess()) throw ApiFailure(status.value)
        return this
    }
}
