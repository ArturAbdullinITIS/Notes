package ru.itis.notes.presentation.screens.editing

import android.content.Context
import android.net.Uri
import androidx.core.content.contentValuesOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.itis.notes.data.NotesRepositoryImpl
import ru.itis.notes.domain.AddNoteUseCase
import ru.itis.notes.domain.ContentItem
import ru.itis.notes.domain.ContentItem.*
import ru.itis.notes.domain.DeleteNoteUseCase
import ru.itis.notes.domain.EditNoteUseCase
import ru.itis.notes.domain.GetNoteUseCase
import ru.itis.notes.domain.Note
import ru.itis.notes.presentation.navigation.Screen
import ru.itis.notes.presentation.screens.creation.CreateNoteCommand
import ru.itis.notes.presentation.screens.creation.CreateNoteState.Creation

@HiltViewModel(assistedFactory = EditNoteViewModel.Factory::class)
class EditNoteViewModel @AssistedInject constructor(
    @Assisted("noteId") private val noteId: Int,
    private val editNoteUseCase: EditNoteUseCase,
    private val getNoteUseCase: GetNoteUseCase,
    private val deleteNoteUseCase: DeleteNoteUseCase
): ViewModel() {

    private val _state = MutableStateFlow<EditNoteState>(EditNoteState.Initial)

    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.update {
                val note = getNoteUseCase(noteId)
                val content = if(note.content.lastOrNull() !is ContentItem.Text) {
                    note.content + ContentItem.Text("")
                } else {
                    note.content
                }
                EditNoteState.Editing(note.copy(content = content))
            }
        }
    }

    fun processCommand(command: EditNoteCommand) {
        when(command) {
            EditNoteCommand.Back -> {
                _state.update { EditNoteState.Finished }
            }
            is EditNoteCommand.InputContent -> {
                _state.update { previousState ->
                    if (previousState is EditNoteState.Editing) {
                        val newContent = previousState.note.content
                            .mapIndexed { index, contentItem ->
                                if(index == command.index && contentItem is Text) {
                                    contentItem.copy(content = command.content)
                                } else {
                                    contentItem
                                }

                            }
                        val newNote = previousState.note.copy(content = newContent)
                        previousState.copy(
                            note = newNote
                        )
                    } else {
                        previousState
                    }
                }
            }
            is EditNoteCommand.InputTitle -> {
                _state.update { previousState ->
                    if (previousState is EditNoteState.Editing) {
                        val newNote = previousState.note.copy(title = command.title)
                        previousState.copy(note = newNote)
                    } else {
                        previousState
                    }
                }
            }
            EditNoteCommand.Save -> {
                viewModelScope.launch {
                    _state.update {previousState ->
                        if(previousState is EditNoteState.Editing) {
                            val note = previousState.note
                            val content = note.content.filter {
                                it !is Text || it.content.isNotBlank()
                            }
                            editNoteUseCase(note.copy(content = content))
                            EditNoteState.Finished
                        } else {
                            previousState
                        }
                    }
                }
            }

            EditNoteCommand.Delete -> {
                viewModelScope.launch {
                    _state.update {previousState ->
                        if(previousState is EditNoteState.Editing) {
                            val note = previousState.note
                            deleteNoteUseCase(note.id)
                            EditNoteState.Finished
                        } else {
                            previousState
                        }
                    }
                }
            }

            is EditNoteCommand.AddImage -> {
                _state.update { previousState ->
                    if(previousState is EditNoteState.Editing) {
                        val oldNote = previousState.note
                        oldNote.content.toMutableList().apply {
                            val lastItem = last()
                            if (lastItem is Text && lastItem.content.isBlank()) {
                                removeAt(lastIndex)
                            }
                            add(Image(command.uri.toString()))
                            add(Text(""))
                        }.let {
                            val newNote = oldNote.copy(content = it)
                            previousState.copy(note = newNote)
                        }


                    } else {
                        previousState
                    }
                }
            }
            is EditNoteCommand.DeleteImage -> {
                _state.update { previousState ->
                    if(previousState is EditNoteState.Editing) {
                        val oldNote = previousState.note
                        oldNote.content.toMutableList().apply {
                            removeAt(command.index)
                        }.let {
                            val newNote = oldNote.copy(content = it)
                            previousState.copy(note = newNote)
                        }
                    } else {
                        previousState
                    }
                }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("noteId")noteId: Int
        ): EditNoteViewModel
    }

}



sealed interface EditNoteCommand {
    data class InputTitle(val title: String): EditNoteCommand
    data class InputContent(val content: String, val index: Int): EditNoteCommand
    data object Save: EditNoteCommand
    data object Back: EditNoteCommand
    data object Delete: EditNoteCommand
    data class AddImage(val uri: Uri): EditNoteCommand
    data class DeleteImage(val index: Int): EditNoteCommand

}


sealed interface EditNoteState {

    data object Initial: EditNoteState
    data class Editing(
        val note: Note
    ): EditNoteState {
        val isSaveEnabled: Boolean
            get() {
                return when {
                    note.title.isBlank() -> false
                    note.content.isEmpty() -> false
                    else -> {
                        note.content.any {
                            it !is ContentItem.Text || it.content.isNotBlank()
                        }
                    }
                }
            }
    }
    data object Finished: EditNoteState
}