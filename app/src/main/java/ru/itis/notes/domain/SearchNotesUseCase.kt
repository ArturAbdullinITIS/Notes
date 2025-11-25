package ru.itis.notes.domain

import kotlinx.coroutines.flow.Flow
import ru.itis.notes.domain.NotesRepository
import javax.inject.Inject

class SearchNotesUseCase @Inject constructor(
    private val repository: NotesRepository
) {
    operator fun invoke(query: String): Flow<List<Note>> {
        return repository.searchNotes(query)
    }
}