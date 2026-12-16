package thor.bridge_tournament.core.port.output.repository

import thor.bridge_tournament.core.port.dto.board.BoardEntryDto
import java.util.Optional
import java.util.UUID

interface BoardEntryRepository {
    fun getEntryId(
        writerId: UUID,
        boardId: Int,
    ): Optional<UUID>

    fun save(boardEntry: BoardEntryDto): UUID

    fun findByBoardId(boardId: Int): List<BoardEntryDto>

    public fun deleteByBoardIdAndId(
        boardId: Int,
        entryId: UUID,
    )
}
