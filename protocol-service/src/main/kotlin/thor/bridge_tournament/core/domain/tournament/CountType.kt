package thor.bridge_tournament.core.domain.tournament

import thor.bridge_tournament.core.exception.DomainValidationException

enum class CountType {
    MEDIAN_IMPS,
    MP,
    ;

    val formatStandardName: String
        get() =
            when (this) {
                MEDIAN_IMPS -> "IMP"
                MP -> "MP"
            }

    companion object {
        fun fromStandardName(name: String): CountType =
            when (name) {
                "IMP" -> MEDIAN_IMPS
                "MP" -> MP
                else -> throw DomainValidationException("Count type must be MP or IMP")
            }
    }
}
