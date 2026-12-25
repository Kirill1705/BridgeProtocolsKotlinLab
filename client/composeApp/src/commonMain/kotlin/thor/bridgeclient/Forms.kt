package thor.bridgeclient

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

private const val CANCEL_LABEL = "Отмена"

@Composable
fun ClientDialog(
    state: ClientState,
    model: BridgeViewModel,
    onThemeChange: (Boolean) -> Unit,
) {
    when (val form: Form? = state.form) {
        is Form.Connection -> {
            SettingsDialog(form, model, onThemeChange)
        }

        is Form.NewBoard -> {
            NewBoardDialog(form, state.submitting, model)
        }

        is Form.Delete -> {
            DeleteDialog(form, state.submitting, model)
        }

        is Form.ScoreEntry -> {
            val page: Page.Scorecard = state.page as? Page.Scorecard ?: return
            ScoreEntryDialog(
                form,
                page.load.value
                    ?.players
                    .orEmpty(),
                state.submitting,
                model,
            )
        }

        null -> {
            return
        }
    }
}

@Composable
private fun DeleteDialog(
    form: Form.Delete,
    busy: Boolean,
    model: BridgeViewModel,
) {
    val entry: Entry? = form.entry
    val title: String = if (entry == null) "Удалить сдачу №${form.board.number}?" else "Удалить результат?"
    val description: String =
        if (entry == null) {
            "Вместе со сдачей будут удалены её результаты, расклад и таблица взяток."
        } else {
            "Запись автора «${entry.writer.fullName}» будет удалена из протокола."
        }
    AlertDialog(
        onDismissRequest = model::back,
        title = { Text(title) },
        text = {
            FormColumn {
                Text(description)
                FormFeedback(form.error, busy)
            }
        },
        dismissButton = { WarningButton(CANCEL_LABEL, model::back, enabled = !busy) },
        confirmButton = {
            WarningButton(
                label = "Удалить",
                onClick = model::deleteConfirmed,
                enabled = !busy,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                contentPadding = ButtonDefaults.ContentPadding,
            )
        },
    )
}

@Composable
private fun SettingsDialog(
    form: Form.Connection,
    model: BridgeViewModel,
    onThemeChange: (Boolean) -> Unit,
) {
    AlertDialog(
        onDismissRequest = model::back,
        title = { Text("Настройки") },
        text = {
            FormColumn {
                OutlinedTextField(
                    value = form.address,
                    onValueChange = model::editAddress,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Адрес и порт") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    isError = form.error != null,
                    supportingText = { Text(form.error ?: "Например, 192.168.1.25:8080") },
                )
                Text("Тема", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !form.darkTheme, onClick = { model.editTheme(false) }, label = { Text("Светлая") })
                    FilterChip(selected = form.darkTheme, onClick = { model.editTheme(true) }, label = { Text("Тёмная") })
                }
            }
        },
        dismissButton = { WarningButton("Закрыть", model::back) },
        confirmButton = {
            Button(onClick = { model.connect()?.let { onThemeChange(it.darkTheme) } }) { Text("Применить") }
        },
    )
}

