package thor.bridgeclient

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val Felt = Color(0xFF12463B)
private val Paper = Color(0xFFF6F4ED)
private val Ink = Color(0xFF182A24)
private val Wash = Color(0xFFE5EEE6)
private val Line = Color(0xFFDBE1D8)
private val Muted = Color(0xFF54655D)
private val SuitRed = Color(0xFFAD4238)
private val CardShape = RoundedCornerShape(18.dp)
private val Colors =
    lightColorScheme(
        primary = Felt,
        onPrimary = Color.White,
        primaryContainer = Wash,
        onPrimaryContainer = Felt,
        surface = Color(0xFFFFFEF9),
        surfaceContainer = Paper,
        surfaceContainerHigh = Color(0xFFF0F2EA),
        onSurface = Ink,
        background = Paper,
        onBackground = Ink,
        surfaceVariant = Wash,
        onSurfaceVariant = Muted,
        outline = Color(0xFF85938A),
        outlineVariant = Line,
        error = SuitRed,
        errorContainer = Color(0xFFFFEDE7),
        onErrorContainer = Color(0xFF742923),
    )

@Composable
public fun BridgeApp(
    model: BridgeViewModel,
    backHandler: @Composable (Boolean, () -> Unit) -> Unit = { _, _ -> },
) {
    val state: ClientState by model.state.collectAsState()
    val canGoBack: Boolean = state.page !is Page.Boards || state.form != null
    backHandler(canGoBack || state.submitting, model::back)

    MaterialTheme(colorScheme = Colors) {
        Scaffold(
            containerColor = Paper,
            topBar = { Header(canGoBack, state.submitting, model::back, model::openConnection) },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                key(state.page::class) {
                    Column(
                        Modifier
                            .widthIn(max = 960.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        when (val page: Page = state.page) {
                            is Page.Boards -> BoardsScreen(page, model)
                            is Page.Scorecard -> ScorecardScreen(page, state.scoring, model)
                            is Page.Analysis -> AnalysisScreen(page, state.submitting, model)
                        }
                    }
                }
            }
        }
        ClientDialog(state, model)
    }
}

@Composable
private fun Header(
    canGoBack: Boolean,
    busy: Boolean,
    back: () -> Unit,
    connect: () -> Unit,
) {
    Surface(color = Colors.surface, shadowElevation = 2.dp) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(
                Modifier
                    .widthIn(max = 960.dp)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (canGoBack) {
                    TextButton(onClick = back, enabled = !busy) { Text("‹ Назад") }
                } else {
                    SuitBadge()
                }
                Text("Протоколы бриджа", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = connect, enabled = !busy) { Text("Сервер") }
            }
        }
    }
}

@Composable
private fun BoardsScreen(
    page: Page.Boards,
    model: BridgeViewModel,
) {
    val boards: List<Board>? = page.load.value
    Hero(
        title = "Сдачи",
        description = if (boards.isNullOrEmpty()) "Электронные протоколы" else "Всего сдач: ${boards.size}",
    ) {
        Button(
            onClick = model::newBoard,
            colors =
                androidx.compose.material3.ButtonDefaults
                    .buttonColors(containerColor = Wash, contentColor = Felt),
            enabled = !page.load.loading && boards != null,
        ) { Text("Новая сдача") }
    }
    SectionTitle("Список сдач", "Обновить", model::loadBoards, !page.load.loading)
    LoadNotice(page.load.loading, page.load.error, model::loadBoards)
    if (boards != null && boards.isEmpty() && !page.load.loading) {
        PaperCard { Text("Список пуст. Нажмите «Новая сдача», чтобы добавить первую.", color = Muted) }
    }
    for (board in boards.orEmpty().sortedWith(compareByDescending<Board> { it.number }.thenByDescending { it.id })) {
        Surface(
            onClick = { model.openBoard(board) },
            shape = CardShape,
            color = Colors.surface,
            border = BorderStroke(1.dp, Line),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SuitBadge()
                Column(Modifier.weight(1f)) {
                    Text("Сдача №${board.number}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(boardDetails(board), style = MaterialTheme.typography.bodyMedium, color = Muted)
                }
                Text("›", color = Felt, style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}

@Composable
private fun ScorecardScreen(
    page: Page.Scorecard,
    scoring: ScoringMode,
    model: BridgeViewModel,
) {
    val protocol: Protocol? = page.load.value
    Hero("Сдача №${page.board.number}", boardDetails(page.board)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { model.openAnalysis(page.board) },
                colors = ButtonDefaults.buttonColors(containerColor = Wash, contentColor = Felt),
                enabled = protocol != null,
            ) { Text("Расклад и минимакс") }
            OutlinedButton(
                onClick = { model.requestDeletion() },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Wash),
                border = BorderStroke(1.dp, Wash),
            ) { Text("Удалить сдачу") }
        }
    }
    SectionTitle("Протокол", "Обновить", model::refreshProtocol, !page.load.loading)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Подсчёт")
        for (mode in ScoringMode.entries) {
            FilterChip(selected = scoring == mode, onClick = { model.selectScoring(mode) }, label = { Text(mode.label) })
        }
    }
    LoadNotice(page.load.loading, page.load.error, model::refreshProtocol)
    if (protocol == null) return

    Button(onClick = { model.editEntry() }, enabled = protocol.players.isNotEmpty()) { Text("Записать результат") }
    if (protocol.players.isEmpty()) {
        Notice("Список игроков пуст. Добавьте игрока через API и обновите протокол.")
    }
    if (protocol.entries.isEmpty()) {
        PaperCard { Text("Результатов пока нет.", color = Muted) }
    }
    for (scored in protocol.entries.sortedBy { it.entry.writer.fullName }) {
        EntryRow(
            scored,
            protocol.scoring,
            edit = { model.editEntry(scored.entry) },
            delete = { model.requestDeletion(scored.entry) },
        )
    }
}

