package com.expensetracker.autofetch.ui.screens

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expensetracker.autofetch.data.local.AppPreferences
import com.expensetracker.autofetch.model.TaskEntity
import com.expensetracker.autofetch.ui.viewmodel.TaskUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskScreen(
    state: TaskUiState,
    onFilterChanged: (String) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onAddTask: (String, String, Long, String, String) -> Unit,
    onUpdateTask: (TaskEntity) -> Unit,
    onUpdateCompletion: (TaskEntity, Boolean) -> Unit,
    onPostponeTask: (TaskEntity, Long) -> Unit,
    onDeleteTask: (Long) -> Unit,
    profileRefreshKey: Int = 0,
    onOpenMenu: () -> Unit = {}
) {
    val context = LocalContext.current
    var showAddSheet by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<TaskEntity?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onOpenMenu) {
                        ProfileMenuAvatar(
                            profileRefreshKey = profileRefreshKey,
                            size = 34.dp
                        )
                    }
                },
                title = { Text("Tasks & Reminders", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    taskToEdit = null
                    showAddSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add Task")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Search Bar with Voice Search
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChanged,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search tasks or speak...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                        IconButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(
                                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                    )
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak task name to search")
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
                                contentDescription = "Voice Search",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium
            )

            // Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filters = listOf("Upcoming", "Overdue", "Completed")
                filters.forEach { filter ->
                    FilterChip(
                        selected = state.selectedFilter == filter,
                        onClick = { onFilterChanged(filter) },
                        label = { Text(filter) }
                    )
                }
            }

            // Task List
            if (state.tasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No tasks found in '${state.selectedFilter}'",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.tasks, key = { it.id }) { task ->
                        TaskCard(
                            task = task,
                            onUpdateCompletion = onUpdateCompletion,
                            onPostponeTask = onPostponeTask,
                            onDeleteTask = onDeleteTask,
                            onEditTask = {
                                taskToEdit = it
                                showAddSheet = true
                            }
                        )
                    }
                }
            }
        }

        if (showAddSheet) {
            ModalBottomSheet(
                onDismissRequest = {
                    showAddSheet = false
                    taskToEdit = null
                },
                sheetState = sheetState
            ) {
                AddTaskBottomSheetContent(
                    initialTask = taskToEdit,
                    onDismiss = {
                        showAddSheet = false
                        taskToEdit = null
                    },
                    onSave = { title, desc, dueTime, priority, recurrence ->
                        if (taskToEdit != null) {
                            onUpdateTask(
                                taskToEdit!!.copy(
                                    title = title,
                                    description = desc,
                                    dueDateTime = dueTime,
                                    priority = priority,
                                    recurrence = recurrence
                                )
                            )
                        } else {
                            onAddTask(title, desc, dueTime, priority, recurrence)
                        }
                        showAddSheet = false
                        taskToEdit = null
                    }
                )
            }
        }
    }
}

