package thor.bridgeminimax.worker

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import thor.bridgeminimax.contracts.CalculationFinished
import tools.jackson.databind.ObjectMapper
import java.sql.ResultSet
import java.util.UUID

public data class PendingResult(
    public val revision: UUID,
    public val boardId: Int,
    public val payload: String,
)

@Repository
public class CalculationMessages(
    private val jdbc: JdbcClient,
    private val json: ObjectMapper,
) {
    public fun alreadyProcessed(revision: UUID): Boolean =
        jdbc
            .sql("SELECT EXISTS (SELECT 1 FROM calculation_inbox WHERE revision = :revision)")
            .param("revision", revision)
            .query(Boolean::class.javaObjectType)
            .single()

    @Transactional
    public fun finish(result: CalculationFinished) {
        val inserted: Int =
            jdbc
                .sql("INSERT INTO calculation_inbox (revision) VALUES (:revision) ON CONFLICT DO NOTHING")
                .param("revision", result.revision)
                .update()
        if (inserted == 0) return

        jdbc
            .sql(
                """
                INSERT INTO calculation_outbox (revision, board_id, payload)
                VALUES (:revision, :boardId, :payload)
                """.trimIndent(),
            ).param("revision", result.revision)
            .param("boardId", result.boardId)
            .param("payload", json.writeValueAsString(result))
            .update()
    }

    public fun nextUnpublished(): PendingResult? =
        jdbc
            .sql(
                """
                SELECT revision, board_id, payload FROM calculation_outbox
                WHERE NOT published ORDER BY queued_at, revision LIMIT 1
                """.trimIndent(),
            ).query { row: ResultSet, _: Int ->
                PendingResult(row.getObject("revision", UUID::class.java), row.getInt("board_id"), row.getString("payload"))
            }.optional()
            .orElse(null)

    public fun markPublished(revision: UUID) {
        jdbc
            .sql("UPDATE calculation_outbox SET published = TRUE WHERE revision = :revision")
            .param("revision", revision)
            .update()
    }
}
