package com.kazhdyy.whiteboard.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kazhdyy.whiteboard.data.BoardRepository
import com.kazhdyy.whiteboard.model.BoardSummary
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_DOT_COLOR_HEX
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_TITLE
import com.kazhdyy.whiteboard.model.StrokeData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HomeBoardFilter(val label: String) {
    ALL("All"),
    STARRED("Starred"),
    SUBJECTS("Subjects"),
}

data class HomeUiState(
    val boards: List<BoardSummary> = emptyList(),
    val previewStrokesByBoardId: Map<String, List<StrokeData>> = emptyMap(),
    val searchQuery: String = "",
    val activeFilter: HomeBoardFilter = HomeBoardFilter.ALL,
    val isLoading: Boolean = true,
    val isMutating: Boolean = false,
    val errorMessage: String? = null,
) {
    val visibleBoards: List<BoardSummary>
        get() {
            val filteredByTab = when (activeFilter) {
                HomeBoardFilter.ALL -> boards
                HomeBoardFilter.STARRED -> boards.filter { it.isStarred }
                HomeBoardFilter.SUBJECTS -> boards.filter {
                    !it.title.equals(DEFAULT_BOARD_TITLE, ignoreCase = true)
                }
            }
            val q = searchQuery.trim()
            return if (q.isEmpty()) {
                filteredByTab
            } else {
                filteredByTab.filter { it.title.contains(q, ignoreCase = true) }
            }
        }
}

class HomeViewModel(
    private val repository: BoardRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        refreshBoards()
    }

    fun refreshBoards() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.boards.isEmpty(), errorMessage = null) }
            runCatching { repository.listBoards() }
                .onSuccess { list ->
                    _uiState.update { it.copy(boards = list, isLoading = false) }
                    loadPreviews(list)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to load whiteboards",
                        )
                    }
                }
        }
    }

    private fun loadPreviews(boards: List<BoardSummary>) {
        viewModelScope.launch {
            val map = LinkedHashMap<String, List<StrokeData>>()
            for (summary in boards) {
                if (summary.totalStrokeCount <= 0) continue
                val doc = runCatching { repository.loadBoard(summary.id) }.getOrNull() ?: continue
                val strokes = doc.pages.lastOrNull { p ->
                    p.strokes.any { !it.isEraser }
                }?.strokes
                    ?.filter { !it.isEraser }
                    ?.takeLast(120)
                    .orEmpty()
                if (strokes.isNotEmpty()) {
                    map[summary.id] = strokes
                }
            }
            _uiState.update { it.copy(previewStrokesByBoardId = map) }
        }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setFilter(filter: HomeBoardFilter) {
        _uiState.update { it.copy(activeFilter = filter) }
    }

    fun toggleStarred(boardId: String, currentlyStarred: Boolean) {
        viewModelScope.launch {
            runCatching { repository.setBoardStarred(boardId, !currentlyStarred) }
                .onSuccess {
                    val updatedList = repository.listBoards()
                    _uiState.update { it.copy(boards = updatedList) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Failed to update board") }
                }
        }
    }

    fun updateBoardDotColor(boardId: String, dotColorHex: String) {
        viewModelScope.launch {
            runCatching { repository.setBoardDotColor(boardId, dotColorHex) }
                .onSuccess {
                    val updatedList = repository.listBoards()
                    _uiState.update { it.copy(boards = updatedList) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Failed to update dot color") }
                }
        }
    }

    fun createAndOpenBoard(
        customName: String?,
        dotColorHex: String = DEFAULT_BOARD_DOT_COLOR_HEX,
        onBoardCreated: (String) -> Unit,
    ) {
        if (_uiState.value.isMutating) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            runCatching { repository.createBoard(rawTitle = customName, dotColorHex = dotColorHex) }
                .onSuccess { created ->
                    val updatedList = repository.listBoards()
                    _uiState.update { it.copy(boards = updatedList, isMutating = false) }
                    onBoardCreated(created.id)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = err.message ?: "Failed to create whiteboard",
                        )
                    }
                }
        }
    }

    fun renameBoard(boardId: String, newTitle: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            runCatching { repository.renameBoard(boardId, newTitle) }
                .onSuccess {
                    val updatedList = repository.listBoards()
                    _uiState.update { it.copy(boards = updatedList, isMutating = false) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = err.message ?: "Failed to rename whiteboard",
                        )
                    }
                }
        }
    }

    fun deleteBoard(boardId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            runCatching { repository.deleteBoard(boardId) }
                .onSuccess {
                    val updatedList = repository.listBoards()
                    _uiState.update { it.copy(boards = updatedList, isMutating = false) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = err.message ?: "Failed to delete whiteboard",
                        )
                    }
                }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    class Factory(
        private val repository: BoardRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
                return HomeViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