@Composable
fun TaskCard(
    task: TaskEntity,
    onUpdateCompletion: (TaskEntity, Boolean) -> Unit,
    onPostponeTask: (TaskEntity, Long) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onEditTask: (TaskEntity) -> Unit
) {
    val context = LocalContext.current
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showCustomDateTimePicker by remember { mutableStateOf(false) }

    val currentTime = System.currentTimeMillis()
    val isOverdue = !task.isCompleted && task.dueDateTime < currentTime

    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val dueDateStr = dateFormat.format(Date(task.dueDateTime))

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isOverdue) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Checkbox(
                        checked = task.isCompleted,
                        onCheckedChange = { checked -> onUpdateCompletion(task, checked) }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (task.description.isNotBlank()) {
                            Text(
                                text = task.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Priority Badge / Recurrence Badge / Overdue Badge
                Column(horizontalAlignment = Alignment.End) {
                    if (isOverdue) {
                        Badge(containerColor = MaterialTheme.colorScheme.error) {
                            Text("OVERDUE", color = MaterialTheme.colorScheme.onError, modifier = Modifier.padding(4.dp))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (task.recurrence != "NONE") {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Repeat,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = formatRecurrenceLabel(task.recurrence),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                        Badge(
                            containerColor = when (task.priority) {
                                "HIGH" -> MaterialTheme.colorScheme.error
                                "LOW" -> MaterialTheme.colorScheme.secondary
                                else -> MaterialTheme.colorScheme.tertiary
                            }
                        ) {
                            Text(task.priority, modifier = Modifier.padding(4.dp))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    Text(
                        text = dueDateStr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!task.isCompleted) {
                        TextButton(onClick = { onUpdateCompletion(task, true) }) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Complete")
                        }

                        Box {
                            IconButton(onClick = { showOptionsMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Actions & Postpone")
                            }
                            DropdownMenu(
                                expanded = showOptionsMenu,
                                onDismissRequest = { showOptionsMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Edit Task") },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    onClick = {
                                        showOptionsMenu = false
                                        onEditTask(task)
                                    }
                                )
                                HorizontalDivider()
                                Text(
                                    text = "Postpone Task",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium
                                )
                                DropdownMenuItem(
                                    text = { Text("+1 Hour") },
                                    onClick = {
                                        showOptionsMenu = false
                                        onPostponeTask(task, System.currentTimeMillis() + 3600_000L)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("This Evening 7:00 PM") },
                                    onClick = {
                                        showOptionsMenu = false
                                        val cal = Calendar.getInstance().apply {
                                            set(Calendar.HOUR_OF_DAY, 19)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                            if (timeInMillis <= System.currentTimeMillis()) {
                                                add(Calendar.DAY_OF_YEAR, 1)
                                            }
                                        }
                                        onPostponeTask(task, cal.timeInMillis)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Tomorrow Morning 9:00 AM") },
                                    onClick = {
                                        showOptionsMenu = false
                                        val cal = Calendar.getInstance().apply {
                                            add(Calendar.DAY_OF_YEAR, 1)
                                            set(Calendar.HOUR_OF_DAY, 9)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                        }
                                        onPostponeTask(task, cal.timeInMillis)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Custom...") },
                                    onClick = {
                                        showOptionsMenu = false
                                        showCustomDateTimePicker = true
                                    }
                                )
                            }
                        }
                    } else {
                        // Completed task actions
                        Box {
                            IconButton(onClick = { showOptionsMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Actions")
                            }
                            DropdownMenu(
                                expanded = showOptionsMenu,
                                onDismissRequest = { showOptionsMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Edit Task") },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    onClick = {
                                        showOptionsMenu = false
                                        onEditTask(task)
                                    }
                                )
                            }
                        }
                    }

                    IconButton(onClick = { onDeleteTask(task.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Task", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showCustomDateTimePicker) {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                TimePickerDialog(
                    context,
                    { _, hourOfDay, minute ->
                        val selectedCal = Calendar.getInstance().apply {
                            set(year, month, dayOfMonth, hourOfDay, minute, 0)
                        }
                        onPostponeTask(task, selectedCal.timeInMillis)
                        showCustomDateTimePicker = false
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    false
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }
}

fun getDaySuffix(day: Int): String {
    return when {
        day in 11..13 -> "th"
        day % 10 == 1 -> "st"
        day % 10 == 2 -> "nd"
        day % 10 == 3 -> "rd"
        else -> "th"
    }
}

fun formatRecurrenceLabel(recurrence: String): String {
    val parts = recurrence.split(":")
    return when (parts[0].uppercase()) {
        "DAILY" -> "Daily"
        "WEEKLY" -> {
            if (parts.size >= 2) {
                val dayOfWeek = parts[1].toIntOrNull()
                val dayName = when (dayOfWeek) {
                    Calendar.SUNDAY -> "Sun"
                    Calendar.MONDAY -> "Mon"
                    Calendar.TUESDAY -> "Tue"
                    Calendar.WEDNESDAY -> "Wed"
                    Calendar.THURSDAY -> "Thu"
                    Calendar.FRIDAY -> "Fri"
                    Calendar.SATURDAY -> "Sat"
                    else -> ""
                }
                if (dayName.isNotEmpty()) "Every $dayName" else "Weekly"
            } else "Weekly"
        }
        "MONTHLY" -> {
            if (parts.size >= 2) {
                val day = parts[1].toIntOrNull()
                if (day != null) "Monthly ($day${getDaySuffix(day)})" else "Monthly"
            } else "Monthly"
        }
        "YEARLY" -> {
            if (parts.size >= 3) {
                val month = parts[1].toIntOrNull()
                val day = parts[2].toIntOrNull()
                val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                if (month != null && month in 0..11 && day != null) {
                    "Yearly ($day ${monthNames[month]})"
                } else "Yearly"
            } else "Yearly"
        }
        else -> recurrence
    }
}

private fun getNextDailyTime(hour: Int, minute: Int): Long {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    if (target.timeInMillis <= now.timeInMillis) {
        target.add(Calendar.DAY_OF_YEAR, 1)
    }
    return target.timeInMillis
}

private fun getNextWeeklyTime(targetDayOfWeek: Int, hour: Int, minute: Int): Long {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_WEEK, targetDayOfWeek)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    if (target.timeInMillis <= now.timeInMillis) {
        target.add(Calendar.WEEK_OF_YEAR, 1)
    }
    return target.timeInMillis
}

private fun getNextMonthlyTime(targetDayOfMonth: Int, hour: Int, minute: Int): Long {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
        set(Calendar.DAY_OF_MONTH, minOf(targetDayOfMonth, maxDay))
    }
    if (target.timeInMillis <= now.timeInMillis) {
        target.add(Calendar.MONTH, 1)
        val maxDay = target.getActualMaximum(Calendar.DAY_OF_MONTH)
        target.set(Calendar.DAY_OF_MONTH, minOf(targetDayOfMonth, maxDay))
    }
    return target.timeInMillis
}

private fun getNextYearlyTime(targetMonth: Int, targetDayOfMonth: Int, hour: Int, minute: Int): Long {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply {
        set(Calendar.MONTH, targetMonth)
        val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
        set(Calendar.DAY_OF_MONTH, minOf(targetDayOfMonth, maxDay))
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    if (target.timeInMillis <= now.timeInMillis) {
        target.add(Calendar.YEAR, 1)
        val maxDay = target.getActualMaximum(Calendar.DAY_OF_MONTH)
        target.set(Calendar.DAY_OF_MONTH, minOf(targetDayOfMonth, maxDay))
    }
    return target.timeInMillis
}

@Composable
fun AddTaskBottomSheetContent(
    initialTask: TaskEntity? = null,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, String, String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initialTask?.title ?: "") }
    var description by remember { mutableStateOf(initialTask?.description ?: "") }
    var priority by remember { mutableStateOf(initialTask?.priority ?: "MEDIUM") }

    val initialCal = remember {
        Calendar.getInstance().apply {
            if (initialTask != null) {
                timeInMillis = initialTask.dueDateTime
            } else {
                add(Calendar.HOUR_OF_DAY, 1)
            }
        }
    }

    var recurrenceType by remember {
        val raw = initialTask?.recurrence ?: "NONE"
        mutableStateOf(raw.split(":").firstOrNull()?.uppercase() ?: "NONE")
    }

    var selectedWeeklyDay by remember {
        val parts = (initialTask?.recurrence ?: "").split(":")
        val day = if (parts.size >= 2) parts[1].toIntOrNull() else null
        mutableStateOf(day ?: initialCal.get(Calendar.DAY_OF_WEEK))
    }

    var selectedMonthlyDay by remember {
        val parts = (initialTask?.recurrence ?: "").split(":")
        val day = if (parts.size >= 2) parts[1].toIntOrNull() else null
        mutableStateOf(day ?: initialCal.get(Calendar.DAY_OF_MONTH))
    }

    var selectedYearlyMonth by remember {
        val parts = (initialTask?.recurrence ?: "").split(":")
        val month = if (parts.size >= 3) parts[1].toIntOrNull() else null
        mutableStateOf(month ?: initialCal.get(Calendar.MONTH))
    }

    var selectedYearlyDay by remember {
        val parts = (initialTask?.recurrence ?: "").split(":")
        val day = if (parts.size >= 3) parts[2].toIntOrNull() else null
        mutableStateOf(day ?: initialCal.get(Calendar.DAY_OF_MONTH))
    }

    var selectedHour by remember { mutableStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }
    var selectedMinute by remember { mutableStateOf(initialCal.get(Calendar.MINUTE)) }
    var customOneTimeDueDateTime by remember { mutableStateOf(initialCal.timeInMillis) }

    val calculatedDueDateTime = remember(
        recurrenceType,
        selectedWeeklyDay,
        selectedMonthlyDay,
        selectedYearlyMonth,
        selectedYearlyDay,
        selectedHour,
        selectedMinute,
        customOneTimeDueDateTime
    ) {
        when (recurrenceType) {
            "NONE" -> customOneTimeDueDateTime
            "DAILY" -> getNextDailyTime(selectedHour, selectedMinute)
            "WEEKLY" -> getNextWeeklyTime(selectedWeeklyDay, selectedHour, selectedMinute)
            "MONTHLY" -> getNextMonthlyTime(selectedMonthlyDay, selectedHour, selectedMinute)
            "YEARLY" -> getNextYearlyTime(selectedYearlyMonth, selectedYearlyDay, selectedHour, selectedMinute)
            else -> customOneTimeDueDateTime
        }
    }

    val dateTimeFormat = remember { SimpleDateFormat("EEE, dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }

    val formattedTimeStr = remember(selectedHour, selectedMinute) {
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, selectedHour)
            set(Calendar.MINUTE, selectedMinute)
        }
        timeFormat.format(c.time)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = if (initialTask != null) "Edit Task" else "Add New Task",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Task Title *") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Notes / Description") },
            modifier = Modifier.fillMaxWidth()
        )

        // Priority Selection
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Priority", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("LOW", "MEDIUM", "HIGH").forEach { p ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = { Text(p) }
                    )
                }
            }
        }

        // Recurrence / Repeat Selection
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Repeat", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "NONE" to "One-time",
                    "DAILY" to "Daily",
                    "WEEKLY" to "Weekly",
                    "MONTHLY" to "Monthly",
                    "YEARLY" to "Yearly"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = recurrenceType == key,
                        onClick = { recurrenceType = key },
                        label = { Text(label) },
                        leadingIcon = if (key != "NONE") {
                            {
                                Icon(
                                    imageVector = Icons.Default.Repeat,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null
                    )
                }
            }
        }

        // Weekly Day Selection
        if (recurrenceType == "WEEKLY") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Repeat on Day", style = MaterialTheme.typography.labelMedium)
                val daysOfWeek = listOf(
                    Calendar.MONDAY to "Mon",
                    Calendar.TUESDAY to "Tue",
                    Calendar.WEDNESDAY to "Wed",
                    Calendar.THURSDAY to "Thu",
                    Calendar.FRIDAY to "Fri",
                    Calendar.SATURDAY to "Sat",
                    Calendar.SUNDAY to "Sun"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    daysOfWeek.forEach { (dayConst, dayLabel) ->
                        FilterChip(
                            selected = selectedWeeklyDay == dayConst,
                            onClick = { selectedWeeklyDay = dayConst },
                            label = { Text(dayLabel) }
                        )
                    }
                }
            }
        }

        // Monthly Day Selection
        if (recurrenceType == "MONTHLY") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Repeat on Day of Month", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..31).forEach { day ->
                        FilterChip(
                            selected = selectedMonthlyDay == day,
                            onClick = { selectedMonthlyDay = day },
                            label = { Text("$day${getDaySuffix(day)}") }
                        )
                    }
                }
            }
        }

        // Yearly Month & Day Selection
        if (recurrenceType == "YEARLY") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Repeat in Month", style = MaterialTheme.typography.labelMedium)
                val months = listOf(
                    0 to "Jan", 1 to "Feb", 2 to "Mar", 3 to "Apr",
                    4 to "May", 5 to "Jun", 6 to "Jul", 7 to "Aug",
                    8 to "Sep", 9 to "Oct", 10 to "Nov", 11 to "Dec"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    months.forEach { (mIndex, mLabel) ->
                        FilterChip(
                            selected = selectedYearlyMonth == mIndex,
                            onClick = {
                                selectedYearlyMonth = mIndex
                                val maxDayInMonth = Calendar.getInstance().apply {
                                    set(Calendar.MONTH, mIndex)
                                }.getActualMaximum(Calendar.DAY_OF_MONTH)
                                if (selectedYearlyDay > maxDayInMonth) {
                                    selectedYearlyDay = maxDayInMonth
                                }
                            },
                            label = { Text(mLabel) }
                        )
                    }
                }

                Text("Repeat on Day", style = MaterialTheme.typography.labelMedium)
                val maxDayInMonth = Calendar.getInstance().apply {
                    set(Calendar.MONTH, selectedYearlyMonth)
                }.getActualMaximum(Calendar.DAY_OF_MONTH)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..maxDayInMonth).forEach { day ->
                        FilterChip(
                            selected = selectedYearlyDay == day,
                            onClick = { selectedYearlyDay = day },
                            label = { Text("$day${getDaySuffix(day)}") }
                        )
                    }
                }
            }
        }

        // Reminder Time Selection
        if (recurrenceType != "NONE") {
            OutlinedTextField(
                value = formattedTimeStr,
                onValueChange = {},
                readOnly = true,
                label = { Text("Reminder Time") },
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    IconButton(onClick = {
                        TimePickerDialog(
                            context,
                            { _, hourOfDay, minute ->
                                selectedHour = hourOfDay
                                selectedMinute = minute
                            },
                            selectedHour,
                            selectedMinute,
                            false
                        ).show()
                    }) {
                        Icon(Icons.Default.Schedule, contentDescription = "Pick Reminder Time")
                    }
                }
            )

            // Next Due preview
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Next reminder will trigger on:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = dateTimeFormat.format(Date(calculatedDueDateTime)),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        } else {
            // One-time Date & Time Picker
            val oneTimeDateStr = remember(customOneTimeDueDateTime) {
                dateTimeFormat.format(Date(customOneTimeDueDateTime))
            }
            OutlinedTextField(
                value = oneTimeDateStr,
                onValueChange = {},
                readOnly = true,
                label = { Text("Due Date & Time") },
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    IconButton(onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = customOneTimeDueDateTime }
                        DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                TimePickerDialog(
                                    context,
                                    { _, hourOfDay, minute ->
                                        val selectedCal = Calendar.getInstance().apply {
                                            set(year, month, dayOfMonth, hourOfDay, minute, 0)
                                        }
                                        customOneTimeDueDateTime = selectedCal.timeInMillis
                                    },
                                    cal.get(Calendar.HOUR_OF_DAY),
                                    cal.get(Calendar.MINUTE),
                                    false
                                ).show()
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    }) {
                        Icon(Icons.Default.Schedule, contentDescription = "Pick Date/Time")
                    }
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val finalRecurrence = when (recurrenceType) {
                            "DAILY" -> "DAILY"
                            "WEEKLY" -> "WEEKLY:$selectedWeeklyDay"
                            "MONTHLY" -> "MONTHLY:$selectedMonthlyDay"
                            "YEARLY" -> "YEARLY:$selectedYearlyMonth:$selectedYearlyDay"
                            else -> "NONE"
                        }
                        onSave(title, description, calculatedDueDateTime, priority, finalRecurrence)
                    }
                },
                enabled = title.isNotBlank()
            ) {
                Text(if (initialTask != null) "Update Task" else "Save Task")
            }
        }
    }
}
