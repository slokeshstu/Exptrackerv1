package com.expensetracker.autofetch.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.expensetracker.autofetch.data.local.AppPreferences
import com.expensetracker.autofetch.model.NoteChecklistHelper
import com.expensetracker.autofetch.model.NoteChecklistItem
import com.expensetracker.autofetch.model.NoteEntity
import com.expensetracker.autofetch.ui.viewmodel.NoteQuickFilter
import com.expensetracker.autofetch.ui.viewmodel.NoteUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NotesBgTop = Color(0xFF1A152C)
private val NotesBgBottom = Color(0xFF130F21)
private val NotesCardBg = Color(0xFF261F3E)
private val NotesTextPrimary = Color(0xFFF8F7FF)
private val NotesTextSecondary = Color(0xFFB5ACD4)
private val NotesBlue = Color(0xFF6DA6FF)
private val NotesSky = Color(0xFF38BDF8)
private val NotesRose = Color(0xFFFB7185)

private val NotesBorderBrush = Brush.linearGradient(
    colors = listOf(
        NotesBlue.copy(alpha = 0.80f),
        NotesSky.copy(alpha = 0.50f)
    )
)

private val DefaultSuggestedLabels = listOf("Personal", "Work", "Finance", "Shopping", "Ideas")

@Composable
fun NotesScreen(
    state: NoteUiState,
    openComposerOnStart: Boolean = false,
    openChecklistOnStart: Boolean = false,
    onConsumeStartComposer: () -> Unit = {},
    onBackToHome: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onQuickFilterChanged: (NoteQuickFilter) -> Unit,
    onSelectedLabelChanged: (String?) -> Unit,
    onToggleViewMode: () -> Unit,
    onAddNote: (title: String, content: String, isChecklist: Boolean, isPinned: Boolean, labels: String) -> Unit,
    onUpdateNote: (NoteEntity) -> Unit,
    onTogglePin: (NoteEntity) -> Unit,
    onToggleChecklistItem: (NoteEntity, Int) -> Unit,
    onDeleteNote: (Long) -> Unit
) {
    val context = LocalContext.current
    var showEditor by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var editorInitialChecklist by remember { mutableStateOf(false) }
    var editorStartVoice by remember { mutableStateOf(false) }
    var notePendingDelete by remember { mutableStateOf<NoteEntity?>(null) }

    LaunchedEffect(openComposerOnStart, openChecklistOnStart) {
        if (openComposerOnStart) {
            editingNote = null
            editorInitialChecklist = openChecklistOnStart
            editorStartVoice = false
            showEditor = true
            onConsumeStartComposer()
        }
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                onSearchQueryChanged(spoken)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors = listOf(NotesBgTop, NotesBgBottom)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Keep-style Search Pill Header
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(26.dp),
                color = NotesCardBg.copy(alpha = 0.90f),
                border = BorderStroke(1.5.dp, NotesBorderBrush)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(NotesBlue.copy(alpha = 0.10f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBackToHome) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Home",
                                tint = NotesTextPrimary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (state.searchQuery.isEmpty()) {
                                Text(
                                    text = "Search your notes",
                                    color = NotesTextSecondary.copy(alpha = 0.78f),
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = onSearchQueryChanged,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = NotesTextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(NotesSky),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    tint = NotesTextSecondary
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Search notes by voice")
                                    }
                                    try {
                                        AppPreferences.markExternalActivityLaunch()
                                        voiceSearchLauncher.launch(intent)
                                    } catch (_: ActivityNotFoundException) {
                                        Toast.makeText(
                                            context,
                                            "Voice search is not supported on this device",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Voice search",
                                    tint = NotesBlue
                                )
                            }
                        }

                        IconButton(onClick = onToggleViewMode) {
                            Icon(
                                imageVector = if (state.isGridView) Icons.Default.ViewAgenda else Icons.Default.GridView,
                                contentDescription = if (state.isGridView) "Single-column view" else "Multi-column grid view",
                                tint = NotesSky
                            )
                        }
                    }
                }
            }

            // Quick Filters + Labels Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NoteQuickFilter.entries.forEach { filter ->
                    val selected = state.quickFilter == filter
                    val count = when (filter) {
                        NoteQuickFilter.ALL -> state.allNotes.size
                        NoteQuickFilter.PINNED -> state.pinnedCount
                        NoteQuickFilter.CHECKLISTS -> state.checklistCount
                    }
                    FilterPill(
                        label = "${filter.label} ($count)",
                        selected = selected,
                        onClick = { onQuickFilterChanged(filter) }
                    )
                }

                state.availableLabels.forEach { label ->
                    val selected = state.selectedLabel.equals(label, ignoreCase = true)
                    FilterPill(
                        label = "#$label",
                        selected = selected,
                        onClick = { onSelectedLabelChanged(label) }
                    )
                }
            }

            // Staggered Keep Grid / List
            if (state.notes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = NotesCardBg.copy(alpha = 0.90f),
                        border = BorderStroke(1.5.dp, NotesBorderBrush)
                    ) {
                        Column(
                            modifier = Modifier
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(NotesBlue.copy(alpha = 0.10f), Color.Transparent)
                                    )
                                )
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(Color(0xFF1D4ED8), Color(0xFF0EA5E9))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.StickyNote2,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = if (state.searchQuery.isBlank() && state.selectedLabel == null) {
                                    "Notes you add appear here"
                                } else {
                                    "No matching notes"
                                },
                                color = NotesTextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Capture ideas, checklists, bills & reminders just like Keep Notes.",
                                color = NotesTextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            } else {
                val columns = if (state.isGridView) StaggeredGridCells.Fixed(2) else StaggeredGridCells.Fixed(1)
                LazyVerticalStaggeredGrid(
                    columns = columns,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 100.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalItemSpacing = 10.dp
                ) {
                    if (state.pinnedNotes.isNotEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                text = "PINNED",
                                color = NotesSky,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        items(state.pinnedNotes, key = { "pinned_${it.id}" }) { note ->
                            KeepNoteCard(
                                note = note,
                                onClick = {
                                    editingNote = note
                                    editorInitialChecklist = note.isChecklist
                                    editorStartVoice = false
                                    showEditor = true
                                },
                                onTogglePin = { onTogglePin(note) },
                                onToggleChecklistItem = { idx -> onToggleChecklistItem(note, idx) },
                                onDelete = { notePendingDelete = note }
                            )
                        }
                    }

                    if (state.otherNotes.isNotEmpty()) {
                        if (state.pinnedNotes.isNotEmpty()) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    text = "OTHERS",
                                    color = NotesTextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
                                )
                            }
                        }
                        items(state.otherNotes, key = { "other_${it.id}" }) { note ->
                            KeepNoteCard(
                                note = note,
                                onClick = {
                                    editingNote = note
                                    editorInitialChecklist = note.isChecklist
                                    editorStartVoice = false
                                    showEditor = true
                                },
                                onTogglePin = { onTogglePin(note) },
                                onToggleChecklistItem = { idx -> onToggleChecklistItem(note, idx) },
                                onDelete = { notePendingDelete = note }
                            )
                        }
                    }
                }
            }
        }

        // Keep-style Bottom Bar + Blue Gradient FAB
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            shape = RoundedCornerShape(24.dp),
            color = NotesCardBg.copy(alpha = 0.95f),
            border = BorderStroke(1.5.dp, NotesBorderBrush),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(NotesBlue.copy(alpha = 0.12f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NotesBlue.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, NotesBlue.copy(alpha = 0.35f)),
                        modifier = Modifier.clickable {
                            editingNote = null
                            editorInitialChecklist = true
                            editorStartVoice = false
                            showEditor = true
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckBox,
                                contentDescription = "New Checklist",
                                tint = NotesSky,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "New List",
                                color = NotesTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NotesBlue.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, NotesBlue.copy(alpha = 0.35f)),
                        modifier = Modifier.clickable {
                            editingNote = null
                            editorInitialChecklist = false
                            editorStartVoice = true
                            showEditor = true
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Voice Note",
                                tint = NotesBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Voice",
                                color = NotesTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // New Text Note FAB
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1D4ED8), Color(0xFF0EA5E9))
                            )
                        )
                        .clickable {
                            editingNote = null
                            editorInitialChecklist = false
                            editorStartVoice = false
                            showEditor = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "New Note",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }

    if (showEditor) {
        NoteEditorDialog(
            initialNote = editingNote,
            initialIsChecklist = editorInitialChecklist,
            startVoiceInput = editorStartVoice,
            availableLabels = (DefaultSuggestedLabels + state.availableLabels)
                .distinctBy { it.lowercase() },
            onDismiss = { showEditor = false },
            onSave = { title, content, isChecklist, isPinned, labels ->
                val existing = editingNote
                if (existing == null) {
                    onAddNote(title, content, isChecklist, isPinned, labels)
                } else {
                    onUpdateNote(
                        existing.copy(
                            title = title,
                            content = content,
                            isChecklist = isChecklist,
                            isPinned = isPinned,
                            labels = labels
                        )
                    )
                }
                showEditor = false
            },
            onDelete = { note ->
                onDeleteNote(note.id)
                showEditor = false
            }
        )
    }

    notePendingDelete?.let { note ->
        AlertDialog(
            onDismissRequest = { notePendingDelete = null },
            containerColor = NotesCardBg,
            titleContentColor = NotesTextPrimary,
            textContentColor = NotesTextSecondary,
            title = { Text("Delete note?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "\"${note.title.ifBlank { "Untitled note" }}\" will be permanently removed."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteNote(note.id)
                        notePendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NotesRose,
                        contentColor = Color.White
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { notePendingDelete = null }) {
                    Text("Cancel", color = NotesBlue)
                }
            }
        )
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) NotesBlue.copy(alpha = 0.25f) else NotesCardBg.copy(alpha = 0.90f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) NotesSky else NotesBlue.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) NotesTextPrimary else NotesTextSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeepNoteCard(
    note: NoteEntity,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleChecklistItem: (Int) -> Unit,
    onDelete: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }
    val checklistItems = remember(note.isChecklist, note.content) {
        if (note.isChecklist) NoteChecklistHelper.parseItems(note.content) else emptyList()
    }
    val labels = remember(note.labels) { NoteChecklistHelper.parseLabels(note.labels) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = NotesCardBg.copy(alpha = 0.90f),
        border = BorderStroke(1.5.dp, NotesBorderBrush)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(NotesBlue.copy(alpha = 0.10f), Color.Transparent)
                    )
                )
                .padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = note.title.ifBlank { if (note.isChecklist) "Checklist" else "Note" },
                    color = NotesTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = if (note.isPinned) "Unpin" else "Pin",
                    tint = if (note.isPinned) NotesSky else NotesTextSecondary.copy(alpha = 0.50f),
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onTogglePin)
                )
            }

            if (note.isChecklist) {
                val previewItems = checklistItems.take(5)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    previewItems.forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onToggleChecklistItem(idx) }
                                .padding(vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (item.isChecked) {
                                    Icons.Default.CheckBox
                                } else {
                                    Icons.Default.CheckBoxOutlineBlank
                                },
                                contentDescription = null,
                                tint = if (item.isChecked) NotesSky else NotesBlue.copy(alpha = 0.75f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = item.text,
                                color = if (item.isChecked) NotesTextSecondary.copy(alpha = 0.65f) else NotesTextSecondary,
                                fontSize = 12.sp,
                                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (checklistItems.size > 5) {
                        Text(
                            text = "+${checklistItems.size - 5} more items",
                            color = NotesBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else if (note.content.isNotBlank()) {
                Text(
                    text = note.content,
                    color = NotesTextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    maxLines = 7,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (labels.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    labels.take(3).forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = NotesBlue.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, NotesBlue.copy(alpha = 0.30f))
                        ) {
                            Text(
                                text = tag,
                                color = NotesSky,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateFmt.format(Date(note.updatedAt)),
                    color = NotesTextSecondary.copy(alpha = 0.68f),
                    fontSize = 10.sp
                )
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete Note",
                    tint = NotesTextSecondary.copy(alpha = 0.60f),
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onDelete)
                )
            }
        }
    }
}

