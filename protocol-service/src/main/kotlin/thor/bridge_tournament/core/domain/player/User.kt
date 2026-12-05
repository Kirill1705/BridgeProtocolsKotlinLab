package thor.bridge_tournament.core.domain.player

import java.util.UUID

class User(
    uuid: UUID?,
    name: String?,
    surname: String?,
    category: SportCategory,
    username: String?,
) {
    private var uuid: UUID?
    private val name: String?
    private val surname: String?
    private val category: SportCategory
    private val username: String?

    init {
        this.uuid = uuid
        this.name = name
        this.surname = surname
        this.category = category
        this.username = username
    }

    fun uuid(): UUID? = uuid

    fun name(): String? = name

    fun surname(): String? = surname

    fun category(): SportCategory = category

    fun username(): String? = username

    fun setUuid(uuid: UUID?) {
        this.uuid = uuid
    }
}
