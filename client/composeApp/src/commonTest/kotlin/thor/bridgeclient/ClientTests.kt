package thor.bridgeclient

import androidx.compose.ui.text.AnnotatedString
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val SERVER = "http://localhost:8080/api"
private const val BOARDS_PATH = "/api/boards"
private const val USERS_PATH = "/api/users"
private const val UNEXPECTED_ROUTE = "Unexpected route:"
private val JsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
private val ValidDeal = Deal("AQ95.Q852.KQ4.Q4", "KT4.J3.T9653.A97", "876.AKT97.AJ8.J5", "J32.64.72.KT8632")

class ClientTests {
    @Test
    fun highlightsDuplicateInBothHands() {
        val deal: Deal = ValidDeal.copy(east = "AT4.J3.T9653.A97")

        val errors: Map<Direction, String> = deal.errors()

        assertEquals(setOf(Direction.N, Direction.E), errors.keys)
        assertTrue(ValidDeal.errors().isEmpty())
    }

    @Test
    fun encodesTenAndSignedResultForTheExistingApi() {
        val draft = EntryDraft(playerId = "player", level = 4, strain = Strain.S, lead = "ct", result = "+1")

        val request: EntryRequest? = draft.request()

        assertEquals(EntryRequest("4S", "N", "c10", 1), request)
        assertEquals(EntryRequest("pass", result = 0), draft.copy(passed = true).request())
    }

    @Test
    fun opensAnEntryWithTheLowercaseDirectionReturnedByRest() {
        val entry = Entry("entry", Player("player", "Иван", "Соколов"), "4S", "n", "c10", 1, 450)

        val draft: EntryDraft = EntryDraft.from(entry)

        assertEquals(Direction.N, draft.declarer)
        assertTrue(draft.request()?.matches(entry) == true)
        assertEquals(Direction.W, Direction.fromWire("w"))
    }

    @Test
    fun displaysAnExactResultAsEqualsAndSendsZero() {
        val entry = Entry("entry", Player("player", "Иван", "Соколов"), "4S", "N", null, 0, 420)

        val draft: EntryDraft = EntryDraft.from(entry)

        assertEquals("=", draft.result)
        assertEquals(0, draft.request()?.result)
        assertEquals(0, draft.copy(result = "0").request()?.result)
        assertEquals("Допустимо от -13 до =", draft.copy(level = 7, result = "+1").resultError)
    }

    @Test
    fun preservesLeadOffsetsWhenDisplayingASuitSymbol() {
        val lead = AnnotatedString(" c10")

        val transformed = LeadNotation.filter(lead)

        assertEquals(" ♣\uFE0E10", transformed.text.text)
        assertEquals(
            1,
            transformed.text.spanStyles
                .single()
                .start,
        )
        for (index in 0..lead.length) {
            val displayed: Int = transformed.offsetMapping.originalToTransformed(index)
            assertEquals(index, transformed.offsetMapping.transformedToOriginal(displayed))
        }
    }

    @Test
    fun decodesKnownAndUnknownCalculationErrors() {
        // Arrange
        val knownResponse = """{"status":"FAILED","error":"TIMEOUT"}"""
        val unknownResponse = """{"status":"FAILED","error":"NEW_ERROR"}"""

        // Act
        val known: DealAnalysis = Json.decodeFromString(knownResponse)
        val unknown: DealAnalysis = Json.decodeFromString(unknownResponse)

        // Assert
        assertEquals(CalculationError.TIMEOUT, known.error)
        assertEquals(AnalysisStatus.FAILED, unknown.status)
        assertNull(unknown.error)
    }

