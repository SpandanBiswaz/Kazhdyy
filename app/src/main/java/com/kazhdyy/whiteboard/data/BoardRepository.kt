package com.kazhdyy.whiteboard.data

import com.kazhdyy.whiteboard.model.BoardDocument
import com.kazhdyy.whiteboard.model.BoardPage
import com.kazhdyy.whiteboard.model.BoardSummary
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_BACKGROUND_ARGB
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_DOT_COLOR_HEX
import com.kazhdyy.whiteboard.model.DEFAULT_BOARD_TITLE
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Isolated per-subject storage repository.
 *
 * Each whiteboard is stored in its own `board_<id>.json` file so subjects never
 * overlap or overwrite one another, alongside an atomic `boards_index.json` catalog.
 */
class BoardRepository(
    private val storageDir: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()

    private val indexFile: File
        get() = File(storageDir, INDEX_FILE_NAME)

    fun boardFile(boardId: String): File = File(storageDir, "board_$boardId.json")

    suspend fun listBoards(): List<BoardSummary> = withContext(ioDispatcher) {
        mutex.withLock {
            ensureStorageDir()
            loadAndReconcileIndexLocked()
        }
    }

    suspend fun createBoard(
        rawTitle: String? = null,
        backgroundColorArgb: Long = DEFAULT_BOARD_BACKGROUND_ARGB,
        dotColorHex: String = DEFAULT_BOARD_DOT_COLOR_HEX,
    ): BoardDocument = withContext(ioDispatcher) {
        mutex.withLock {
            ensureStorageDir()
            val now = clock()
            val id = UUID.randomUUID().toString()
            val title = normalizeTitle(rawTitle)
            val effectiveDotColor = if (rawTitle.isNullOrBlank()) {
                DEFAULT_BOARD_DOT_COLOR_HEX
            } else {
                dotColorHex.trim().ifBlank { DEFAULT_BOARD_DOT_COLOR_HEX }
            }
            val document = BoardDocument(
                id = id,
                title = title,
                backgroundColorArgb = backgroundColorArgb,
                dotColorHex = effectiveDotColor,
                pages = listOf(BoardPage(id = UUID.randomUUID().toString())),
                createdAtMillis = now,
                updatedAtMillis = now,
            )

            AtomicFileStore.writeUtf8Atomically(
                boardFile(id),
                BoardJsonCodec.encodeBoard(document),
            )

            val current = loadAndReconcileIndexLocked()
                .filterNot { it.id == id }
                .toMutableList()
            current.add(0, document.toSummary())
            writeIndexLocked(current)
            document
        }
    }

    suspend fun loadBoard(boardId: String): BoardDocument? = withContext(ioDispatcher) {
        mutex.withLock {
            ensureStorageDir()
            val file = boardFile(boardId)
            val raw = AtomicFileStore.readUtf8OrNull(file) ?: return@withLock null
            runCatching { BoardJsonCodec.decodeBoard(raw) }.getOrNull()
        }
    }

    suspend fun saveBoard(document: BoardDocument): BoardDocument = withContext(ioDispatcher) {
        mutex.withLock {
            ensureStorageDir()
            val now = clock()
            val normalized = document.copy(
                title = normalizeTitle(document.title),
                pages = document.pages.ifEmpty {
                    listOf(BoardPage(id = UUID.randomUUID().toString()))
                },
                updatedAtMillis = now,
            )

            AtomicFileStore.writeUtf8Atomically(
                boardFile(normalized.id),
                BoardJsonCodec.encodeBoard(normalized),
            )

            val updatedList = loadAndReconcileIndexLocked()
                .filterNot { it.id == normalized.id }
                .toMutableList()
            updatedList.add(0, normalized.toSummary())
            writeIndexLocked(updatedList)
            normalized
        }
    }

    suspend fun renameBoard(boardId: String, rawNewTitle: String): BoardSummary? =
        withContext(ioDispatcher) {
            mutex.withLock {
                ensureStorageDir()
                val file = boardFile(boardId)
                val raw = AtomicFileStore.readUtf8OrNull(file) ?: return@withLock null
                val existing = runCatching { BoardJsonCodec.decodeBoard(raw) }.getOrNull()
                    ?: return@withLock null

                val updated = existing.copy(
                    title = normalizeTitle(rawNewTitle),
                    updatedAtMillis = clock(),
                )
                AtomicFileStore.writeUtf8Atomically(
                    file,
                    BoardJsonCodec.encodeBoard(updated),
                )

                val summary = updated.toSummary()
                val updatedList = loadAndReconcileIndexLocked()
                    .filterNot { it.id == boardId }
                    .toMutableList()
                updatedList.add(0, summary)
                writeIndexLocked(updatedList)
                summary
            }
        }

    suspend fun setBoardStarred(boardId: String, starred: Boolean): BoardSummary? =
        withContext(ioDispatcher) {
            mutex.withLock {
                ensureStorageDir()
                val file = boardFile(boardId)
                val raw = AtomicFileStore.readUtf8OrNull(file) ?: return@withLock null
                val existing = runCatching { BoardJsonCodec.decodeBoard(raw) }.getOrNull()
                    ?: return@withLock null

                val updated = existing.copy(isStarred = starred)
                AtomicFileStore.writeUtf8Atomically(
                    file,
                    BoardJsonCodec.encodeBoard(updated),
                )

                val summary = updated.toSummary()
                val updatedList = loadAndReconcileIndexLocked()
                    .filterNot { it.id == boardId }
                    .toMutableList()
                updatedList.add(0, summary)
                writeIndexLocked(updatedList)
                summary
            }
        }

    suspend fun setBoardDotColor(boardId: String, dotColorHex: String): BoardSummary? =
        withContext(ioDispatcher) {
            mutex.withLock {
                ensureStorageDir()
                val file = boardFile(boardId)
                val raw = AtomicFileStore.readUtf8OrNull(file) ?: return@withLock null
                val existing = runCatching { BoardJsonCodec.decodeBoard(raw) }.getOrNull()
                    ?: return@withLock null

                val normalizedColor = dotColorHex.trim().ifBlank { DEFAULT_BOARD_DOT_COLOR_HEX }
                val updated = existing.copy(dotColorHex = normalizedColor)
                AtomicFileStore.writeUtf8Atomically(
                    file,
                    BoardJsonCodec.encodeBoard(updated),
                )

                val summary = updated.toSummary()
                val updatedList = loadAndReconcileIndexLocked()
                    .filterNot { it.id == boardId }
                    .toMutableList()
                updatedList.add(0, summary)
                writeIndexLocked(updatedList)
                summary
            }
        }

    suspend fun deleteBoard(boardId: String): Boolean = withContext(ioDispatcher) {
        mutex.withLock {
            ensureStorageDir()
            val file = boardFile(boardId)
            val tempFile = File(storageDir, "${file.name}.tmp")
            val existed = file.exists()
            if (file.exists()) {
                file.delete()
            }
            if (tempFile.exists()) {
                tempFile.delete()
            }

            val updatedList = loadAndReconcileIndexLocked()
                .filterNot { it.id == boardId }
            writeIndexLocked(updatedList)
            existed
        }
    }

    private fun ensureStorageDir() {
        if (!storageDir.exists()) {
            storageDir.mkdirs()
        }
    }

    private fun loadAndReconcileIndexLocked(): List<BoardSummary> {
        val indexed = AtomicFileStore.readUtf8OrNull(indexFile)
            ?.let { raw -> runCatching { BoardJsonCodec.decodeIndex(raw) }.getOrNull() }
            ?: emptyList()

        val diskBoardFiles = storageDir.listFiles { file ->
            file.isFile && file.name.startsWith("board_") && file.name.endsWith(".json")
        }?.associateBy { file ->
            file.name.removePrefix("board_").removeSuffix(".json")
        } ?: emptyMap()

        val byId = LinkedHashMap<String, BoardSummary>()
        for (summary in indexed) {
            if (diskBoardFiles.containsKey(summary.id)) {
                byId[summary.id] = summary
            }
        }

        var recoveredAny = false
        for ((id, file) in diskBoardFiles) {
            if (!byId.containsKey(id)) {
                val doc = AtomicFileStore.readUtf8OrNull(file)
                    ?.let { raw -> runCatching { BoardJsonCodec.decodeBoard(raw) }.getOrNull() }
                if (doc != null) {
                    byId[id] = doc.toSummary()
                    recoveredAny = true
                }
            }
        }

        val sorted = byId.values.sortedByDescending { it.updatedAtMillis }
        if (recoveredAny || sorted.size != indexed.size) {
            writeIndexLocked(sorted)
        }
        return sorted
    }

    private fun writeIndexLocked(summaries: List<BoardSummary>) {
        val sorted = summaries.sortedByDescending { it.updatedAtMillis }
        AtomicFileStore.writeUtf8Atomically(
            indexFile,
            BoardJsonCodec.encodeIndex(sorted),
        )
    }

    companion object {
        private const val INDEX_FILE_NAME = "boards_index.json"

        fun normalizeTitle(rawTitle: String?): String {
            val trimmed = rawTitle?.trim().orEmpty()
            return trimmed.ifEmpty { DEFAULT_BOARD_TITLE }
        }
    }
}
