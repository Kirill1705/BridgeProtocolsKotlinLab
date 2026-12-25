package thor.bridgeclient

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val PASS_CONTRACT = "pass"
const val DARK_THEME_PREFERENCE_KEY = "darkTheme"

private val Blue = Color(0xFF1F5CBD)
private val Canvas = Color(0xFFF1F5FB)
private val Navy = Color(0xFF142B4D)
private val PaleBlue = Color(0xFFE2EDFF)
private val Line = Color(0xFFD8E1F0)
private val Muted = Color(0xFF4D5F79)
private val CardShape = RoundedCornerShape(20.dp)
private val BridgeShapes =
    Shapes(
        extraSmall = RoundedCornerShape(10.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = CardShape,
    )
private val LightColors =
    lightColorScheme(
        primary = Blue,
        onPrimary = Color.White,
        primaryContainer = PaleBlue,
        onPrimaryContainer = Navy,
        secondary = Color(0xFF087653),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFCCF3E2),
        onSecondaryContainer = Color(0xFF0A513B),
        tertiary = Color(0xFFA04B10),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFE6BB),
        onTertiaryContainer = Color(0xFF743A03),
        surface = Color.White,
        surfaceContainer = Canvas,
        surfaceContainerHigh = Color(0xFFEAF0FA),
        onSurface = Navy,
        background = Canvas,
        onBackground = Navy,
        surfaceVariant = PaleBlue,
        onSurfaceVariant = Muted,
        outline = Color(0xFF72829A),
        outlineVariant = Line,
        error = Color(0xFFB32D37),
        errorContainer = Color(0xFFFFE7E7),
        onErrorContainer = Color(0xFF781E26),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF9EBFFF),
        onPrimary = Color(0xFF102749),
        primaryContainer = Color(0xFF263D61),
        onPrimaryContainer = Color(0xFFDCE8FF),
        secondary = Color(0xFF78D9B3),
        onSecondary = Color(0xFF0A3125),
        secondaryContainer = Color(0xFF1E463B),
        onSecondaryContainer = Color(0xFFC4F3E2),
        tertiary = Color(0xFFFFBE85),
        onTertiary = Color(0xFF40250E),
        tertiaryContainer = Color(0xFF553820),
        onTertiaryContainer = Color(0xFFFFDEB9),
        background = Color(0xFF111827),
        onBackground = Color(0xFFF1F5FB),
        surface = Color(0xFF1B2638),
        onSurface = Color(0xFFF1F5FB),
        surfaceContainer = Color(0xFF202C40),
        surfaceContainerHigh = Color(0xFF27354B),
        surfaceContainerHighest = Color(0xFF2E3D54),
        surfaceVariant = Color(0xFF344259),
        onSurfaceVariant = Color(0xFFC0CDE1),
        outline = Color(0xFF879AB7),
        outlineVariant = Color(0xFF455672),
        error = Color(0xFFFFA9AB),
        onError = Color(0xFF571721),
        errorContainer = Color(0xFF612B36),
        onErrorContainer = Color(0xFFFFDADB),
    )

@Composable
fun BridgeApp(
    model: BridgeViewModel,
    darkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    backHandler: @Composable (Boolean, () -> Unit) -> Unit = { _, _ -> },
) {
    val state: ClientState by model.state.collectAsState()
    val canGoBack: Boolean = state.page !is Page.Boards || state.form != null
    backHandler(canGoBack || state.submitting, model::back)

    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, shapes = BridgeShapes) {
        Scaffold(
            containerColor = colors.background,
            topBar = { Header(canGoBack, state.submitting, model::back) { model.openConnection(darkTheme) } },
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
        ClientDialog(state, model, onThemeChange)
    }
}

