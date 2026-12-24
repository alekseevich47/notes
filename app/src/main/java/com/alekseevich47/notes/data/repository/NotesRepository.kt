package com.alekseevich47.notes.data.repository

import android.content.Context
import android.util.LruCache
import androidx.room.withTransaction
import com.alekseevich47.notes.data.local.NoteDao
import com.alekseevich47.notes.data.local.NoteEntity
import com.alekseevich47.notes.data.local.NotesDatabase
import com.alekseevich47.notes.data.reminders.ReminderRepository
import com.alekseevich47.notes.data.secure.NotesPrefs
import com.alekseevich47.notes.domain.Note
import com.alekseevich47.notes.domain.NoteAi
import com.alekseevich47.notes.domain.NoteAiView
import com.alekseevich47.notes.domain.NoteDocument
import com.alekseevich47.notes.domain.NoteDocuments
import com.alekseevich47.notes.domain.NoteListItem
import com.alekseevich47.notes.log.AppLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotesRepository @Inject constructor(
    private val dao: NoteDao,
    private val database: NotesDatabase,
    private val reminders: ReminderRepository,
    @ApplicationContext private val context: Context,
) {
    private val listItems = LruCache<Long, Pair<Long, NoteListItem>>(256)

    fun observe(query: String, fromMs: Long?, toMs: Long?): Flow<List<NoteListItem>> {
        val needle = escapeSearchNeedle(query.trim().lowercase(Locale.getDefault()))
        return dao.observe(fromMs, toMs, needle)
            .map { rows -> rows.map { it.toListItem() } }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    /** Visible title and search blob only. Hidden spans are already absent from the blob. */
    suspend fun searchCorpus(fromMs: Long?, toMs: Long?): List<com.alekseevich47.notes.ai.SearchDoc> {
        return withContext(Dispatchers.Default) {
            dao.list(fromMs, toMs).map { row ->
                com.alekseevich47.notes.ai.SearchDoc(
                    id = row.id,
                    title = row.title,
                    text = row.searchBlob,
                )
            }
        }
    }

    suspend fun listItems(fromMs: Long?, toMs: Long?): List<NoteListItem> {
        return withContext(Dispatchers.Default) {
            dao.list(fromMs, toMs).map { it.toListItem() }
        }
    }

    suspend fun get(id: Long): LoadedNote? {
        val row = dao.get(id) ?: return null
        val decoded = NoteDocuments.read(row.body)
        if (decoded.unreadable) AppLog.e(TAG, "note json unreadable id=$id")
        return LoadedNote(row.toDomain(decoded.document), decoded.unreadable)
    }

    suspend fun nextSeq(): Int = dao.maxSeq() + 1

    suspend fun create(
        title: String? = null,
        document: NoteDocument = NoteDocument(),
        audioPath: String? = null,
    ): Long {
        try {
            val seq = nextSeq()
            val resolved = title?.takeIf { it.isNotBlank() } ?: "Заметка #$seq"
            val now = System.currentTimeMillis()
            return dao.insert(
                NoteEntity(
                    title = resolved,
                    body = NoteDocuments.encode(document),
                    searchBlob = NoteDocuments.searchBlob(resolved, document),
                    audioPath = audioPath,
                    createdAt = now,
                    updatedAt = now,
                    seq = seq,
                ),
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            AppLog.e(TAG, "save failed id=-1", error)
            throw error
        }
    }

    suspend fun save(note: Note) {
        try {
            val current = dao.get(note.id) ?: return
            val written = withContext(Dispatchers.Default) {
                if (
                    NoteDocuments.sameStored(
                        storedTitle = current.title,
                        storedBody = current.body,
                        storedAudio = current.audioPath,
                        title = note.title,
                        document = note.document,
                        audioPath = note.audioPath,
                    )
                ) {
                    null
                } else {
                    NoteDocuments.encode(note.document) to NoteDocuments.searchBlob(note.title, note.document)
                }
            } ?: return
            dao.updateContent(
                id = note.id,
                title = note.title,
                body = written.first,
                searchBlob = written.second,
                audioPath = note.audioPath,
                updatedAt = System.currentTimeMillis(),
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            AppLog.e(TAG, "save failed id=${note.id}", error)
            throw error
        }
    }

    /**
     * Rewrites searchBlob once so hidden spans indexed by older builds drop out.
     * The prefs flag is set only after every row is updated.
     */
    suspend fun reindexSearchIfNeeded() {
        withContext(Dispatchers.IO) {
            val prefs = NotesPrefs.open(context)
            if (prefs.getBoolean(NotesPrefs.SEARCH_INDEX_V2, false)) return@withContext
            try {
                val rows = dao.all()
                for (row in rows) {
                    val blob = NoteDocuments.searchBlob(row.title, NoteDocuments.decode(row.body))
                    dao.updateSearchBlob(row.id, blob)
                }
                prefs.edit().putBoolean(NotesPrefs.SEARCH_INDEX_V2, true).commit()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                AppLog.e(TAG, "search reindex failed", error)
            }
        }
    }

    suspend fun saveAi(id: Long, view: NoteAiView?) {
        dao.updateAi(id, view?.let(NoteAi::encode))
    }

    suspend fun delete(id: Long) {
        val row = dao.get(id)
        row?.audioPath?.let { path -> runCatching { File(path).delete() } }
        reminders.deleteForNotes(listOf(id))
        dao.delete(id)
    }

    suspend fun deleteMany(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val idList = ids.toList()
        val rows = dao.getByIds(idList)
        withContext(Dispatchers.IO) {
            for (row in rows) {
                row.audioPath?.let { path -> runCatching { File(path).delete() } }
            }
        }
        database.withTransaction {
            reminders.deleteForNotes(idList)
            dao.deleteByIds(idList)
        }
        AppLog.i(TAG, "deleted count=${rows.size}")
    }

    private fun NoteEntity.toListItem(): NoteListItem {
        val hit = listItems.get(id)
        if (hit != null && hit.first == updatedAt) return hit.second
        val item = NoteListItem(
            id = id,
            title = title,
            preview = NoteDocuments.previewParts(NoteDocuments.decode(body)),
            createdAt = createdAt,
            hasAudio = audioPath != null,
        )
        listItems.put(id, updatedAt to item)
        return item
    }

    private fun NoteEntity.toDomain(document: NoteDocument = NoteDocuments.decode(body)): Note = Note(
        id = id,
        title = title,
        document = document,
        audioPath = audioPath,
        createdAt = createdAt,
        updatedAt = updatedAt,
        seq = seq,
        searchBlob = searchBlob,
        ai = NoteAi.decode(aiBody),
    )

    private companion object {
        const val TAG = "Notes"
    }
}

data class LoadedNote(
    val note: Note,
    val unreadable: Boolean,
)

/** LIKE metacharacters, backslash first so an escaped `%` is not escaped again. */
internal fun escapeSearchNeedle(needle: String): String {
    if (needle.isEmpty()) return needle
    val out = StringBuilder(needle.length)
    for (ch in needle) {
        if (ch == '\\' || ch == '%' || ch == '_') out.append('\\')
        out.append(ch)
    }
    return out.toString()
}
