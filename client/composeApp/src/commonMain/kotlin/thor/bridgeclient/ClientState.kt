package thor.bridgeclient

data class Load<T>(
    val value: T? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

sealed interface Page {
    data class Boards(
        val load: Load<List<Board>> = Load(),
    ) : Page

    data class Scorecard(
        val board: Board,
        val load: Load<Protocol> = Load(),
    ) : Page

    data class Analysis(
        val board: Board,
        val load: Load<DealAnalysis> = Load(),
        val draft: Deal = Deal(),
        val showErrors: Boolean = false,
        val preview: TrickTable? = null,
        val previewing: Boolean = false,
        val polling: Boolean = false,
        val previewError: String? = null,
        val submitError: String? = null,
        val verify: Boolean = false,
    ) : Page
}

sealed interface Form {
    data class NewBoard(
        val number: String = "",
        val error: String? = null,
        val verify: Boolean = false,
    ) : Form {
        val boardNumber: Int? get() = number.toIntOrNull()?.takeIf { it > 0 }
    }

    data class ScoreEntry(
        val draft: EntryDraft = EntryDraft(),
        val editing: Boolean = false,
        val confirm: Boolean = false,
        val error: String? = null,
        val verify: Boolean = false,
    ) : Form

    data class Connection(
        val address: String,
        val darkTheme: Boolean = false,
        val error: String? = null,
    ) : Form

    data class Delete(
        val board: Board,
        val entry: Entry?,
        val error: String? = null,
    ) : Form
}

data class ClientState(
    val server: String,
    val page: Page = Page.Boards(),
    val form: Form? = null,
    val submitting: Boolean = false,
    val scoring: ScoringMode = ScoringMode.MP,
)
