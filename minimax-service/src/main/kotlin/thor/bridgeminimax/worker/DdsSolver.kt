package thor.bridgeminimax.worker

import org.dds.ffm.Dds
import org.dds.ffm.DdsStatus
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import thor.bridgeminimax.contracts.Deal
import thor.bridgeminimax.contracts.MinimaxTable
import thor.bridgeminimax.contracts.TrickCounts
import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout.JAVA_INT
import java.nio.file.Path

@Component
public class DdsSolver(
    @Value("\${minimax.dds.library-path:}") libraryPath: String,
) {
    private val library: Dds by lazy {
        if (libraryPath.isBlank()) Dds.loadEmbedded() else Dds.load(Path.of(libraryPath))
    }

    public fun calculate(deal: Deal): MinimaxTable {
        val dds: Dds = library
        Arena.ofConfined().use { arena ->
            val input: MemorySegment = arena.allocate(Dds.DD_TABLE_DEAL_PBN)
            input.setString(0, deal.toPbn())
            val result: MemorySegment = arena.allocate(Dds.DD_TABLE_RESULTS)
            val context: MemorySegment = dds.createSolverContext()
            check(context.address() != 0L) { "DDS could not create a solver context" }
            try {
                val status: Int = dds.calcDdTablePbn(context, input, result)
                check(status == DdsStatus.RETURN_NO_FAULT) { "DDS returned ${DdsStatus.name(status)}" }
                return MinimaxTable(
                    counts(result, 0),
                    counts(result, 1),
                    counts(result, 2),
                    counts(result, 3),
                )
            } finally {
                dds.destroySolverContext(context)
            }
        }
    }

    // DDS returns rows S, H, D, C, NT and columns N, E, S, W.
    private fun counts(
        result: MemorySegment,
        side: Int,
    ): TrickCounts =
        TrickCounts(
            read(result, 3, side),
            read(result, 2, side),
            read(result, 1, side),
            read(result, 0, side),
            read(result, 4, side),
        )

    private fun read(
        result: MemorySegment,
        strain: Int,
        side: Int,
    ): Int = result.getAtIndex(JAVA_INT, 4L * strain + side)
}