@Composable
private fun Header(
    canGoBack: Boolean,
    busy: Boolean,
    back: () -> Unit,
    openSettings: () -> Unit,
) {
    val buttonColors = ButtonDefaults.textButtonColors(contentColor = Color.White, disabledContentColor = PaleBlue)
    Surface(color = Navy, contentColor = Color.White, shadowElevation = 3.dp) {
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
                    TextButton(onClick = back, enabled = !busy, colors = buttonColors) { Text("‹ Назад") }
                } else {
                    SuitBadge()
                }
                Text("Протоколы бриджа", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = openSettings, enabled = !busy, colors = buttonColors) { Text("Настройки") }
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
    val colors = MaterialTheme.colorScheme
    Hero(
        title = "Сдачи",
        description = if (boards.isNullOrEmpty()) "Электронные протоколы" else "Всего сдач: ${boards.size}",
    ) {
        HeroButton(
            label = "Новая сдача",
            onClick = model::newBoard,
            enabled = !page.load.loading && boards != null,
        )
    }
    SectionTitle("Список сдач", "Обновить", model::loadBoards, !page.load.loading)
    LoadNotice(page.load.loading, page.load.error, model::loadBoards)
    if (boards != null && boards.isEmpty() && !page.load.loading) {
        PaperCard { Text("Список пуст. Нажмите «Новая сдача», чтобы добавить первую.", color = colors.onSurfaceVariant) }
    }
    for (board in boards.orEmpty().sortedWith(compareByDescending<Board> { it.number }.thenByDescending { it.id })) {
        Surface(
            onClick = { model.openBoard(board) },
            shape = CardShape,
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outlineVariant),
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
                    Text(boardDetails(board), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                Text("›", color = colors.primary, style = MaterialTheme.typography.headlineSmall)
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
    Hero("Сдача №${page.board.number}", boardDetails(page.board), accent = MaterialTheme.colorScheme.secondary) {
        val contentColor = LocalContentColor.current
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroButton(
                label = "Расклад и минимакс",
                onClick = { model.openAnalysis(page.board) },
                enabled = protocol != null,
            )
            WarningButton(
                label = "Удалить сдачу",
                onClick = { model.requestDeletion() },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
                border = BorderStroke(1.dp, contentColor.copy(alpha = 0.65f)),
                contentPadding = ButtonDefaults.ContentPadding,
            )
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
        PaperCard { Text("Результатов пока нет.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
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
    val colors = MaterialTheme.colorScheme
    PaperCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(entry.writer.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(coloredSuits(entryDetails(entry)), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(signed(entry.points), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("очки", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Tag("${scoring.label} ${scored.duplicatePoints.toString().removeSuffix(".0")}")
            Box(Modifier.weight(1f))
            FlowRow(horizontalArrangement = Arrangement.End) {
                TextButton(onClick = edit) { Text("Исправить") }
                WarningButton(
                    label = "Удалить",
                    onClick = delete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                )
            }
        }
    }
}

@Composable
fun Hero(
    title: String,
    description: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    actions: @Composable () -> Unit = {},
) {
    Surface(color = accent, contentColor = contentColorFor(accent), shape = CardShape, modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.background(Brush.horizontalGradient(listOf(lerp(accent, Navy, 0.3f), accent))).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            if (description.isNotEmpty()) Text(description, style = MaterialTheme.typography.bodyMedium)
            actions()
        }
    }
}

@Composable
private fun HeroButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val contentColor = LocalContentColor.current
    Button(
        onClick = onClick,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = colors.surface,
                contentColor = colors.onSurface,
                disabledContainerColor = contentColor.copy(alpha = 0.18f),
                disabledContentColor = contentColor.copy(alpha = 0.8f),
            ),
        enabled = enabled,
    ) { Text(label) }
}

@Composable
internal fun WarningButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered: Boolean by interactionSource.collectIsHoveredAsState()
    val pressed: Boolean by interactionSource.collectIsPressedAsState()
    val highlighted: Boolean = enabled && (hovered || pressed)
    val scheme = MaterialTheme.colorScheme
    val highlightColor: Color = if (colors.containerColor == scheme.error) scheme.onErrorContainer else scheme.error
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = if (highlighted) colors.copy(containerColor = highlightColor, contentColor = scheme.onError) else colors,
        elevation = null,
        border = border,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
    ) { Text(label) }
}

@Composable
fun SectionTitle(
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
fun PaperCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = CardShape, color = colors.surface, border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun Notice(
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
fun Busy(message: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun LoadNotice(
    loading: Boolean,
    error: String?,
    retry: () -> Unit,
) {
    if (loading) Busy("Загружаем данные…")
    if (error != null) Notice(error, error = true, action = "Повторить", onAction = retry)
}

@Composable
private fun SuitBadge() {
    Box(Modifier.size(40.dp).background(PaleBlue, MaterialTheme.shapes.small), contentAlignment = Alignment.Center) {
        Text(coloredSuits(Strain.S.label), style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
fun Tag(label: String) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.small, color = scheme.tertiaryContainer, contentColor = scheme.onTertiaryContainer) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelLarge)
    }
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
    if (entry.contract.equals(PASS_CONTRACT, ignoreCase = true)) return "Распасовка"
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
