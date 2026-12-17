package ua.com.merchik.merchik.features.main.chat

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.disposables.CompositeDisposable
import io.reactivex.rxjava3.disposables.Disposable
import io.reactivex.rxjava3.schedulers.Schedulers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.ServerExchange.workmager.ChatReadWorker
import ua.com.merchik.merchik.Utils.text.NativeTextParser
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatMessageItem
import ua.com.merchik.merchik.dataLayer.ContextUI
import ua.com.merchik.merchik.dataLayer.MainRepository
import ua.com.merchik.merchik.dataLayer.ModeUI
import ua.com.merchik.merchik.dataLayer.NameUIRepository
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.database.room.RoomManager
import ua.com.merchik.merchik.features.main.Main.Filters
import ua.com.merchik.merchik.features.main.Main.ItemFilter
import ua.com.merchik.merchik.features.main.Main.MainViewModel

data class ChatConversationState(
    val title: String = "",
    val loading: Boolean = true,
    val loadError: Boolean = false,
    val readError: Boolean = false
)

internal fun conversationFilters(chatId: Int, title: String, search: String = "") = Filters(
    searchText = search,
    items = listOf(ItemFilter(
        title = "Чат", clazz = ChatMessageItem::class, modeUI = ModeUI.ONE_SELECT,
        titleContext = "Чат", subTitleContext = "",
        leftField = "chatId", rightField = "chatId",
        rightValuesRaw = listOf(chatId.toString()),
        rightValuesUI = listOf(title.ifBlank { chatId.toString() }),
        enabled = false
    ))
)

class ChatConversationViewModel @JvmOverloads constructor(
    application: Application,
    savedStateHandle: SavedStateHandle,
    repository: MainRepository = MainRepository(NameUIRepository())
) : MainViewModel(application, repository, repository.nameUIRepository, savedStateHandle) {
    override val table = ChatMessageItem::class
    internal override val usesSharedSelection = false
    private var rows = emptyMap<Long, DataItemUI>()
    var preview = false
        private set
    private val db = RoomManager.SQL_DB
    private val userId = Globals.getCurrentUserId()
    private val session = Globals.getCurrentSessionId()
    var chatId = 0
        private set
    private var history: Disposable? = null
    private val reads = CompositeDisposable()
    private val inFlight = mutableSetOf<Int>()
    private val _state = MutableStateFlow(ChatConversationState())
    val state = _state.asStateFlow()

    init {
        contextUI = ContextUI.CHATS_IN_CONTAINER
        typeWindow = "container"
    }

    override fun getDefaultSortUserFields() = listOf("dt")

    override suspend fun getItems() = rows.values.toList()

    override fun updateFilters() {
        filters = conversationFilters(chatId, state.value.title, uiState.value.filters?.searchText.orEmpty())
    }

    private fun requireAccount() {
        check(userId > 0 && userId == Globals.getCurrentUserId() && db === RoomManager.SQL_DB
            && !session.isNullOrEmpty() && session == Globals.getCurrentSessionId())
    }

    @JvmOverloads
    fun open(id: Int, preview: Boolean = false) {
        this.preview = preview
        if (chatId == id && history?.isDisposed == false) return
        chatId = id
        observeConversation()
    }

    override fun updateContent() {
        if (history?.isDisposed != false) observeConversation()
        else if (!state.value.loading) super.updateContent()
    }

    private fun observeConversation() {
        val id = chatId
        if (id <= 0) return
        history?.dispose()
        _state.value = _state.value.copy(loading = true, loadError = false)
        history = db.chatGrpDao().getById(id)
            .doOnSuccess { requireAccount() }
            .flatMapPublisher { chat ->
                val title = NativeTextParser.parse(chat.nm).text
                var previous = emptyMap<Long, DataItemUI>()
                db.chatDao().observeConversation(id)
                    .observeOn(Schedulers.computation())
                    .map { messages ->
                        requireAccount()
                        // A read acknowledgement invalidates the whole Room query. Reuse unchanged messages.
                        val items = messages.associate { row ->
                            val message = ChatMessageItem(row.id, row.dt ?: 0L, id, row.msg.orEmpty(), row.dtRead ?: 0L)
                            val key = message.id.toLong()
                            key to (previous[key]?.takeIf { it.rawObj.first() == message } ?: message.toDataItem())
                        }
                        previous = items
                        title to items
                    }
            }
            .subscribeOn(Schedulers.io())
            .distinctUntilChanged()
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe({ (title, items) ->
                val initial = _state.value.loading
                rows = items
                _state.value = _state.value.copy(title = title, loading = false)
                if (initial) super.updateContent() else replaceObservedItems(items.values.toList())
            }, { error ->
                _state.value = _state.value.copy(loading = false, loadError = true)
                Globals.writeToMLOG("ERROR", "ChatConversation/load", "chatId=$chatId, error=$error")
            })
    }

    fun markVisibleRead(ids: List<Int>) {
        if (preview || _state.value.loading || _state.value.loadError) return
        val unread = ids.mapNotNull { id ->
            val message = rows[id.toLong()]?.rawObj?.first() as? ChatMessageItem
            message?.takeIf { it.readAt <= 0 && it.id !in inFlight }
        }
        _state.value = _state.value.copy(readError = false)
        if (unread.isEmpty()) return
        unread.forEach { message ->
            inFlight.add(message.id)
            val conversationId = chatId
            reads.add(Completable.fromAction {
                requireAccount()
                // Persist the retry job before acknowledging the read locally.
                ChatReadWorker.enqueue(getApplication(), userId, message.id).result.get()
                requireAccount()
                db.chatDao().markRead(conversationId, message.id, System.currentTimeMillis() / 1000)
            }.subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread())
                .subscribe({ inFlight.remove(message.id) }, { error ->
                    inFlight.remove(message.id)
                    _state.value = _state.value.copy(readError = true)
                    Globals.writeToMLOG("ERROR", "ChatConversation/read", "messageId=${message.id}, error=$error")
                }))
        }
    }

    override fun onCleared() {
        history?.dispose()
        reads.dispose()
        super.onCleared()
    }
}
