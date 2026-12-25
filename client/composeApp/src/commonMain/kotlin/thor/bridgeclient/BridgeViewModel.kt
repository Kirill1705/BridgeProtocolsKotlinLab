package thor.bridgeclient

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val POLL_INTERVAL_MS = 1_000L
private const val POLL_ATTEMPTS = 25
private const val UNKNOWN_WRITE = "Сервер не подтвердил запись. Проверьте, сохранилась ли она."

class BridgeViewModel(
    private val api: BridgeApi,
    initialServer: String,
    private val rememberServer: (String) -> Unit,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ClientState(initialServer))
    val state: StateFlow<ClientState> = mutableState.asStateFlow()
    private var pageJob: Job? = null

    init {
        loadBoards()
    }

    override fun onCleared(): Unit = api.close()

    fun back() {
        if (state.value.submitting) return
        if (state.value.form != null) {
            mutableState.update { it.copy(form = null) }
            return
        }
        when (val page: Page = state.value.page) {
            is Page.Boards -> Unit
            is Page.Scorecard -> loadBoards()
            is Page.Analysis -> openBoard(page.board)
        }
    }

    fun openConnection(darkTheme: Boolean = false) {
        if (!state.value.submitting) mutableState.update { it.copy(form = Form.Connection(serverEndpoint(it.server), darkTheme)) }
    }

    fun editAddress(value: String) {
        updateForm<Form.Connection> { it.copy(address = value, error = null) }
    }

    fun editTheme(darkTheme: Boolean) {
        updateForm<Form.Connection> { it.copy(darkTheme = darkTheme) }
    }

    fun connect(): Form.Connection? {
        val form: Form.Connection = state.value.form as? Form.Connection ?: return null
        val currentServer: String = state.value.server
        val currentEndpoint: String = serverEndpoint(currentServer)
        val newServer: String? =
            if (form.address.trim().equals(currentEndpoint, ignoreCase = true)) currentServer else serverAddress(form.address)
        if (newServer == null) {
            updateForm<Form.Connection> { it.copy(error = "Введите адрес и порт в формате адрес:порт.") }
            return null
        }
        val sameEndpoint: Boolean = serverEndpoint(newServer).equals(currentEndpoint, ignoreCase = true)
        val address: String = if (sameEndpoint) currentServer else newServer
        rememberServer(address)
        if (sameEndpoint) {
            mutableState.update { it.copy(form = null) }
        } else {
            mutableState.update { ClientState(address, scoring = it.scoring) }
            loadBoards()
        }
        return form
    }

    fun loadBoards() {
        if (!state.value.submitting) showBoards()
    }

    private fun showBoards() {
        val previous: List<Board>? = (state.value.page as? Page.Boards)?.load?.value
        mutableState.update { it.copy(page = Page.Boards(Load(previous)), form = null) }
        val server: String = state.value.server
        onPage {
            val load: Load<List<Board>> = read(previous) { api.boards(server) }
            updatePage<Page.Boards> { it.copy(load = load) }
        }
    }

    fun newBoard() {
        if (!state.value.submitting) mutableState.update { it.copy(form = Form.NewBoard()) }
    }

    fun editBoardNumber(number: String) {
        updateForm<Form.NewBoard> { it.copy(number = number, error = null) }
    }

    fun saveBoard() {
        val form: Form.NewBoard = state.value.form as? Form.NewBoard ?: return
        val boardNumber: Int = form.boardNumber ?: return
        if (form.verify) return
        val server: String = state.value.server
        submit(
            onError = { error -> updateForm<Form.NewBoard> { it.copy(error = writeMessage(error), verify = uncertain(error)) } },
        ) {
            val id: Int = api.createBoard(server, boardNumber)
            openBoardId(id, Board(id, boardNumber, "", ""))
        }
    }

    fun verifyBoard() {
        val form: Form.NewBoard = state.value.form as? Form.NewBoard ?: return
        val previous: Set<Int> =
            (state.value.page as? Page.Boards)
                ?.load
                ?.value
                .orEmpty()
                .map(Board::id)
                .toSet()
        val server: String = state.value.server
        submit(onError = { error -> updateForm<Form.NewBoard> { it.copy(error = message(error)) } }) {
            val boards: List<Board> = api.boards(server)
            val created: Board? = boards.singleOrNull { it.id !in previous && it.number == form.boardNumber }
            if (created != null) {
                openBoardId(created.id, created)
            } else {
                updatePage<Page.Boards> { it.copy(load = Load(boards, loading = false)) }
                updateForm<Form.NewBoard> { it.copy(error = "Проверьте обновлённый список перед новой записью.", verify = false) }
            }
        }
    }

    fun openBoard(board: Board) {
        if (!state.value.submitting) openBoardId(board.id, board)
    }

    private fun openBoardId(
        id: Int,
        board: Board,
    ) {
        mutableState.update { it.copy(page = Page.Scorecard(board), form = null) }
        refreshProtocol(id)
    }

    fun refreshProtocol() {
        val page: Page.Scorecard = state.value.page as? Page.Scorecard ?: return
        if (!state.value.submitting) refreshProtocol(page.board.id)
    }

    fun requestDeletion(entry: Entry? = null) {
        val current: ClientState = state.value
        val page: Page.Scorecard = current.page as? Page.Scorecard ?: return
        if (current.submitting || current.form != null) return
        mutableState.update { it.copy(form = Form.Delete(page.board, entry)) }
    }

    fun deleteConfirmed() {
        val current: ClientState = state.value
        val form: Form.Delete = current.form as? Form.Delete ?: return
        submit(
            onError = { error ->
                val description: String =
                    if (uncertain(error)) "Сервер не подтвердил удаление. Можно повторить запрос." else message(error)
                updateForm<Form.Delete> { it.copy(error = description) }
            },
        ) {
            val entry: Entry? = form.entry
            if (entry == null) {
                api.deleteBoard(current.server, form.board.id)
                showBoards()
            } else {
                api.deleteEntry(current.server, form.board.id, entry.id)
                mutableState.update { it.copy(form = null, page = Page.Scorecard(form.board)) }
                refreshProtocol(form.board.id)
            }
        }
    }

    fun selectScoring(scoring: ScoringMode) {
        val current: ClientState = state.value
        val page: Page.Scorecard = current.page as? Page.Scorecard ?: return
        if (current.submitting || current.scoring == scoring) return
        mutableState.update { it.copy(scoring = scoring) }
        refreshProtocol(page.board.id)
    }

    private fun refreshProtocol(id: Int) {
        val current: ClientState = state.value
        val page: Page.Scorecard = current.page as? Page.Scorecard ?: return
        val previous: Protocol? = page.load.value?.takeIf { it.scoring == current.scoring }
        updatePage<Page.Scorecard> { it.copy(load = Load(previous)) }
        onPage {
            val load: Load<Protocol> = read(previous) { api.protocol(current.server, id, current.scoring) }
            updatePage<Page.Scorecard> { it.copy(board = load.value?.board ?: it.board, load = load) }
        }
    }

    fun editEntry(entry: Entry? = null) {
        if (state.value.submitting) return
        val page: Page.Scorecard = state.value.page as? Page.Scorecard ?: return
        val protocol: Protocol = page.load.value ?: return
        val draft: EntryDraft =
            entry?.let(EntryDraft::from) ?: EntryDraft(
                playerId =
                    protocol.players
                        .singleOrNull()
                        ?.id
                        .orEmpty(),
            )
        mutableState.update { it.copy(form = Form.ScoreEntry(draft, editing = entry != null)) }
    }

    fun updateEntry(draft: EntryDraft) {
        updateForm<Form.ScoreEntry> { it.copy(draft = draft, confirm = false, error = null) }
    }

    fun cancelEntryConfirmation() {
        updateForm<Form.ScoreEntry> { it.copy(confirm = false) }
    }

    fun saveEntry() {
        val page: Page.Scorecard = state.value.page as? Page.Scorecard ?: return
        val protocol: Protocol = page.load.value ?: return
        val form: Form.ScoreEntry = state.value.form as? Form.ScoreEntry ?: return
        val request: EntryRequest = form.draft.request() ?: return
        if (form.verify) return
        if (!form.confirm && protocol.entries.any { it.entry.writer.id == form.draft.playerId }) {
            updateForm<Form.ScoreEntry> { it.copy(confirm = true) }
            return
        }
        val server: String = state.value.server
        submit(
            onError = { error ->
                updateForm<Form.ScoreEntry> { it.copy(error = writeMessage(error), confirm = false, verify = uncertain(error)) }
            },
        ) {
            val entries: List<ScoredEntry> = api.saveEntry(server, page.board.id, form.draft.playerId, request, protocol.scoring)
            updatePage<Page.Scorecard> { it.copy(load = Load(protocol.copy(entries = entries), loading = false)) }
            mutableState.update { it.copy(form = null) }
            refreshProtocol(page.board.id)
        }
    }

    fun verifyEntry() {
        val page: Page.Scorecard = state.value.page as? Page.Scorecard ?: return
        val form: Form.ScoreEntry = state.value.form as? Form.ScoreEntry ?: return
        val request: EntryRequest = form.draft.request() ?: return
        val current: ClientState = state.value
        submit(onError = { error -> updateForm<Form.ScoreEntry> { it.copy(error = message(error)) } }) {
            val protocol: Protocol = api.protocol(current.server, page.board.id, current.scoring)
            updatePage<Page.Scorecard> { it.copy(load = Load(protocol, loading = false)) }
            if (protocol.entries.any { it.entry.writer.id == form.draft.playerId && request.matches(it.entry) }) {
                mutableState.update { it.copy(form = null) }
            } else {
                updateForm<Form.ScoreEntry> { it.copy(verify = false, error = "Изменение пока не появилось в протоколе.") }
            }
        }
    }

    fun openAnalysis(board: Board) {
        if (state.value.submitting) return
        mutableState.update { it.copy(page = Page.Analysis(board)) }
        loadAnalysis()
    }

    fun loadAnalysis() {
        if (state.value.submitting) return
        val page: Page.Analysis = state.value.page as? Page.Analysis ?: return
        val server: String = state.value.server
        updatePage<Page.Analysis> { it.copy(load = Load(it.load.value), polling = false) }
        onPage {
            val load: Load<DealAnalysis> = read(page.load.value) { api.analysis(server, page.board.id) }
            updatePage<Page.Analysis> {
                it.copy(
                    load = load,
                    verify = it.verify && load.error != null,
                    submitError = if (load.error == null) null else it.submitError,
                )
            }
            if (load.error == null && load.value?.status == AnalysisStatus.PENDING) pollAnalysis(server, page.board.id)
        }
    }

    fun changeHand(
        direction: Direction,
        hand: String,
    ) {
        updatePage<Page.Analysis> {
            it.copy(draft = it.draft.withHand(direction, hand), preview = null, previewError = null, submitError = null)
        }
    }

    fun preview() {
        val page: Page.Analysis = validDraft() ?: return
        val server: String = state.value.server
        updatePage<Page.Analysis> { it.copy(previewing = true, previewError = null, preview = null) }
        onPage {
            val load: Load<TrickTable> = read { api.preview(server, page.draft) }
            updatePage<Page.Analysis> { it.copy(previewing = false, previewError = load.error, preview = load.value) }
        }
    }

    fun saveDeal() {
        val page: Page.Analysis = validDraft() ?: return
        if (page.verify) return
        val server: String = state.value.server
        updatePage<Page.Analysis> { it.copy(submitError = null) }
        submit(
            onError = { error -> updatePage<Page.Analysis> { it.copy(submitError = writeMessage(error), verify = uncertain(error)) } },
        ) {
            val analysis: DealAnalysis = api.saveDeal(server, page.board.id, page.draft)
            updatePage<Page.Analysis> { it.copy(load = Load(analysis, loading = false), preview = null, previewError = null) }
            if (analysis.status == AnalysisStatus.PENDING) onPage { pollAnalysis(server, page.board.id) }
        }
    }

    private fun validDraft(): Page.Analysis? {
        val page: Page.Analysis = state.value.page as? Page.Analysis ?: return null
        if (state.value.submitting || page.load.loading || page.load.value != null || page.previewing) return null
        updatePage<Page.Analysis> { it.copy(showErrors = true) }
        return page.takeIf { it.draft.errors().isEmpty() }
    }

    private suspend fun pollAnalysis(
        server: String,
        boardId: Int,
    ) {
        updatePage<Page.Analysis> { it.copy(polling = true) }
        repeat(POLL_ATTEMPTS) {
            delay(POLL_INTERVAL_MS)
            val page: Page.Analysis = state.value.page as? Page.Analysis ?: return
            val load: Load<DealAnalysis> = read(page.load.value) { api.analysis(server, boardId) }
            updatePage<Page.Analysis> { it.copy(load = load) }
            if (load.error != null || load.value?.status != AnalysisStatus.PENDING) {
                updatePage<Page.Analysis> { it.copy(polling = false) }
                return
            }
        }
        updatePage<Page.Analysis> { it.copy(polling = false) }
    }

    private fun onPage(block: suspend () -> Unit) {
        pageJob?.cancel()
        pageJob = viewModelScope.launch { block() }
    }

    private fun submit(
        onError: (Exception) -> Unit,
        block: suspend () -> Unit,
    ) {
        if (state.value.submitting) return
        mutableState.update { it.copy(submitting = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                onError(error)
            } finally {
                mutableState.update { it.copy(submitting = false) }
            }
        }
    }

    private suspend fun <T> read(
        previous: T? = null,
        block: suspend () -> T?,
    ): Load<T> =
        try {
            Load(block(), loading = false)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Load(previous, loading = false, error = message(error))
        }

    private inline fun <reified T : Page> updatePage(change: (T) -> T) {
        mutableState.update { current -> (current.page as? T)?.let { current.copy(page = change(it)) } ?: current }
    }

    private inline fun <reified T : Form> updateForm(change: (T) -> T) {
        mutableState.update { current -> (current.form as? T)?.let { current.copy(form = change(it)) } ?: current }
    }

    private fun uncertain(error: Exception): Boolean = error !is ApiFailure || error.status >= 500

    private fun writeMessage(error: Exception): String = if (uncertain(error)) UNKNOWN_WRITE else message(error)

    private fun message(error: Exception): String =
        when ((error as? ApiFailure)?.status) {
            400 -> "Сервер отклонил данные. Проверьте поля формы."
            404 -> "Запись на сервере не найдена. Обновите экран."
            502 -> "Не удалось рассчитать взятки. Попробуйте ещё раз."
            503 -> "Сервис минимакса временно недоступен."
            504 -> "Расчёт занял слишком много времени. Попробуйте ещё раз."
            null -> "Не удалось получить ответ сервера. Проверьте подключение и адрес."
            else -> "Сервер вернул ошибку. Попробуйте ещё раз."
        }
}
