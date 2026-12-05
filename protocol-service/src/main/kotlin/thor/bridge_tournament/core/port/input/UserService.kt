package thor.bridge_tournament.core.port.input

import thor.bridge_tournament.core.port.dto.UserDto
import java.util.UUID

interface UserService {
    fun register(playerDto: UserDto): UUID

    fun getAllPlayers(): List<UserDto>

    fun getById(userId: UUID): UserDto

    fun findByUsername(username: String): List<UserDto>

    fun findBySurname(surname: String): List<UserDto>
}
