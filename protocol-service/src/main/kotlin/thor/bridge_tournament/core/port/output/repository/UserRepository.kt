package thor.bridge_tournament.core.port.output.repository

import thor.bridge_tournament.core.port.dto.UserDto
import java.util.UUID

interface UserRepository {
    fun addUser(user: UserDto): UUID

    fun allPlayers(): List<UserDto>

    fun getById(uuid: UUID): UserDto

    fun findByUsername(username: String): List<UserDto>

    fun findBySurname(surname: String): List<UserDto>
}