    @Test
    fun distinguishesMissingDealAndPreviewTimeout(): Unit =
        runTest {
            val client =
                BridgeApi(
                    bridgeHttpClient(MockEngine) {
                        addHandler { request ->
                            when (request.url.encodedPath) {
                                "/api/boards/1/minimax" -> respond("{}", HttpStatusCode.NotFound, JsonHeaders)
                                "/api/minimax/preview" -> respond("{}", HttpStatusCode.GatewayTimeout, JsonHeaders)
                                else -> error("$UNEXPECTED_ROUTE ${request.url}")
                            }
                        }
                    },
                )

            try {
                val analysis: DealAnalysis? = client.analysis(SERVER, 1)
                val failure: ApiFailure = assertFailsWith<ApiFailure> { client.preview(SERVER, ValidDeal) }

                assertNull(analysis)
                assertEquals(504, failure.status)
            } finally {
                client.close()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun verifiesAnUnconfirmedCreateByReadingWithoutSendingItTwice(): Unit =
        runTest {
            val testDispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(testDispatcher)
            val requests: MutableList<HttpMethod> = mutableListOf()
            val saved = """{"id":1,"number":12,"dealer":"W","vulnerable":"NS"}"""
            val client =
                BridgeApi(
                    bridgeHttpClient(MockEngine) {
                        dispatcher = testDispatcher
                        addHandler { request ->
                            when (request.url.encodedPath) {
                                BOARDS_PATH -> {
                                    requests.add(request.method)
                                    if (request.method == HttpMethod.Post) {
                                        respond("{}", HttpStatusCode.GatewayTimeout, JsonHeaders)
                                    } else {
                                        respond(if (HttpMethod.Post in requests) "[$saved]" else "[]", headers = JsonHeaders)
                                    }
                                }

                                "/api/boards/1" -> {
                                    respond(saved, headers = JsonHeaders)
                                }

                                "/api/boards/1/entries/scores", USERS_PATH -> {
                                    respond("[]", headers = JsonHeaders)
                                }

                                else -> {
                                    error("$UNEXPECTED_ROUTE ${request.url}")
                                }
                            }
                        }
                    },
                )

            try {
                val model = BridgeViewModel(client, SERVER) {}
                advanceUntilIdle()
                model.newBoard()
                model.editBoardNumber("12")

                model.saveBoard()
                model.saveBoard()
                advanceUntilIdle()
                assertTrue(assertIs<Form.NewBoard>(model.state.value.form).verify)
                model.verifyBoard()
                advanceUntilIdle()

                assertEquals(listOf(HttpMethod.Get, HttpMethod.Post, HttpMethod.Get), requests)
                assertEquals(1, assertIs<Page.Scorecard>(model.state.value.page).board.id)
            } finally {
                client.close()
                Dispatchers.resetMain()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun showsServerScoresForAllEntriesAfterRefreshAndReopen(): Unit =
        runTest {
            // Arrange
            val testDispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(testDispatcher)
            val board = Board(1, 1, "N", "NONE")
            val first = Entry("1", Player("1", "Анна", "Иванова"), "4S", "N", result = 1, points = 450)
            val second = Entry("2", Player("2", "Борис", "Петров"), "3S", "N", result = 1, points = 170)
            val mp: List<ScoredEntry> = listOf(ScoredEntry(first, 100.0), ScoredEntry(second, 0.0))
            val imps: List<ScoredEntry> = listOf(ScoredEntry(first, 4.0), ScoredEntry(second, -4.0))
            val modes: MutableList<String> = mutableListOf()
            val client =
                BridgeApi(
                    bridgeHttpClient(MockEngine) {
                        dispatcher = testDispatcher
                        addHandler { request ->
                            val body: String =
                                when (request.url.encodedPath) {
                                    BOARDS_PATH -> {
                                        Json.encodeToString(listOf(board))
                                    }

                                    "/api/boards/1" -> {
                                        Json.encodeToString(board)
                                    }

                                    USERS_PATH -> {
                                        Json.encodeToString(listOf(first.writer, second.writer))
                                    }

                                    "/api/boards/1/entries/scores" -> {
                                        val mode: String = requireNotNull(request.url.parameters["countType"])
                                        modes.add(mode)
                                        Json.encodeToString(if (mode == "IMP") imps else mp)
                                    }

                                    else -> {
                                        error("$UNEXPECTED_ROUTE ${request.url}")
                                    }
                                }
                            respond(body, headers = JsonHeaders)
                        }
                    },
                )

            try {
                val model = BridgeViewModel(client, SERVER) {}
                advanceUntilIdle()

                // Act
                model.openBoard(board)
                advanceUntilIdle()
                val opened: Protocol? = assertIs<Page.Scorecard>(model.state.value.page).load.value
                model.selectScoring(ScoringMode.IMP)
                advanceUntilIdle()
                val switched: Protocol? = assertIs<Page.Scorecard>(model.state.value.page).load.value
                model.refreshProtocol()
                advanceUntilIdle()
                val refreshed: Protocol? = assertIs<Page.Scorecard>(model.state.value.page).load.value
                model.back()
                model.openBoard(board)
                advanceUntilIdle()
                val reopened: Protocol? = assertIs<Page.Scorecard>(model.state.value.page).load.value

                // Assert
                assertEquals(listOf("MP", "IMP", "IMP", "IMP"), modes)
                assertEquals(ScoringMode.MP, opened?.scoring)
                assertEquals(mp, opened?.entries)
                assertEquals(ScoringMode.IMP, switched?.scoring)
                assertEquals(imps, switched?.entries)
                assertEquals(switched, refreshed)
                assertEquals(switched, reopened)
            } finally {
                client.close()
                Dispatchers.resetMain()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun confirmsDeletionAndRefreshesTheProtocolAndBoardList(): Unit =
        runTest {
            // Arrange
            val testDispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(testDispatcher)
            val board = Board(1, 1, "N", "-")
            val first = Entry("1", Player("1", "Анна", "Иванова"), "4S", "N", result = 1, points = 450)
            val second = Entry("2", Player("2", "Борис", "Петров"), "3S", "N", result = 1, points = 170)
            val original: List<ScoredEntry> = listOf(ScoredEntry(first, 100.0), ScoredEntry(second, 0.0))
            val remaining: List<ScoredEntry> = listOf(ScoredEntry(first, 50.0))
            val boardPath = "/api/boards/1"
            val entryPath = "$boardPath/entries/${second.id}"
            val deletions: MutableList<String> = mutableListOf()
            val client =
                BridgeApi(
                    bridgeHttpClient(MockEngine) {
                        dispatcher = testDispatcher
                        addHandler { request ->
                            val path: String = request.url.encodedPath
                            if (request.method == HttpMethod.Delete) {
                                check(path == entryPath || path == boardPath) { "Unexpected DELETE: $path" }
                                deletions.add(path)
                                val status: HttpStatusCode =
                                    if (deletions.size == 1) HttpStatusCode.ServiceUnavailable else HttpStatusCode.NoContent
                                return@addHandler respond("", status, JsonHeaders)
                            }

                            val body: String =
                                when (path) {
                                    BOARDS_PATH -> Json.encodeToString(if (boardPath in deletions) emptyList() else listOf(board))
                                    boardPath -> Json.encodeToString(board)
                                    USERS_PATH -> Json.encodeToString(listOf(first.writer, second.writer))
                                    "$boardPath/entries/scores" -> Json.encodeToString(if (deletions.size >= 2) remaining else original)
                                    else -> error("$UNEXPECTED_ROUTE ${request.url}")
                                }
                            respond(body, headers = JsonHeaders)
                        }
                    },
                )

            try {
                val model = BridgeViewModel(client, SERVER) {}
                advanceUntilIdle()
                model.openBoard(board)
                advanceUntilIdle()

                // Act
                model.requestDeletion(second)
                model.back()
                model.deleteConfirmed()
                advanceUntilIdle()
                val requestsAfterCancel: List<String> = deletions.toList()
                model.requestDeletion(second)
                model.deleteConfirmed()
                model.deleteConfirmed()
                advanceUntilIdle()
                val failedForm: Form? = model.state.value.form
                val afterFailure: Page = model.state.value.page
                model.deleteConfirmed()
                advanceUntilIdle()
                val afterEntryDeletion: Page = model.state.value.page
                model.requestDeletion()
                val boardConfirmation: Form? = model.state.value.form
                model.deleteConfirmed()
                advanceUntilIdle()

                // Assert
                assertTrue(requestsAfterCancel.isEmpty())
                assertTrue(assertIs<Form.Delete>(failedForm).error.orEmpty().isNotBlank())
                assertEquals(original, assertIs<Page.Scorecard>(afterFailure).load.value?.entries)
                assertEquals(remaining, assertIs<Page.Scorecard>(afterEntryDeletion).load.value?.entries)
                assertNull(assertIs<Form.Delete>(boardConfirmation).entry)
                assertTrue(assertIs<Page.Boards>(model.state.value.page).load.value?.isEmpty() == true)
                assertNull(model.state.value.form)
                assertEquals(listOf(entryPath, entryPath, boardPath), deletions)
            } finally {
                client.close()
                Dispatchers.resetMain()
            }
        }
}
