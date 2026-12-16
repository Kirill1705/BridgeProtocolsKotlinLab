package thor.bridge_tournament.infrastructure.repository

import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import thor.bridge_tournament.core.port.dto.board.BoardDto
import thor.bridge_tournament.core.port.output.repository.BoardRepository
import thor.bridge_tournament.infrastructure.jpa.repository.BoardJpaRepository
import thor.bridge_tournament.infrastructure.mapping.BoardMapper
import java.util.Optional

@Repository
class BoardRepositoryImpl(
    private val repository: BoardJpaRepository,
    private val mapper: BoardMapper,
) : BoardRepository {
    @Transactional
    override fun save(board: BoardDto): Int = requireNotNull(repository.save(mapper.toJpa(board)).id)

    override fun getById(id: Int): Optional<BoardDto> = repository.findById(id).map(mapper::toDto)

    override fun getAllBoards(): List<BoardDto> = repository.findAll().map(mapper::toDto)

    public override fun deleteById(id: Int): Unit = repository.deleteAllByIdInBatch(listOf(id))
}
