package thor.bridge_tournament.infrastructure.mapping

import org.mapstruct.BeanMapping
import org.mapstruct.Mapper
import org.mapstruct.MappingConstants
import org.mapstruct.ReportingPolicy
import thor.bridge_tournament.core.port.dto.board.BoardDto
import thor.bridge_tournament.infrastructure.jpa.BoardEntity

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
interface BoardMapper {
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.ERROR)
    fun toDto(board: BoardEntity): BoardDto

    fun toJpa(dto: BoardDto): BoardEntity
}