private data class EditableChecklistRow(
    val key: Long,
    val text: String,
    val isChecked: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteEditorDialog(
    initialNote: NoteEntity?,
    initialIsChecklist: Boolean,
    startVoiceInput: Boolean,
    availableLabels: List<String>,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, isChecklist: Boolean, isPinned: Boolean, labels: String) -> Unit,
    onDelete: (NoteEntity) -> Unit
) {
    val context = LocalContext.current
    var title by remember(initialNote) { mutableStateOf(initialNote?.title ?: "") }
    var isChecklist by remember(initialNote, initialIsChecklist) {
        mutableStateOf(initialNote?.isChecklist ?: initialIsChecklist)
    }
    var isPinned by remember(initialNote) { mutableStateOf(initialNote?.isPinned ?: false) }
    var plainContent by remember(initialNote) {
        mutableStateOf(
            if (initialNote != null && !initialNote.isChecklist) initialNote.content else ""
        )
    }
    var nextRowKey by remember(initialNote, initialIsChecklist) { mutableStateOf(1L) }
    fun createRow(text: String = "", isChecked: Boolean = false): EditableChecklistRow {
        val id = nextRowKey
        nextRowKey += 1L
        return EditableChecklistRow(key = id, text = text, isChecked = isChecked)
    }

    val checklistItems = remember(initialNote, initialIsChecklist) {
        mutableStateListOf<EditableChecklistRow>().apply {
            if (initialNote != null && initialNote.isChecklist) {
                NoteChecklistHelper.parseItems(initialNote.content).forEach {
                    add(createRow(text = it.text, isChecked = it.isChecked))
                }
            }
            if (isEmpty() && (initialNote?.isChecklist ?: initialIsChecklist)) {
                add(createRow())
            }
        }
    }
    val focusRequesters = remember(initialNote, initialIsChecklist) { mutableMapOf<Long, FocusRequester>() }
    var pendingFocusKey by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(pendingFocusKey, checklistItems.size) {
        val targetKey = pendingFocusKey ?: return@LaunchedEffect
        val requester = focusRequesters[targetKey]
        if (requester != null) {
            try {
                requester.requestFocus()
            } catch (_: IllegalStateException) {
                // Ignore if node isn't attached yet; next composition will retry if needed
            }
            pendingFocusKey = null
        }
    }

    fun insertChecklistItemAfter(index: Int, text: String = "") {
        val newRow = createRow(text = text, isChecked = false)
        checklistItems.add(index + 1, newRow)
        pendingFocusKey = newRow.key
    }

    val selectedLabels = remember(initialNote) {
        mutableStateListOf<String>().apply {
            if (initialNote != null) {
                addAll(NoteChecklistHelper.parseLabels(initialNote.labels))
            }
        }
    }
    var showLabelPicker by remember(initialNote) { mutableStateOf(false) }
    var showAddLabelDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                if (isChecklist) {
                    val emptyIdx = checklistItems.indexOfFirst { it.text.isBlank() }
                    if (emptyIdx >= 0) {
                        checklistItems[emptyIdx] = checklistItems[emptyIdx].copy(text = spoken)
                    } else {
                        val added = createRow(text = spoken, isChecked = false)
                        checklistItems.add(added)
                    }
                } else {
                    plainContent = if (plainContent.isBlank()) spoken else "$plainContent\n$spoken"
                }
            }
        }
    }

    LaunchedEffect(startVoiceInput) {
        if (startVoiceInput) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your note")
            }
            try {
                AppPreferences.markExternalActivityLaunch()
                voiceLauncher.launch(intent)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "Voice input is not supported on this device", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun toDomainChecklist(): List<NoteChecklistItem> =
        checklistItems.map { NoteChecklistItem(text = it.text, isChecked = it.isChecked) }

    fun buildSerializedContent(): String {
        return if (isChecklist) {
            NoteChecklistHelper.serializeItems(toDomainChecklist())
        } else {
            plainContent
        }
    }

    fun handleSaveAndClose() {
        val contentToSave = buildSerializedContent()
        val labelsStr = selectedLabels.joinToString(", ")
        if (title.isBlank() && contentToSave.isBlank()) {
            if (initialNote != null) {
                onDelete(initialNote)
            } else {
                onDismiss()
            }
        } else {
            onSave(title, contentToSave, isChecklist, isPinned, labelsStr)
        }
    }

    BackHandler { handleSaveAndClose() }

    Dialog(
        onDismissRequest = { handleSaveAndClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colors = listOf(NotesBgTop, NotesBgBottom)))
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { handleSaveAndClose() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Save & Back",
                            tint = NotesTextPrimary
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { isPinned = !isPinned }) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = if (isPinned) "Unpin" else "Pin",
                                tint = if (isPinned) NotesSky else NotesTextSecondary
                            )
                        }
                        IconButton(
                            onClick = {
                                if (isChecklist) {
                                    plainContent = NoteChecklistHelper.toPlainText(
                                        NoteChecklistHelper.serializeItems(toDomainChecklist())
                                    )
                                    isChecklist = false
                                } else {
                                    val converted = NoteChecklistHelper.parseItems(
                                        NoteChecklistHelper.fromPlainText(plainContent)
                                    )
                                    checklistItems.clear()
                                    focusRequesters.clear()
                                    if (converted.isEmpty()) {
                                        val row = createRow()
                                        checklistItems.add(row)
                                        pendingFocusKey = row.key
                                    } else {
                                        converted.forEach {
                                            checklistItems.add(createRow(text = it.text, isChecked = it.isChecked))
                                        }
                                    }
                                    isChecklist = true
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (isChecklist) Icons.AutoMirrored.Filled.Notes else Icons.Default.CheckBox,
                                contentDescription = if (isChecklist) "Convert to Text Note" else "Convert to Checklist",
                                tint = NotesBlue
                            )
                        }
                        IconButton(
                            onClick = {
                                val shareBody = buildString {
                                    if (title.isNotBlank()) appendLine(title.trim())
                                    val body = if (isChecklist) {
                                        checklistItems.filter { it.text.isNotBlank() }
                                            .joinToString("\n") { item ->
                                                "${if (item.isChecked) "[✓]" else "[ ]"} ${item.text}"
                                            }
                                    } else {
                                        plainContent.trim()
                                    }
                                    if (body.isNotBlank()) append(body)
                                }
                                if (shareBody.isNotBlank()) {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { "Handy Book Note" })
                                        putExtra(Intent.EXTRA_TEXT, shareBody)
                                    }
                                    AppPreferences.markExternalActivityLaunch()
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Note"))
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share Note",
                                tint = NotesTextSecondary
                            )
                        }
                        if (initialNote != null) {
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete Note",
                                    tint = NotesRose
                                )
                            }
                        }
                    }
                }

                // Note Card Editor Surface (Cashflow Style)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = NotesCardBg.copy(alpha = 0.90f),
                    border = BorderStroke(1.5.dp, NotesBorderBrush)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(NotesBlue.copy(alpha = 0.10f), Color.Transparent)
                                )
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Title Input
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (title.isEmpty()) {
                                Text(
                                    text = "Title",
                                    color = NotesTextSecondary.copy(alpha = 0.65f),
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            BasicTextField(
                                value = title,
                                onValueChange = { title = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                textStyle = TextStyle(
                                    color = NotesTextPrimary,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                cursorBrush = SolidColor(NotesSky),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        HorizontalDivider(color = NotesBlue.copy(alpha = 0.22f))

                        if (isChecklist) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                checklistItems.forEachIndexed { index, item ->
                                    val rowRequester = remember(item.key) {
                                        focusRequesters.getOrPut(item.key) { FocusRequester() }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Checkbox(
                                            checked = item.isChecked,
                                            onCheckedChange = { checked ->
                                                checklistItems[index] = item.copy(isChecked = checked)
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = NotesSky,
                                                uncheckedColor = NotesBlue,
                                                checkmarkColor = NotesBgBottom
                                            )
                                        )
                                        Box(modifier = Modifier.weight(1f)) {
                                            if (item.text.isEmpty()) {
                                                Text(
                                                    text = "List item",
                                                    color = NotesTextSecondary.copy(alpha = 0.6f),
                                                    fontSize = 15.sp
                                                )
                                            }
                                            BasicTextField(
                                                value = item.text,
                                                onValueChange = { newText ->
                                                    if (newText.contains('\n')) {
                                                        val lines = newText.split('\n')
                                                        checklistItems[index] = item.copy(text = lines.first())
                                                        var insertAt = index
                                                        var lastAddedKey: Long? = null
                                                        lines.drop(1).forEach { extraLine ->
                                                            insertAt += 1
                                                            val added = createRow(text = extraLine, isChecked = false)
                                                            checklistItems.add(insertAt, added)
                                                            lastAddedKey = added.key
                                                        }
                                                        if (lastAddedKey != null) {
                                                            pendingFocusKey = lastAddedKey
                                                        }
                                                    } else {
                                                        checklistItems[index] = item.copy(text = newText)
                                                    }
                                                },
                                                singleLine = true,
                                                textStyle = TextStyle(
                                                    color = if (item.isChecked) {
                                                        NotesTextSecondary.copy(alpha = 0.7f)
                                                    } else {
                                                        NotesTextPrimary
                                                    },
                                                    fontSize = 15.sp,
                                                    textDecoration = if (item.isChecked) {
                                                        TextDecoration.LineThrough
                                                    } else {
                                                        TextDecoration.None
                                                    }
                                                ),
                                                cursorBrush = SolidColor(NotesSky),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                                keyboardActions = KeyboardActions(
                                                    onNext = {
                                                        insertChecklistItemAfter(index)
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .focusRequester(rowRequester)
                                                    .onPreviewKeyEvent { keyEvent ->
                                                        if (
                                                            keyEvent.type == KeyEventType.KeyDown &&
                                                            (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)
                                                        ) {
                                                            insertChecklistItemAfter(index)
                                                            true
                                                        } else {
                                                            false
                                                        }
                                                    }
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (checklistItems.size > 1) {
                                                    focusRequesters.remove(item.key)
                                                    checklistItems.removeAt(index)
                                                } else {
                                                    checklistItems[0] = item.copy(text = "", isChecked = false)
                                                }
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove item",
                                                tint = NotesTextSecondary.copy(alpha = 0.7f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = NotesBlue.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, NotesBlue.copy(alpha = 0.32f)),
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .clickable {
                                            insertChecklistItemAfter(checklistItems.lastIndex)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = NotesSky,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "List item",
                                            color = NotesSky,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                            ) {
                                if (plainContent.isEmpty()) {
                                    Text(
                                        text = "Note",
                                        color = NotesTextSecondary.copy(alpha = 0.65f),
                                        fontSize = 15.sp
                                    )
                                }
                                BasicTextField(
                                    value = plainContent,
                                    onValueChange = { plainContent = it },
                                    textStyle = TextStyle(
                                        color = NotesTextPrimary,
                                        fontSize = 15.sp,
                                        lineHeight = 22.sp
                                    ),
                                    cursorBrush = SolidColor(NotesSky),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        HorizontalDivider(color = NotesBlue.copy(alpha = 0.20f))

                        // Optional Category / Labels section
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Label,
                                        contentDescription = null,
                                        tint = NotesBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Category / Label (Optional)",
                                        color = NotesTextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = NotesBlue.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, NotesBlue.copy(alpha = 0.35f)),
                                    modifier = Modifier.clickable { showLabelPicker = !showLabelPicker }
                                ) {
                                    Text(
                                        text = if (showLabelPicker) {
                                            "Hide"
                                        } else if (selectedLabels.isEmpty()) {
                                            "+ Tag (Optional)"
                                        } else {
                                            "Edit Tags"
                                        },
                                        color = NotesSky,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (!showLabelPicker && selectedLabels.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    selectedLabels.forEach { label ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = NotesBlue.copy(alpha = 0.22f),
                                            border = BorderStroke(1.dp, NotesSky),
                                            modifier = Modifier.clickable {
                                                selectedLabels.remove(label)
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "#$label",
                                                    color = NotesTextPrimary,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Remove tag",
                                                    tint = NotesTextSecondary,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (showLabelPicker) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val combinedLabels = (availableLabels + selectedLabels)
                                        .distinctBy { it.lowercase() }
                                    combinedLabels.forEach { label ->
                                        val isSelected = selectedLabels.any { it.equals(label, ignoreCase = true) }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSelected) NotesBlue.copy(alpha = 0.25f) else NotesBgBottom.copy(alpha = 0.55f),
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = if (isSelected) NotesSky else NotesBlue.copy(alpha = 0.30f)
                                            ),
                                            modifier = Modifier.clickable {
                                                val existingIdx = selectedLabels.indexOfFirst { it.equals(label, ignoreCase = true) }
                                                if (existingIdx >= 0) {
                                                    selectedLabels.removeAt(existingIdx)
                                                } else {
                                                    selectedLabels.add(label)
                                                }
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = NotesSky,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                                Text(
                                                    text = label,
                                                    color = if (isSelected) NotesTextPrimary else NotesTextSecondary,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            }
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = NotesBlue.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, NotesBlue.copy(alpha = 0.38f)),
                                        modifier = Modifier.clickable { showAddLabelDialog = true }
                                    ) {
                                        Text(
                                            text = "+ Custom",
                                            color = NotesSky,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Save & Dictation Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = NotesBlue.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, NotesBlue.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Dictate note")
                                    }
                                    try {
                                        AppPreferences.markExternalActivityLaunch()
                                        voiceLauncher.launch(intent)
                                    } catch (_: ActivityNotFoundException) {
                                        Toast.makeText(
                                            context,
                                            "Voice input is not supported on this device",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Dictate Note",
                                    tint = NotesSky,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        val editedLabel = remember(initialNote) {
                            val ts = initialNote?.updatedAt ?: System.currentTimeMillis()
                            "Edited ${SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(ts))}"
                        }
                        Text(
                            text = editedLabel,
                            color = NotesTextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    Button(
                        onClick = { handleSaveAndClose() },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF1D4ED8),
                            contentColor = Color.White
                        )
                    ) {
                        Text("Save Note", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showAddLabelDialog) {
        var customLabel by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddLabelDialog = false },
            containerColor = NotesCardBg,
            titleContentColor = NotesTextPrimary,
            title = { Text("Add Label", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = customLabel,
                    onValueChange = { customLabel = it },
                    label = { Text("Label name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NotesSky,
                        unfocusedBorderColor = NotesBlue.copy(alpha = 0.5f),
                        focusedTextColor = NotesTextPrimary,
                        unfocusedTextColor = NotesTextPrimary,
                        focusedLabelColor = NotesSky,
                        unfocusedLabelColor = NotesTextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = customLabel.trim()
                        if (cleaned.isNotBlank() && selectedLabels.none { it.equals(cleaned, ignoreCase = true) }) {
                            selectedLabels.add(cleaned)
                        }
                        showAddLabelDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8))
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddLabelDialog = false }) {
                    Text("Cancel", color = NotesBlue)
                }
            }
        )
    }

    if (showDeleteConfirm && initialNote != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = NotesCardBg,
            titleContentColor = NotesTextPrimary,
            textContentColor = NotesTextSecondary,
            title = { Text("Delete note?", fontWeight = FontWeight.Bold) },
            text = { Text("This note will be permanently deleted.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(initialNote)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NotesRose)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = NotesBlue)
                }
            }
        )
    }
}
