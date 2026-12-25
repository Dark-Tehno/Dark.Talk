package com.example.ui.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Bot
import com.example.data.model.Chat
import com.example.data.model.User
import com.example.data.model.WsEvent
import com.example.data.network.WsConnectionState
import com.example.data.repository.DarkTalkRepository
import com.example.data.repository.Resource
import com.example.util.MediaUrlUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class ChatFilter {
    ALL,
    DIRECT,
    GROUPS,
    UNREAD
}

data class ChatsUiState(
    val chats: List<Chat> = emptyList(),
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val activeFilter: ChatFilter = ChatFilter.ALL,
    val isDirectDialogOpen: Boolean = false,
    val isGroupDialogOpen: Boolean = false,
    val userSearchResults: List<User> = emptyList(),
    /** Боты из того же поиска (показываются только в диалоге нового личного чата). */
    val userSearchBots: List<Bot> = emptyList(),
    val isSearchingUsers: Boolean = false,
    /** У аккаунта есть доступ к ботам: иначе бот-чаты и кнопки ботов скрыты. */
    val botAccess: Boolean = false,
    val isBotDialogOpen: Boolean = false,
    val selectedGroupMembers: List<User> = emptyList(),
    val wsState: WsConnectionState = WsConnectionState.DISCONNECTED,
    val errorMessage: String? = null,
    val createdChatId: Long? = null,
    val createdChatTitle: String? = null
)

