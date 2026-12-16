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
public const val SERVER_PREFERENCE_KEY: String = "server"

public fun <T : HttpClientEngineConfig> bridgeHttpClient(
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

public fun serverAddress(input: String): String? {
    val value: String = input.trim().trimEnd('/')
    if ((!value.startsWith("http://") && !value.startsWith("https://")) || value.any { it.isWhitespace() || it in "?#@" }) {
        return null
    }
    val authority: String = value.substringAfter("://").substringBefore('/')
    if (authority.isBlank() || runCatching { Url(value).host }.getOrNull().isNullOrBlank()) return null
    return if ('/' in value.substringAfter("://")) value else "$value/api"
}

public class ApiFailure(
    public val status: Int,
) : Exception("HTTP $status")

@Serializable
private data class BoardRequest(
    public val number: Int,
)

@Serializable
private data class EntryWriteResponse(
    public val protocol: List<ScoredEntry>,
)

public class BridgeApi(
    private val client: HttpClient,
) {
    public suspend fun boards(server: String): List<Board> = client.get("$server/boards").checked().body()

    public suspend fun createBoard(
        server: String,
        number: Int,
    ): Int = send("$server/boards", BoardRequest(number))

    public suspend fun deleteBoard(
        server: String,
        boardId: Int,
    ) {
        client.delete("$server/boards/$boardId").checked()
    }

    public suspend fun protocol(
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

    public suspend fun saveEntry(
        server: String,
        id: Int,
        player: String,
        entry: EntryRequest,
        scoring: ScoringMode,
    ): List<ScoredEntry> = send<EntryRequest, EntryWriteResponse>("$server/boards/$id/entries/$player/${scoring.writePath}", entry).protocol

    public suspend fun deleteEntry(
        server: String,
        boardId: Int,
        entryId: String,
    ) {
        client.delete("$server/boards/$boardId/entries/$entryId").checked()
    }

    public suspend fun analysis(
        server: String,
        id: Int,
    ): DealAnalysis? {
        val response: HttpResponse = client.get("$server/boards/$id/minimax")
        return if (response.status == HttpStatusCode.NotFound) null else response.checked().body()
    }

    public suspend fun saveDeal(
        server: String,
        id: Int,
        deal: Deal,
    ): DealAnalysis = send("$server/boards/$id/deal", deal)

    public suspend fun preview(
        server: String,
        deal: Deal,
    ): TrickTable = send("$server/minimax/preview", deal)

    public fun close(): Unit = client.close()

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
