package thor.bridge_tournament

import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType.APPLICATION_JSON
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.annotation.DirtiesContext
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.kafka.KafkaContainer
import org.testcontainers.postgresql.PostgreSQLContainer
import thor.bridge_tournament.core.minimax.AnalysisStatus
import thor.bridge_tournament.core.minimax.SavedDealRepository
import thor.bridgeminimax.contracts.CalculationError
import thor.bridgeminimax.contracts.CalculationFinished
import thor.bridgeminimax.contracts.CalculationRequested
import thor.bridgeminimax.contracts.Deal
import thor.bridgeminimax.contracts.MinimaxTable
import thor.bridgeminimax.contracts.TrickCounts
import tools.jackson.databind.ObjectMapper
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val API_CONTEXT_PATH = "/api"

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class MinimaxFlowTests
    @Autowired
    constructor(
        private val mvc: MockMvc,
        private val json: ObjectMapper,
        private val deals: SavedDealRepository,
        private val jdbc: JdbcClient,
    ) {
        @Test
        fun savesNativeResultThroughKafkaAndPreviewsThroughGrpc() {
            // Arrange
            val boardId: Int = createBoard()
            val previewRequest =
                post("/api/minimax/preview")
                    .contextPath(API_CONTEXT_PATH)
                    .contentType(APPLICATION_JSON)
                    .content(dealJson(deal))

            withWorker {
                // Act
                val accepted: MvcResult = saveDeal(boardId, deal)
                val preview: MvcResult = mvc.perform(previewRequest).andExpect(request().asyncStarted()).andReturn()

                // Assert
                val revision: String = json.readTree(accepted.response.contentAsString).path("revision").asString()
                await().atMost(Duration.ofSeconds(40)).untilAsserted {
                    mvc
                        .perform(get("/api/boards/{id}/minimax", boardId).contextPath(API_CONTEXT_PATH))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("READY"))
                        .andExpect(jsonPath("$.revision").value(revision))
                        .andExpect(jsonPath("$.table.north.hearts").value(9))
                        .andExpect(jsonPath("$.table.east.clubs").value(8))
                    val id: UUID = UUID.fromString(revision)
                    assertTrue(protocolInboxContains(id))
                    assertTrue(workerPublished(id))
                }
                mvc
                    .perform(asyncDispatch(preview))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.north.hearts").value(9))
                    .andExpect(jsonPath("$.east.clubs").value(8))
            }
        }

        @Test
        fun publishesNativeFailureAndRejectsDuplicatedCards() {
            // Arrange
            val failedBoardId: Int = createBoard()
            val invalidBoardId: Int = createBoard()
            val invalidDeal: Deal = deal.copy(east = deal.north)
            val missingLibrary: Path = Files.createTempDirectory("minimax-missing-dds-").resolve("missing.so")

            withWorker("--minimax.dds.library-path=$missingLibrary") {
                // Act
                saveDeal(failedBoardId, deal)
                val invalid: MvcResult =
                    mvc
                        .perform(
                            post("/api/boards/{id}/deal", invalidBoardId)
                                .contextPath(API_CONTEXT_PATH)
                                .contentType(APPLICATION_JSON)
                                .content(dealJson(invalidDeal)),
                        ).andReturn()

                // Assert
                assertEquals(400, invalid.response.status)
                mvc.perform(get("/api/boards/{id}/minimax", invalidBoardId).contextPath(API_CONTEXT_PATH)).andExpect(status().isNotFound())
                await().atMost(Duration.ofSeconds(40)).untilAsserted {
                    mvc
                        .perform(get("/api/boards/{id}/minimax", failedBoardId).contextPath(API_CONTEXT_PATH))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("FAILED"))
                        .andExpect(jsonPath("$.error").value("DDS_UNAVAILABLE"))
                }
            }
        }

        @Test
        fun discardsStaleAndDuplicateResults() {
            // Arrange
            val boardId: Int = createBoard()
            val oldRevision: UUID = UUID.randomUUID()
            val currentRevision: UUID = UUID.randomUUID()
            val counts = TrickCounts(1, 2, 3, 4, 5)
            val table = MinimaxTable(counts, counts, counts, counts)
            deals.save(CalculationRequested(boardId, oldRevision, deal))
            deals.save(CalculationRequested(boardId, currentRevision, deal.copy(north = deal.south, south = deal.north)))

            // Act
            deals.saveResult(CalculationFinished(boardId, oldRevision, table, null))
            val afterStale = deals.find(boardId)
            deals.saveResult(CalculationFinished(boardId, currentRevision, table, null))
            deals.saveResult(CalculationFinished(boardId, currentRevision, null, CalculationError.DDS_UNAVAILABLE))

            // Assert
            assertEquals(currentRevision, afterStale?.revision)
            assertEquals(AnalysisStatus.PENDING, afterStale?.status)
            assertEquals(AnalysisStatus.READY, deals.find(boardId)?.status)
            assertEquals(table, deals.find(boardId)?.table)
            assertTrue(protocolInboxContains(oldRevision))
            assertTrue(protocolInboxContains(currentRevision))
        }

        private fun protocolInboxContains(revision: UUID): Boolean =
            jdbc
                .sql("SELECT EXISTS (SELECT 1 FROM minimax_result_inbox WHERE revision = :revision)")
                .param("revision", revision)
                .query(Boolean::class.javaObjectType)
                .single()

        private fun workerPublished(revision: UUID): Boolean {
            val check =
                workerPostgres.execInContainer(
                    "psql",
                    "-U",
                    workerPostgres.username,
                    "-d",
                    workerPostgres.databaseName,
                    "-Atc",
                    """
                    SELECT EXISTS (
                        SELECT 1 FROM calculation_inbox JOIN calculation_outbox USING (revision)
                        WHERE revision = '$revision' AND published
                    )
                    """.trimIndent(),
                )
            assertEquals(0, check.exitCode, check.stderr)
            return check.stdout.trim() == "t"
        }

        private fun createBoard(): Int =
            mvc
                .perform(post("/api/boards").contextPath(API_CONTEXT_PATH).contentType(APPLICATION_JSON).content("""{"number":1}"""))
                .andExpect(status().isCreated())
                .andReturn()
                .response.contentAsString
                .toInt()

        private fun saveDeal(
            boardId: Int,
            value: Deal,
        ): MvcResult =
            mvc
                .perform(
                    post("/api/boards/{id}/deal", boardId)
                        .contextPath(API_CONTEXT_PATH)
                        .contentType(APPLICATION_JSON)
                        .content(dealJson(value)),
                ).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn()

        private fun dealJson(value: Deal): String = json.writeValueAsString(value)

        private fun withWorker(
            vararg extraArgs: String,
            test: () -> Unit,
        ) {
            val log: Path = Files.createTempFile("minimax-worker-", ".log")
            val process: Process =
                ProcessBuilder(
                    Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                    "--enable-native-access=ALL-UNNAMED",
                    "-jar",
                    System.getProperty("minimax.test.jar"),
                    "--spring.kafka.bootstrap-servers=${kafka.bootstrapServers}",
                    "--spring.grpc.server.port=$grpcPort",
                    "--spring.datasource.url=${workerPostgres.jdbcUrl}",
                    "--spring.datasource.username=${workerPostgres.username}",
                    "--spring.datasource.password=${workerPostgres.password}",
                    *extraArgs,
                ).redirectErrorStream(true).redirectOutput(log.toFile()).start()
            try {
                await().atMost(Duration.ofSeconds(35)).until {
                    check(process.isAlive) { "Minimax service exited. Log at $log\n${Files.readString(log)}" }
                    grpcListening()
                }
                test()
            } catch (failure: AssertionError) {
                throw AssertionError("Minimax service log: $log\n${Files.readString(log)}", failure)
            } finally {
                process.destroy()
                if (!process.waitFor(25, TimeUnit.SECONDS)) {
                    process.destroyForcibly()
                    assertTrue(process.waitFor(5, TimeUnit.SECONDS))
                }
            }
        }

        private fun grpcListening(): Boolean =
            try {
                Socket().use { it.connect(InetSocketAddress("127.0.0.1", grpcPort), 250) }
                true
            } catch (_: IOException) {
                false
            }

        companion object {
            @Container
            @JvmField
            val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:16-alpine")

            @Container
            @JvmField
            val workerPostgres: PostgreSQLContainer = PostgreSQLContainer("postgres:16-alpine")

            @Container
            @JvmField
            val kafka: KafkaContainer = KafkaContainer("apache/kafka:4.2.0")

            private val grpcPort: Int = ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { it.localPort }

            private val deal =
                Deal(
                    "AQ95.Q852.KQ4.Q4",
                    "KT4.J3.T9653.A97",
                    "876.AKT97.AJ8.J5",
                    "J32.64.72.KT8632",
                )

            @DynamicPropertySource
            @JvmStatic
            fun services(registry: DynamicPropertyRegistry) {
                registry.add("spring.datasource.url") { postgres.jdbcUrl }
                registry.add("spring.datasource.username") { postgres.username }
                registry.add("spring.datasource.password") { postgres.password }
                registry.add("spring.kafka.bootstrap-servers") { kafka.bootstrapServers }
                registry.add("spring.grpc.client.channels.minimax.address") { "127.0.0.1:$grpcPort" }
            }
        }
    }