@Composable
private fun NewBoardDialog(
    form: Form.NewBoard,
    busy: Boolean,
    model: BridgeViewModel,
) {
    AlertDialog(
        onDismissRequest = model::back,
        title = { Text("Новая сдача") },
        text = {
            FormColumn {
                OutlinedTextField(
                    value = form.number,
                    onValueChange = model::editBoardNumber,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy && !form.verify,
                    label = { Text("Номер сдачи") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = form.number.isNotEmpty() && form.boardNumber == null,
                    supportingText = { Text("Положительное целое число") },
                )
                FormFeedback(form.error, busy)
            }
        },
        dismissButton = { WarningButton(CANCEL_LABEL, model::back, enabled = !busy) },
        confirmButton = {
            if (form.verify) {
                Button(onClick = model::verifyBoard, enabled = !busy) { Text("Проверить список") }
            } else {
                Button(onClick = model::saveBoard, enabled = !busy && form.boardNumber != null) { Text("Создать сдачу") }
            }
        },
    )
}

@Composable
private fun ScoreEntryDialog(
    form: Form.ScoreEntry,
    players: List<Player>,
    busy: Boolean,
    model: BridgeViewModel,
) {
    if (form.confirm) {
        AlertDialog(
            onDismissRequest = model::cancelEntryConfirmation,
            title = { Text("Заменить результат?") },
            text = { Text("В протоколе уже есть запись этого игрока. Сохранить изменения?") },
            dismissButton = { TextButton(onClick = model::cancelEntryConfirmation, enabled = !busy) { Text("Назад") } },
            confirmButton = {
                WarningButton(
                    label = "Заменить",
                    onClick = model::saveEntry,
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(),
                    contentPadding = ButtonDefaults.ContentPadding,
                )
            },
        )
        return
    }
    AlertDialog(
        onDismissRequest = model::back,
        title = { Text(if (form.editing) "Исправить результат" else "Записать результат") },
        text = {
            FormColumn {
                EntryFields(form, players, !busy && !form.verify, model::updateEntry)
                FormFeedback(form.error, busy)
            }
        },
        dismissButton = { WarningButton(CANCEL_LABEL, model::back, enabled = !busy) },
        confirmButton = {
            if (form.verify) {
                Button(onClick = model::verifyEntry, enabled = !busy) { Text("Проверить протокол") }
            } else {
                Button(onClick = model::saveEntry, enabled = !busy && form.draft.request() != null) { Text("Сохранить") }
            }
        },
    )
}

@Composable
private fun EntryFields(
    form: Form.ScoreEntry,
    players: List<Player>,
    enabled: Boolean,
    update: (EntryDraft) -> Unit,
) {
    val draft: EntryDraft = form.draft
    val player: Player? = players.firstOrNull { it.id == draft.playerId }
    Choice("Автор", player, players, Player::fullName, enabled && !form.editing) { update(draft.copy(playerId = it.id)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = draft.passed, onCheckedChange = { update(draft.copy(passed = it)) }, enabled = enabled)
        Text("Распасовка")
    }
    if (draft.passed) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.weight(1f),
        ) { Choice("Уровень", draft.level, (1..7).toList(), Int::toString, enabled) { update(draft.copy(level = it)) } }
        Box(
            Modifier.weight(1f),
        ) { Choice("Масть", draft.strain, Strain.entries, Strain::label, enabled) { update(draft.copy(strain = it)) } }
    }
    Choice("Контра", draft.modifier, listOf("", "X", "XX"), { it.ifEmpty { "Нет" } }, enabled) { update(draft.copy(modifier = it)) }
    Choice("Разыгрывающий", draft.declarer, Direction.entries, Direction::label, enabled) { update(draft.copy(declarer = it)) }
    OutlinedTextField(
        value = draft.lead,
        onValueChange = { update(draft.copy(lead = it)) },
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text("Атака") },
        singleLine = true,
        visualTransformation = themedLeadNotation(),
        isError = draft.leadError != null,
        supportingText = { Text(coloredSuits(draft.leadError ?: "Необязательно. Введите cK для ${Strain.C.label}K")) },
    )
    OutlinedTextField(
        value = draft.result,
        onValueChange = { value -> update(draft.copy(result = if (value.toIntOrNull() == 0) EXACT_RESULT else value)) },
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text("Результат") },
        singleLine = true,
        isError = draft.resultError != null,
        supportingText = { Text(draft.resultError ?: "$EXACT_RESULT — ровно, +1 — лишняя, −1 — без одной") },
    )
}

@Composable
private fun <T> Choice(
    label: String,
    current: T?,
    values: List<T>,
    display: (T) -> String,
    enabled: Boolean,
    select: (T) -> Unit,
) {
    var expanded: Boolean by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), enabled = enabled) {
            Text(coloredSuits("$label: ${current?.let(display) ?: "выбрать"}"))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 300.dp)) {
            for (value in values) {
                DropdownMenuItem(
                    text = { Text(coloredSuits(display(value))) },
                    onClick = {
                        expanded = false
                        select(value)
                    },
                )
            }
        }
    }
}

@Composable
private fun FormFeedback(
    error: String?,
    busy: Boolean,
) {
    if (busy) Busy("Выполняем запрос…")
    if (error != null) Notice(error, error = true)
}

@Composable
private fun FormColumn(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
    }
}
