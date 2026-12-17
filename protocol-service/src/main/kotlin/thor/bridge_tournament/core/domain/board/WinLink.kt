package thor.bridge_tournament.core.domain.board

import thor.bridge_tournament.core.domain.Contract

private const val GAME_THRESHOLD = 100
private const val SMALL_SLAM_LEVEL = 6
private const val GRAND_SLAM_LEVEL = 7
private const val PARTSCORE_BONUS = 50
private const val VULNERABLE_GAME_BONUS = 500
private const val NON_VULNERABLE_GAME_BONUS = 300
private const val VULNERABLE_SMALL_SLAM_BONUS = 750
private const val NON_VULNERABLE_SMALL_SLAM_BONUS = 500
private const val VULNERABLE_GRAND_SLAM_BONUS = 1_500
private const val NON_VULNERABLE_GRAND_SLAM_BONUS = 1_000
private const val VULNERABLE_DOUBLED_OVERTRICK_MULTIPLIER = 2

class WinLink : BaseBoardCalculatorLink() {
    override fun calculate(
        board: Board,
        declarer: Direction?,
        contract: Contract,
        result: Int,
    ): Int {
        if (result >= 0) {
            if (contract.denomination == null) {
                return 0
            }
            val direction = requireNotNull(declarer)
            val vulnerable: Boolean = isVulnerable(direction, board.vulnerable)
            val basePrice: Int = contract.denomination.getBasePrice(contract.level) * contract.modifier.multiplier
            val points: Int = getPrice(contract, result, basePrice, vulnerable) + contract.modifier.pointsIfWin
            return if (direction.isEW) -points else points
        }
        return callNext(board, declarer, contract, result)
    }

    private fun getPrice(
        contract: Contract,
        result: Int,
        basePrice: Int,
        vulnerable: Boolean,
    ): Int {
        val bonus =
            if (basePrice >= GAME_THRESHOLD) {
                val slamBonus =
                    when (contract.level) {
                        SMALL_SLAM_LEVEL -> littleSlamPoints(vulnerable)
                        GRAND_SLAM_LEVEL -> slamPoints(vulnerable)
                        else -> 0
                    }
                gamePoints(vulnerable) + slamBonus
            } else {
                PARTSCORE_BONUS
            }
        val overtrickPoints =
            if (contract.modifier == Modifier.PASS) {
                result * requireNotNull(contract.denomination).basePrice
            } else {
                val points = result * contract.modifier.additionalPointsPerTrick
                if (vulnerable) points * VULNERABLE_DOUBLED_OVERTRICK_MULTIPLIER else points
            }
        return basePrice + bonus + overtrickPoints
    }

    private fun gamePoints(vulnerable: Boolean): Int {
        if (vulnerable) {
            return VULNERABLE_GAME_BONUS
        }
        return NON_VULNERABLE_GAME_BONUS
    }

    private fun littleSlamPoints(vulnerable: Boolean): Int {
        if (vulnerable) {
            return VULNERABLE_SMALL_SLAM_BONUS
        }
        return NON_VULNERABLE_SMALL_SLAM_BONUS
    }

    private fun slamPoints(vulnerable: Boolean): Int {
        if (vulnerable) {
            return VULNERABLE_GRAND_SLAM_BONUS
        }
        return NON_VULNERABLE_GRAND_SLAM_BONUS
    }
}
