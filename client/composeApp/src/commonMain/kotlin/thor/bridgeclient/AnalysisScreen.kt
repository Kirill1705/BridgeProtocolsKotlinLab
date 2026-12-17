package thor.bridgeclient

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private const val CHECK_STATUS_LABEL = "Проверить статус"
private val TrickColumns: List<Strain> = Strain.pbnOrder + Strain.NT

@Composable
fun AnalysisScreen(
    page: Page.Analysis,
    submitting: Boolean,
    model: BridgeViewModel,
) {
    Hero("Расклад и минимакс", "Сдача №${page.board.number}", accent = MaterialTheme.colorScheme.tertiary)
    val analysis: DealAnalysis? = page.load.value
    val error: String? = page.load.error
    if (page.load.loading) Busy("Проверяем состояние расчёта…")
    if (error != null) Notice(error, error = true, action = CHECK_STATUS_LABEL, onAction = model::loadAnalysis)
    if (analysis != null) {
        SavedAnalysis(analysis, page.polling, page.load.loading || error != null, model::loadAnalysis)
        return
    }
    if (page.load.loading || error != null) return

    DealForm(page, submitting, model)
    if (page.previewing) Busy("Считаем взятки…")
    if (submitting) Busy("Сохраняем расклад…")
    page.previewError?.let { Notice(it, error = true, action = "Повторить", onAction = model::preview) }
    page.submitError?.let {
        if (page.verify) {
            Notice(it, error = true, action = CHECK_STATUS_LABEL, onAction = model::loadAnalysis)
        } else {
            Notice(it, error = true)
        }
    }
    page.preview?.let { TrickGrid("Таблица взяток · предпросмотр", it) }
}

@Composable
private fun DealForm(
    page: Page.Analysis,
    submitting: Boolean,
    model: BridgeViewModel,
) {
    val busy: Boolean = page.previewing || submitting
    val errors: Map<Direction, String> = if (page.showErrors) page.draft.errors() else emptyMap()
    val suitOrder: String = Strain.pbnOrder.joinToString(".", transform = Strain::label)
    PaperCard {
        Text("Четыре руки", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(coloredSuits("13 карт в каждой руке. Порядок мастей $suitOrder. Десятка — T."), style = MaterialTheme.typography.bodyMedium)
        for (direction in Direction.entries) {
            val error: String? = errors[direction]
            OutlinedTextField(
                value = page.draft.hand(direction),
                onValueChange = { model.changeHand(direction, it) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy && !page.verify,
                label = { Text("${direction.label} (${direction.name})") },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(coloredSuits(it)) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = model::saveDeal, enabled = !busy && !page.verify) { Text("Сохранить расклад") }
            OutlinedButton(onClick = model::preview, enabled = !busy && !page.verify) { Text("Предпросмотр") }
        }
    }
}

@Composable
private fun SavedAnalysis(
    analysis: DealAnalysis,
    polling: Boolean,
    refreshing: Boolean,
    refresh: () -> Unit,
) {
    when (analysis.status) {
        AnalysisStatus.PENDING -> {
            if (polling) {
                Busy("Расклад сохранён, идёт расчёт…")
            } else if (!refreshing) {
                Notice("Расклад сохранён. Расчёт ещё не завершён.", action = CHECK_STATUS_LABEL, onAction = refresh)
            }
        }

        AnalysisStatus.READY -> {
            Notice("Расклад сохранён. Расчёт готов.")
            analysis.table?.let { TrickGrid("Таблица взяток", it) }
        }

        AnalysisStatus.FAILED -> {
            Notice(calculationError(analysis.error), error = true)
        }
    }
}

@Composable
private fun TrickGrid(
    title: String,
    table: TrickTable,
) {
    PaperCard {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        TrickRow(listOf("Сторона") + TrickColumns.map(Strain::label), header = true)
        for ((direction, counts) in table.rows()) {
            TrickRow(listOf(direction.label) + counts.values().map(Int::toString))
        }
    }
}

@Composable
private fun TrickRow(
    values: List<String>,
    header: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                if (header) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                RoundedCornerShape(8.dp),
            ).padding(horizontal = 8.dp, vertical = 7.dp),
    ) {
        for ((index, value) in values.withIndex()) {
            Text(
                coloredSuits(value),
                modifier = Modifier.weight(if (index == 0) 2f else 1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (header) FontWeight.Bold else FontWeight.Medium,
                textAlign = if (index == 0) TextAlign.Start else TextAlign.Center,
            )
        }
    }
}

private fun calculationError(error: CalculationError?): String =
    when (error) {
        CalculationError.INVALID_DEAL -> "Расклад сохранён, но вычислитель отклонил карты."
        CalculationError.TIMEOUT -> "Расклад сохранён. Расчёт не завершился вовремя."
        CalculationError.OVERLOADED -> "Расклад сохранён. Вычислитель был перегружен."
        CalculationError.DDS_UNAVAILABLE, null -> "Расклад сохранён. Таблицу взяток рассчитать не удалось."
    }
