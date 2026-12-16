package thor.bridge_tournament.core.port.input

import thor.bridge_tournament.core.port.dto.board.BoardEntryDto
import thor.bridge_tournament.core.port.dto.board.PairBoardResult
import thor.bridge_tournament.core.port.dto.board.RawBoardEntry
import java.util.UUID

interface BoardEntryService {
    fun addBoardEntryImps(
        userId: UUID,
        boardId: Int,
        entry: RawBoardEntry,
        throwAwayPercent: Double?,
    ): PairBoardResult

    fun addBoardEntryMp(
        userId: UUID,
        boardId: Int,
        entry: RawBoardEntry,
    ): PairBoardResult

    fun getBoardEntries(boardId: Int): List<BoardEntryDto>

    public fun getScoredBoardEntries(
        boardId: Int,
        countType: String,
    ): Map<BoardEntryDto, Double>

    public fun deleteBoardEntry(
        boardId: Int,
        entryId: UUID,
    )
}
