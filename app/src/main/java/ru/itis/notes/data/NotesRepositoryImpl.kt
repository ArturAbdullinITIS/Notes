package ru.itis.notes.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.itis.notes.domain.ContentItem
import ru.itis.notes.domain.Note
import ru.itis.notes.domain.NotesRepository
import javax.inject.Inject

class NotesRepositoryImpl @Inject constructor(
    private val notesDAO: NotesDAO,
    private val imageFileManager: ImageFileManager
)
    : NotesRepository {
    override suspend fun addNote(
        title: String,
        content: List<ContentItem>,
        isPinned: Boolean,
        updatedAt: Long
    ) {
        val processedContent = content.processForStorage()
        val noteDbModel = NoteDbModel(0, title, updatedAt, isPinned)
        notesDAO.addNoteWithContent(noteDbModel, processedContent)
    }

    override suspend fun deleteNote(noteId: Int) {
        val note = notesDAO.getNote(noteId).toEntity()
        notesDAO.deleteNote(noteId)
        note.content.filterIsInstance<ContentItem.Image>().map { it.url }.forEach {
            imageFileManager.deleteImage(it)
        }
    }

    override suspend fun editNote(note: Note) {
        val oldNote = notesDAO.getNote(note.id).toEntity()

        val oldUrls = oldNote.content.filterIsInstance<ContentItem.Image>().map {
            it.url
        }
        val newUrls = note.content.filterIsInstance<ContentItem.Image>().map {
            it.url
        }
        val removedUrls = oldUrls - newUrls


        removedUrls.forEach {
            imageFileManager.deleteImage(it)
        }

        val processedContent = note.content.processForStorage()
        val processedNote = note.copy(content = processedContent)

        notesDAO.updateNote(processedNote.toDbModel(), processedContent.toContentItemDbModels(note.id))
    }

    override fun getAllNotes(): Flow<List<Note>> {
        return notesDAO.getAllNote().map { it.toEntities() }
    }

    override suspend fun getNote(noteId: Int): Note {
        return notesDAO.getNote(noteId).toEntity()
    }

    override fun searchNotes(query: String): Flow<List<Note>> {
        return notesDAO.searchNotes(query).map {
            it.toEntities()
        }
    }

    override suspend fun switchPinnedStatus(noteId: Int) {
        notesDAO.switchPinnedStatus(noteId)
    }

    private suspend fun List<ContentItem>.processForStorage(): List<ContentItem> {
        return map { contentItem ->
            when(contentItem) {
                is ContentItem.Image -> {
                    if(imageFileManager.isInternal(contentItem.url)) {
                        contentItem
                    } else {
                        val internalPath = imageFileManager.copyImageToInternalStorage(contentItem.url)
                        ContentItem.Image(internalPath)
                    }
                }
                is ContentItem.Text -> {
                    contentItem
                }
            }
        }
    }
}