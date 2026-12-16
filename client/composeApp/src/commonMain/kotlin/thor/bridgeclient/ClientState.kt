package thor.bridgeclient

public data class Load<T>(
    public val value: T? = null,
    public val loading: Boolean = true,
    public val error: String? = null,
)

public sealed interface Page {
    public data class Boards(
        public val load: Load<List<Board>> = Load(),
    ) : Page

    public data class Scorecard(
        public val board: Board,
        public val load: Load<Protocol> = Load(),
    ) : Page

    public data class Analysis(
        public val board: Board,
        public val load: Load<DealAnalysis> = Load(),
        public val draft: Deal = Deal(),
        public val showErrors: Boolean = false,
        public val preview: TrickTable? = null,
        public val previewing: Boolean = false,
        public val polling: Boolean = false,
        public val previewError: String? = null,
        public val submitError: String? = null,
        public val verify: Boolean = false,
    ) : Page
}

public sealed interface Form {
    public data class NewBoard(
        public val number: String = "",
        public val error: String? = null,
        public val verify: Boolean = false,
    ) : Form {
        public val boardNumber: Int? get() = number.toIntOrNull()?.takeIf { it > 0 }
    }

    public data class ScoreEntry(
        public val draft: EntryDraft = EntryDraft(),
        public val editing: Boolean = false,
        public val confirm: Boolean = false,
        public val error: String? = null,
        public val verify: Boolean = false,
    ) : Form

    public data class Connection(
        public val address: String,
        public val error: String? = null,
    ) : Form

    public data class Delete(
        public val board: Board,
        public val entry: Entry?,
        public val error: String? = null,
    ) : Form
}

public data class ClientState(
    public val server: String,
    public val page: Page = Page.Boards(),
    public val form: Form? = null,
    public val submitting: Boolean = false,
    public val scoring: ScoringMode = ScoringMode.MP,
)
