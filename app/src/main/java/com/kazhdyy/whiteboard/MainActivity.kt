package com.kazhdyy.whiteboard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kazhdyy.whiteboard.data.BoardRepository
import com.kazhdyy.whiteboard.ui.board.WhiteboardScreen
import com.kazhdyy.whiteboard.ui.home.HomeScreen
import com.kazhdyy.whiteboard.ui.home.HomeViewModel
import com.kazhdyy.whiteboard.ui.theme.KazhdyyTheme
import com.kazhdyy.whiteboard.update.AppUpdateChecker
import com.kazhdyy.whiteboard.update.AppUpdateInfo
import java.io.File

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val storageDir = File(filesDir, "kazhdyy_boards")

        setContent {
            KazhdyyTheme {
                val repository = remember(storageDir) { BoardRepository(storageDir = storageDir) }
                val homeViewModel: HomeViewModel = viewModel(
                    factory = HomeViewModel.Factory(repository),
                )
                val uiState by homeViewModel.uiState.collectAsState()
                var activeBoardId by rememberSaveable { mutableStateOf<String?>(null) }
                var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
                var updateDismissedForSession by remember { mutableStateOf(false) }

                // Check silently in the background every time the app opens (no persisted skip).
                LaunchedEffect(Unit) {
                    val found = AppUpdateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
                    if (found != null) {
                        availableUpdate = found
                    }
                }

                val currentBoardId = activeBoardId
                if (currentBoardId == null) {
                    HomeScreen(
                        uiState = uiState,
                        availableUpdate = if (updateDismissedForSession) null else availableUpdate,
                        onAcceptUpdate = { _ ->
                            // Download & install runs directly inside UpdateAvailableDialog with progress bar.
                        },
                        onDismissUpdate = {
                            updateDismissedForSession = true
                        },
                        onCreateBoard = { customName, dotColorHex ->
                            homeViewModel.createAndOpenBoard(customName, dotColorHex) { createdId ->
                                activeBoardId = createdId
                            }
                        },
                        onChangeDotColor = { boardId, dotColorHex ->
                            homeViewModel.updateBoardDotColor(boardId, dotColorHex)
                        },
                        onOpenBoard = { boardId ->
                            activeBoardId = boardId
                        },
                        onRenameBoard = { boardId, newTitle ->
                            homeViewModel.renameBoard(boardId, newTitle)
                        },
                        onDeleteBoard = { boardId ->
                            homeViewModel.deleteBoard(boardId)
                        },
                        onSearchQueryChange = { homeViewModel.setSearchQuery(it) },
                        onFilterChange = { homeViewModel.setFilter(it) },
                        onToggleStarred = { boardId, starred ->
                            homeViewModel.toggleStarred(boardId, starred)
                        },
                        onDismissError = { homeViewModel.clearError() },
                    )
                } else {
                    WhiteboardScreen(
                        boardId = currentBoardId,
                        repository = repository,
                        onNavigateBack = {
                            activeBoardId = null
                            homeViewModel.refreshBoards()
                        },
                    )
                }
            }
        }
    }
}
