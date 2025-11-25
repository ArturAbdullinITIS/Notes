package ru.itis.notes.presentation.screens.notes

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.itis.notes.data.NotesRepositoryImpl
import ru.itis.notes.domain.AddNoteUseCase
import ru.itis.notes.domain.DeleteNoteUseCase
import ru.itis.notes.domain.EditNoteUseCase
import ru.itis.notes.domain.GetAllNotesUseCase
import ru.itis.notes.domain.GetNoteUseCase
import ru.itis.notes.domain.Note
import ru.itis.notes.domain.SearchNotesUseCase
import ru.itis.notes.domain.SwitchPinnedStatusUseCase
import javax.inject.Inject


@HiltViewModel
class NotesViewModel @Inject constructor(
     private val getAllNotesUseCase: GetAllNotesUseCase,
     private val searchNotesUseCase: SearchNotesUseCase,
     private val switchPinnedStatusUseCase: SwitchPinnedStatusUseCase
): ViewModel() {
     private val query = MutableStateFlow("")

     private val _state = MutableStateFlow(NotesScreenState())
     val state = _state.asStateFlow()

     init {
          query
               .onEach { input -> _state.update { it.copy(query = input) } }
               .flatMapLatest { input ->
                    if(input.isBlank()) {
                         getAllNotesUseCase()
                    } else {
                         searchNotesUseCase(input)
                    }
               }
               .debounce(500)
               .onEach { notes ->
                    val pinnedNotes = notes.filter { it.isPinned }
                    val otherNotes = notes.filter { !it.isPinned }
                    _state.update { it.copy(pinnedNotes = pinnedNotes, otherNotes = otherNotes) }
               }
               .launchIn(viewModelScope)

     }

     fun processCommand(command: NotesCommand) {
          viewModelScope.launch {
               when(command) {
                    is NotesCommand.InputSearchQuery -> {
                         query.update { command.query }
                    }
                    is NotesCommand.SwitchPinnedStatus -> {
                         switchPinnedStatusUseCase(command.noteId)
                    }
               }
          }

     }
}




sealed interface NotesCommand {
     data class InputSearchQuery(val query: String): NotesCommand
     data class SwitchPinnedStatus(val noteId: Int): NotesCommand
}



data class NotesScreenState(
     val query: String = "",
     val pinnedNotes: List<Note> = listOf(),
     val otherNotes: List<Note> = listOf()
)