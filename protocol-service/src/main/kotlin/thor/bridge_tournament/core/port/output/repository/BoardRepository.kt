package thor.bridge_tournament.core.port.output.repository

import thor.bridge_tournament.core.port.dto.board.BoardDto
import java.util.Optional

interface BoardRepository {
    fun save(board: BoardDto): Int

    fun getById(id: Int): Optional<BoardDto>

    fun getAllBoards(): List<BoardDto>

    public fun deleteById(id: Int)
}
