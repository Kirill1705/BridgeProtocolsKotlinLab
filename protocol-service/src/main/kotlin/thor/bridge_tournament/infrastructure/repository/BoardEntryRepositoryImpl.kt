package thor.bridge_tournament.infrastructure.repository

import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import thor.bridge_tournament.core.port.dto.board.BoardEntryDto
import thor.bridge_tournament.core.port.output.repository.BoardEntryRepository
import thor.bridge_tournament.infrastructure.jpa.repository.BoardEntryJpaRepository
import thor.bridge_tournament.infrastructure.mapping.BoardEntryMapper
import java.util.Optional
import java.util.UUID

@Repository
class BoardEntryRepositoryImpl(
    private val repository: BoardEntryJpaRepository,
    private val mapper: BoardEntryMapper,
) : BoardEntryRepository {
    override fun getEntryId(
        writerId: UUID,
        boardId: Int,
    ): Optional<UUID> = repository.findEntryIdByWriterIdAndBoardId(writerId, boardId)

    @Transactional
    override fun save(boardEntry: BoardEntryDto): UUID = requireNotNull(repository.save(mapper.toJpa(boardEntry)).id)

    override fun findByBoardId(boardId: Int): List<BoardEntryDto> = repository.findByBoardId(boardId).map(mapper::toDto)

    @Transactional
    public override fun deleteByBoardIdAndId(
        boardId: Int,
        entryId: UUID,
    ): Unit = repository.deleteEntry(boardId, entryId)
}
