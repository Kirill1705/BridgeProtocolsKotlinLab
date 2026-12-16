package thor.bridge_tournament.infrastructure.jpa.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import thor.bridge_tournament.infrastructure.jpa.BoardEntryEntity
import java.util.Optional
import java.util.UUID

interface BoardEntryJpaRepository : JpaRepository<BoardEntryEntity, UUID> {
    @Query("SELECT be.id FROM BoardEntryEntity be WHERE be.writer.id = :writerId AND be.board.id = :boardId")
    fun findEntryIdByWriterIdAndBoardId(
        writerId: UUID,
        boardId: Int,
    ): Optional<UUID>

    fun findByBoardId(boardId: Int): List<BoardEntryEntity>

    @Modifying
    @Query("DELETE FROM BoardEntryEntity be WHERE be.board.id = :boardId AND be.id = :entryId")
    public fun deleteEntry(
        boardId: Int,
        entryId: UUID,
    )
}
