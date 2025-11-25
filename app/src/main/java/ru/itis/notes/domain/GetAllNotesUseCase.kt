package ru.itis.notes.domain

import kotlinx.coroutines.flow.Flow
import ru.itis.notes.domain.NotesRepository
import javax.inject.Inject

class GetAllNotesUseCase @Inject constructor(
    private val repository: NotesRepository
) {
    operator fun invoke(): Flow<List<Note>> {
        return repository.getAllNotes()
    }
}