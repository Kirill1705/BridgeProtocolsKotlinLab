package thor.bridge_tournament.infrastructure.minimax

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import thor.bridge_tournament.core.minimax.AnalysisStatus
import thor.bridge_tournament.core.minimax.DealAnalysis
import thor.bridge_tournament.core.minimax.SavedDealRepository
import thor.bridgeminimax.contracts.CalculationError
import thor.bridgeminimax.contracts.CalculationFinished
import thor.bridgeminimax.contracts.CalculationRequested
import thor.bridgeminimax.contracts.Deal
import thor.bridgeminimax.contracts.MinimaxTable
import tools.jackson.databind.ObjectMapper
import java.sql.ResultSet
import java.util.UUID

private const val REVISION = "revision"
private const val ERROR = "error"

@Repository
class JdbcSavedDealRepository(
    private val jdbc: JdbcClient,
    private val json: ObjectMapper,
) : SavedDealRepository {
    override fun save(request: CalculationRequested) {
        jdbc
            .sql(
                """
                INSERT INTO board_deals (board_id, revision, north, east, south, west)
                VALUES (:id, :revision, :north, :east, :south, :west)
                ON CONFLICT (board_id) DO UPDATE
                SET revision = EXCLUDED.revision, north = EXCLUDED.north, east = EXCLUDED.east,
                    south = EXCLUDED.south, west = EXCLUDED.west, queued_at = EXCLUDED.queued_at,
                    published = FALSE, tricks = NULL, error = NULL
                """.trimIndent(),
            ).param("id", request.boardId)
            .param(REVISION, request.revision)
            .param("north", request.deal.north)
            .param("east", request.deal.east)
            .param("south", request.deal.south)
            .param("west", request.deal.west)
            .update()
    }

    override fun find(boardId: Int): DealAnalysis? =
        jdbc
            .sql("SELECT revision, tricks, error FROM board_deals WHERE board_id = :id")
            .param("id", boardId)
            .query { row: ResultSet, _: Int ->
                val result: MinimaxTable? = row.getString("tricks")?.let { json.readValue(it, MinimaxTable::class.java) }
                val error: CalculationError? = row.getString(ERROR)?.let(CalculationError::valueOf)
                val status: AnalysisStatus =
                    when {
                        result != null -> AnalysisStatus.READY
                        error != null -> AnalysisStatus.FAILED
                        else -> AnalysisStatus.PENDING
                    }
                DealAnalysis(boardId, row.getObject(REVISION, UUID::class.java), status, result, error)
            }.optional()
            .orElse(null)

    override fun nextUnpublished(): CalculationRequested? =
        jdbc
            .sql(
                """
                SELECT board_id, revision, north, east, south, west
                FROM board_deals WHERE NOT published AND tricks IS NULL AND error IS NULL
                ORDER BY queued_at, board_id LIMIT 1
                """.trimIndent(),
            ).query { row: ResultSet, _: Int ->
                CalculationRequested(
                    row.getInt("board_id"),
                    row.getObject(REVISION, UUID::class.java),
                    Deal(row.getString("north"), row.getString("east"), row.getString("south"), row.getString("west")),
                )
            }.optional()
            .orElse(null)

    override fun markPublished(request: CalculationRequested) {
        jdbc
            .sql("UPDATE board_deals SET published = TRUE WHERE board_id = :id AND revision = :revision")
            .param("id", request.boardId)
            .param(REVISION, request.revision)
            .update()
    }

    @Transactional
    override fun saveResult(result: CalculationFinished) {
        val inserted: Int =
            jdbc
                .sql("INSERT INTO minimax_result_inbox (revision) VALUES (:revision) ON CONFLICT DO NOTHING")
                .param(REVISION, result.revision)
                .update()
        if (inserted == 0) return

        jdbc
            .sql(
                """
                UPDATE board_deals SET tricks = :tricks, error = :error
                WHERE board_id = :id AND revision = :revision AND tricks IS NULL AND error IS NULL
                """.trimIndent(),
            ).param("id", result.boardId)
            .param(REVISION, result.revision)
            .param("tricks", result.table?.let(json::writeValueAsString))
            .param(ERROR, result.error?.name)
            .update()
    }
}
