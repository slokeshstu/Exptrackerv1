package com.expensetracker.autofetch.data.repository

import com.expensetracker.autofetch.data.local.NoteDao
import com.expensetracker.autofetch.model.NoteEntity
import kotlinx.coroutines.flow.Flow

class NoteRepository(private val dao: NoteDao) {

    val allNotes: Flow<List<NoteEntity>> = dao.getAllNotes()

    suspend fun getAllNotesList(): List<NoteEntity> = dao.getAllNotesList()

    suspend fun getNoteById(id: Long): NoteEntity? = dao.getNoteById(id)

    suspend fun insertNote(note: NoteEntity): Long = dao.insertNote(note)

    suspend fun updateNote(note: NoteEntity) = dao.updateNote(note)

    suspend fun deleteNote(id: Long) = dao.deleteNoteById(id)
}