class ChatsViewModel(private val repository: DarkTalkRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatsUiState(botAccess = repository.botAccess.value))
    val uiState: StateFlow<ChatsUiState> = _uiState.asStateFlow()

    private val myId: Long get() = repository.preferencesManager.userId

    // После первой успешной загрузки с сервера Room-кэш больше не перетирает состояние.
    private var networkLoaded = false
    private var searchJob: Job? = null

    private fun List<Chat>.sortedByActivity(): List<Chat> = sortedByDescending { chat ->
        MediaUrlUtils.parseIsoMillis(chat.lastMessage?.createdAt ?: chat.updatedAt ?: chat.createdAt) ?: 0L
    }

    init {
        viewModelScope.launch {
            repository.cachedChats.collect { cached ->
                if (!networkLoaded && cached.isNotEmpty()) {
                    _uiState.update { it.copy(chats = cached.sortedByActivity()) }
                }
            }
        }

        viewModelScope.launch {
            var previous = repository.botAccess.value
            repository.botAccess.collect { allowed ->
                _uiState.update { st ->
                    st.copy(
                        botAccess = allowed,
                        chats = if (allowed) st.chats else st.chats.filter { it.chatType != "bot" },
                        userSearchBots = if (allowed) st.userSearchBots else emptyList(),
                        isBotDialogOpen = st.isBotDialogOpen && allowed
                    )
                }
                if (allowed && !previous) loadChats(isBackground = true)
                previous = allowed
            }
        }

        viewModelScope.launch {
            var previousState = WsConnectionState.DISCONNECTED
            repository.wsConnectionState.collect { state ->
                _uiState.update { it.copy(wsState = state) }
                if (previousState != WsConnectionState.CONNECTED && state == WsConnectionState.CONNECTED) {
                    loadChats(isBackground = true)
                }
                previousState = state
            }
        }

        viewModelScope.launch {
            while (isActive) {
                delay(60_000)
                loadChats(isBackground = true)
            }
        }

        viewModelScope.launch {
            repository.wsEvents.collect { event -> handleWsEvent(event) }
        }

        loadChats()
    }

    fun loadChats(isBackground: Boolean = false) {
        viewModelScope.launch {
            if (!isBackground) {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            }
            when (val result = repository.getChats()) {
                is Resource.Success -> {
                    networkLoaded = true
                    _uiState.update { it.copy(chats = result.data.sortedByActivity(), isLoading = false) }
                }
                is Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = if (!isBackground) result.message else it.errorMessage
                        )
                    }
                }
                is Resource.Loading -> {}
            }
        }
    }

    private fun handleWsEvent(event: WsEvent) {
        when (event) {
            is WsEvent.ChatCreated -> {
                if (event.chat.chatType == "bot" && !_uiState.value.botAccess) return
                val list = _uiState.value.chats.toMutableList()
                val index = list.indexOfFirst { it.id == event.chatId }
                if (index != -1) list[index] = event.chat else list.add(0, event.chat)
                _uiState.update { it.copy(chats = list.sortedByActivity()) }
            }
            is WsEvent.MessageCreated -> {
                val list = _uiState.value.chats.toMutableList()
                val index = list.indexOfFirst { it.id == event.chatId }
                if (index != -1) {
                    val existing = list.removeAt(index)
                    val isOwn = event.message.sender?.id == myId
                    val isOpenRoom = repository.webSocketManager.activeChatRoomId == event.chatId
                    val unread = if (isOwn || isOpenRoom) existing.unreadCount else existing.unreadCount + 1
                    list.add(0, existing.copy(lastMessage = event.message, unreadCount = unread))
                    _uiState.update { it.copy(chats = list) }
                } else {
                    loadChats(isBackground = true)
                }
            }
            is WsEvent.MessageUpdated -> {
                _uiState.update { state ->
                    state.copy(chats = state.chats.map { chat ->
                        if (chat.id == event.chatId && chat.lastMessage?.id == event.message.id) {
                            chat.copy(lastMessage = event.message)
                        } else chat
                    })
                }
            }
            is WsEvent.MessageDeleted -> {
                // последним могло быть удалённое сообщение: подтягиваем актуальный список
                val wasLast = _uiState.value.chats.any { it.id == event.chatId && it.lastMessage?.id == event.messageId }
                if (wasLast) loadChats(isBackground = true)
            }
            is WsEvent.MessageRead -> {
                if (event.userId == myId) {
                    _uiState.update { state ->
                        state.copy(chats = state.chats.map { chat ->
                            if (chat.id == event.chatId) chat.copy(unreadCount = 0) else chat
                        })
                    }
                }
            }
            else -> {}
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    /** С задержкой 300 мс: раньше на каждую букву уходил запрос, ответы могли прийти не по порядку. */
    fun searchUsers(query: String) {
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(userSearchResults = emptyList(), userSearchBots = emptyList(), isSearchingUsers = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            _uiState.update { it.copy(isSearchingUsers = true) }
            when (val res = repository.searchUsersAndBots(query)) {
                is Resource.Success -> _uiState.update {
                    it.copy(
                        userSearchResults = res.data.users.filter { u -> u.id != myId },
                        userSearchBots = res.data.bots,
                        isSearchingUsers = false
                    )
                }
                else -> _uiState.update { it.copy(userSearchResults = emptyList(), userSearchBots = emptyList(), isSearchingUsers = false) }
            }
        }
    }

    fun toggleSelectGroupMember(user: User) {
        _uiState.update { state ->
            val list = state.selectedGroupMembers.toMutableList()
            if (list.any { it.id == user.id }) list.removeAll { it.id == user.id } else list.add(user)
            state.copy(selectedGroupMembers = list)
        }
    }

    fun removeGroupMember(user: User) {
        _uiState.update { it.copy(selectedGroupMembers = it.selectedGroupMembers.filterNot { m -> m.id == user.id }) }
    }

    fun onFilterChanged(filter: ChatFilter) {
        _uiState.update { it.copy(activeFilter = filter) }
    }

    fun openDirectDialog() {
        _uiState.update { it.copy(isDirectDialogOpen = true, userSearchResults = emptyList(), userSearchBots = emptyList(), errorMessage = null) }
    }

    fun closeDirectDialog() {
        searchJob?.cancel()
        _uiState.update { it.copy(isDirectDialogOpen = false, userSearchResults = emptyList(), userSearchBots = emptyList(), errorMessage = null) }
    }

    fun openGroupDialog() {
        _uiState.update {
            it.copy(isGroupDialogOpen = true, userSearchResults = emptyList(), selectedGroupMembers = emptyList(), errorMessage = null)
        }
    }

    fun closeGroupDialog() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(isGroupDialogOpen = false, userSearchResults = emptyList(), selectedGroupMembers = emptyList(), errorMessage = null)
        }
    }

    fun openBotDialog() {
        if (!_uiState.value.botAccess) return
        _uiState.update { it.copy(isBotDialogOpen = true, errorMessage = null) }
    }

    fun closeBotDialog() {
        _uiState.update { it.copy(isBotDialogOpen = false, errorMessage = null) }
    }

    /** Запуск бота по bot_id: сервер сам создаёт чат и сообщение /start, чат открываем сразу по ответу. */
    fun startBot(botId: String) {
        val id = botId.trim()
        if (id.isEmpty() || !_uiState.value.botAccess) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repository.startBot(id)) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isBotDialogOpen = false,
                            isDirectDialogOpen = false,
                            userSearchResults = emptyList(),
                            userSearchBots = emptyList(),
                            createdChatId = result.data.chatId,
                            createdChatTitle = result.data.bot?.name?.takeIf { n -> n.isNotBlank() } ?: id
                        )
                    }
                    loadChats(isBackground = true)
                }
                is Resource.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                is Resource.Loading -> {}
            }
        }
    }

    /** Остановить бота: чат с ним исчезает из списка (и из локальной базы). */
    fun stopBot(chat: Chat) {
        val botId = chat.bot?.botId?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            when (val result = repository.stopBot(botId, chat.id)) {
                is Resource.Success -> _uiState.update { st -> st.copy(chats = st.chats.filter { it.id != chat.id }) }
                is Resource.Error -> _uiState.update { it.copy(errorMessage = result.message) }
                is Resource.Loading -> {}
            }
        }
    }

    fun createDirectChat(participantName: String) {
        if (participantName.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repository.createDirectChat(participantName)) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isDirectDialogOpen = false,
                            userSearchResults = emptyList(),
                            createdChatId = result.data,
                            createdChatTitle = participantName.trim()
                        )
                    }
                    loadChats(isBackground = true)
                }
                is Resource.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                is Resource.Loading -> {}
            }
        }
    }

    fun createGroupChat(participantNames: String, title: String?, desc: String?) {
        if (participantNames.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Add at least one participant") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repository.createGroupChat(participantNames, title, desc)) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isGroupDialogOpen = false,
                            userSearchResults = emptyList(),
                            selectedGroupMembers = emptyList(),
                            createdChatId = result.data,
                            createdChatTitle = title?.takeIf { t -> t.isNotBlank() } ?: "Group #${result.data}"
                        )
                    }
                    loadChats(isBackground = true)
                }
                is Resource.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                is Resource.Loading -> {}
            }
        }
    }

    /**
     * README: удалять чат целиком может только admin/owner. Обычный участник группы
     * должен выйти (DELETE /participants/{свой id}/), иначе сервер вернёт ошибку.
     */
    fun deleteOrLeaveChat(chat: Chat) {
        val myRole = chat.participants.firstOrNull { it.user?.id == myId }?.role?.lowercase()
        val canDelete = chat.chatType != "group" || myRole == "owner" || myRole == "admin"
        viewModelScope.launch {
            val error: String? = if (canDelete) {
                (repository.deleteChat(chat.id) as? Resource.Error)?.message
            } else {
                (repository.leaveOrRemoveParticipant(chat.id, myId) as? Resource.Error)?.message
            }
            if (error == null) {
                if (!canDelete) {
                    repository.database.chatDao().deleteChatById(chat.id)
                    repository.database.messageDao().deleteMessagesForChat(chat.id)
                }
                _uiState.update { state -> state.copy(chats = state.chats.filter { it.id != chat.id }) }
            } else {
                _uiState.update { it.copy(errorMessage = error) }
            }
        }
    }

    fun clearCreatedChatId() {
        _uiState.update { it.copy(createdChatId = null, createdChatTitle = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
