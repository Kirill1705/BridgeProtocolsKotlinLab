package thor.bridge_tournament.infrastructure.mapping

import org.mapstruct.BeanMapping
import org.mapstruct.Mapper
import org.mapstruct.MappingConstants
import org.mapstruct.ReportingPolicy
import thor.bridge_tournament.core.port.dto.UserDto
import thor.bridge_tournament.infrastructure.jpa.UserEntity

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
interface UserMapper {
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.ERROR)
    fun toDto(entity: UserEntity): UserDto

    fun toJpa(dto: UserDto): UserEntity
}