@Composable
private fun EntryRow(
    scored: ScoredEntry,
    scoring: ScoringMode,
    edit: () -> Unit,
    delete: () -> Unit,
) {
    val entry: Entry = scored.entry
    PaperCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(entry.writer.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(coloredSuits(entryDetails(entry)), color = Muted, style = MaterialTheme.typography.bodyMedium)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(signed(entry.points), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Felt)
                Text("очки", style = MaterialTheme.typography.labelMedium, color = Muted)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Tag("${scoring.label} ${scored.duplicatePoints.toString().removeSuffix(".0")}")
            Box(Modifier.weight(1f))
            FlowRow(horizontalArrangement = Arrangement.End) {
                TextButton(onClick = edit) { Text("Исправить") }
                TextButton(onClick = delete) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
public fun Hero(
    title: String,
    description: String,
    actions: @Composable () -> Unit = {},
) {
    Surface(color = Felt, contentColor = Color.White, shape = CardShape, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            if (description.isNotEmpty()) Text(description, color = Wash, style = MaterialTheme.typography.bodyMedium)
            actions()
        }
    }
}

@Composable
public fun SectionTitle(
    title: String,
    action: String? = null,
    onAction: () -> Unit = {},
    enabled: Boolean = true,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (action != null) TextButton(onClick = onAction, enabled = enabled) { Text(action) }
    }
}

@Composable
public fun PaperCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = CardShape, color = Colors.surface, border = BorderStroke(1.dp, Line)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
public fun Notice(
    message: String,
    error: Boolean = false,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (error) scheme.errorContainer else scheme.primaryContainer,
        contentColor = if (error) scheme.onErrorContainer else scheme.onPrimaryContainer,
    ) {
        FlowRow(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(message, modifier = Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.bodyMedium)
            if (action != null) OutlinedButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
public fun Busy(message: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(message, color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
public fun LoadNotice(
    loading: Boolean,
    error: String?,
    retry: () -> Unit,
) {
    if (loading) Busy("Загружаем данные…")
    if (error != null) Notice(error, error = true, action = "Повторить", onAction = retry)
}

@Composable
private fun SuitBadge() {
    Box(Modifier.size(40.dp).background(Wash, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        Text(coloredSuits(Strain.S.label), style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
public fun Tag(label: String) {
    val shape = RoundedCornerShape(8.dp)
    Text(label, Modifier.background(Wash, shape).border(1.dp, Line, shape).padding(horizontal = 9.dp, vertical = 5.dp), color = Felt)
}

private fun boardDetails(board: Board): String {
    if (board.dealer.isEmpty()) return ""
    val vulnerable: String =
        when (val zone: String = board.vulnerable.uppercase()) {
            "NS", "EW" -> zone
            "ALL" -> "All"
            else -> "-"
        }
    return "Сдающий: ${Direction.fromWire(board.dealer).label} · В зоне: $vulnerable"
}

private fun entryDetails(entry: Entry): String {
    if (entry.contract.equals("pass", ignoreCase = true)) return "Распасовка"
    val strain: Strain? = Strain.fromContract(entry.contract)
    val contract: String =
        if (strain == null) entry.contract else entry.contract.replaceRange(1, 1 + strain.name.length, strain.label)
    val result: String = formatResult(entry.result)
    val declarer: String = entry.declarer?.let { Direction.fromWire(it).label }.orEmpty()
    val lead: String? =
        entry.lead?.takeIf(String::isNotEmpty)?.let { card ->
            val suit: Strain? = Strain.fromSuitCode(card.first())
            if (suit == null) "атака $card" else "атака ${suit.label}${card.drop(1)}"
        }
    return listOfNotNull("$contract $result", declarer, lead).joinToString(" · ")
}

private fun signed(number: Int): String = if (number > 0) "+$number" else number.toString()
