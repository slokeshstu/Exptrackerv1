package com.expensetracker.autofetch.ui.screens

import android.accounts.AccountManager
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.expensetracker.autofetch.data.local.AppPreferences
import com.expensetracker.autofetch.data.local.CategorySpend
import com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager
import com.expensetracker.autofetch.domain.HomeQueryEngine
import com.expensetracker.autofetch.model.EpisodeWithDetails
import com.expensetracker.autofetch.model.NoteChecklistHelper
import com.expensetracker.autofetch.model.PatientProfile
import com.expensetracker.autofetch.ui.screens.splitwise.formatInr
import com.expensetracker.autofetch.ui.viewmodel.DashboardUiState
import com.expensetracker.autofetch.ui.viewmodel.KhatabookUiState
import com.expensetracker.autofetch.ui.viewmodel.NoteUiState
import com.expensetracker.autofetch.ui.viewmodel.SplitwiseUiState
import com.expensetracker.autofetch.ui.viewmodel.TaskUiState
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val HomeBgTop = Color(0xFF1A152C)
private val HomeBgBottom = Color(0xFF130F21)
private val HomeCardBg = Color(0xFF261F3E)
private val HomeCardBorder = Color(0xFF3E355E)
private val HomeTextPrimary = Color(0xFFF8F7FF)
private val HomeTextSecondary = Color(0xFFB5ACD4)
private val AccentPink = Color(0xFFEC72E9)
private val AccentPurple = Color(0xFFA77DF8)
private val AccentBlue = Color(0xFF6DA6FF)
private val AccentSky = Color(0xFF38BDF8)
private val AccentMint = Color(0xFF34D399)
private val AccentAmber = Color(0xFFFBBF24)
private val AccentRose = Color(0xFFFB7185)

private val CashflowBorderBrush = Brush.linearGradient(
    colors = listOf(
        AccentBlue.copy(alpha = 0.80f),
        AccentSky.copy(alpha = 0.50f)
    )
)

private val PivotColors = listOf(
    Color(0xFFEC72E9),
    Color(0xFF6DA6FF),
    Color(0xFF34D399),
    Color(0xFFFBBF24),
    Color(0xFFA77DF8),
    Color(0xFFF472B6),
    Color(0xFF2DD4BF),
    Color(0xFFFB7185)
)

private const val HOME_PREFS = "home_ui_prefs"
private const val KEY_DISPLAY_NAME = "display_name"

@Composable
fun HomeScreen(
    transactionState: DashboardUiState,
    taskState: TaskUiState,
    splitwiseState: SplitwiseUiState,
    patients: List<PatientProfile>,
    episodes: List<EpisodeWithDetails>,
    khatabookState: KhatabookUiState = KhatabookUiState(),
    noteState: NoteUiState = NoteUiState(),
    profileRefreshKey: Int = 0,
    onNavigateToTab: (Int) -> Unit,
    onOpenNewNote: (isChecklist: Boolean) -> Unit = { onNavigateToTab(6) },
    onOpenMenu: () -> Unit = {},
    onOpenProfile: (() -> Unit)? = null,
    onExportAllExcel: () -> Unit,
    onEmailAllExcel: () -> Unit,
    onSyncSmsInbox: () -> Unit,
    onRequestSmsPermission: () -> Unit,
    onPivotExcludedCategoriesChanged: (Set<String>) -> Unit = {}
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val currencyFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }
    }

    val prefs = remember { context.getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE) }
    var customDisplayName by remember(profileRefreshKey) {
        mutableStateOf(prefs.getString(KEY_DISPLAY_NAME, "") ?: "")
    }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showPivotCategoriesDialog by remember { mutableStateOf(false) }

    // Resolve actual username (Custom -> Google Sync Name -> Google Account Email -> "User")
    val savedGoogleName = remember(profileRefreshKey) { GoogleSheetsSyncManager.getSavedName(context) }
    val savedGoogleEmail = remember(profileRefreshKey) { GoogleSheetsSyncManager.getSavedEmail(context) }
    val deviceGoogleEmail = remember {
        try {
            AccountManager.get(context).getAccountsByType("com.google").firstOrNull()?.name ?: ""
        } catch (_: Exception) {
            ""
        }
    }
    val displayName = remember(customDisplayName, savedGoogleName, savedGoogleEmail, deviceGoogleEmail, profileRefreshKey) {
        when {
            customDisplayName.isNotBlank() -> customDisplayName
            savedGoogleName.isNotBlank() -> savedGoogleName
            savedGoogleEmail.isNotBlank() -> formatUsernameFromEmail(savedGoogleEmail)
            deviceGoogleEmail.isNotBlank() -> formatUsernameFromEmail(deviceGoogleEmail)
            else -> "User"
        }
    }

    var searchQuery by remember { mutableStateOf("") }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                searchQuery = spoken
                focusManager.clearFocus()
            }
        }
    }

    val now = System.currentTimeMillis()
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good Morning,"
            hour < 17 -> "Good Afternoon,"
            else -> "Good Evening,"
        }
    }

    val queryResult = remember(
        searchQuery,
        transactionState.allTransactions,
        taskState.allTasks,
        splitwiseState,
        patients,
        episodes,
        khatabookState,
        noteState.allNotes
    ) {
        if (searchQuery.isBlank()) {
            null
        } else {
            HomeQueryEngine.answerQuery(
                rawQuery = searchQuery,
                allTransactions = transactionState.allTransactions,
                allTasks = taskState.allTasks,
                splitwiseState = splitwiseState,
                patients = patients,
                episodes = episodes,
                khatabookState = khatabookState,
                notes = noteState.allNotes
            )
        }
    }

    // Task stats
    val allTasks = taskState.allTasks
    val pendingTasks = remember(allTasks) { allTasks.count { !it.isCompleted } }
    val completedTasks = remember(allTasks) { allTasks.count { it.isCompleted } }
    val overdueTasks = remember(allTasks, now) {
        allTasks.count { !it.isCompleted && it.dueDateTime < now }
    }
    val nextTask = remember(allTasks) {
        allTasks.filter { !it.isCompleted }.minByOrNull { it.dueDateTime }
    }
    val taskDateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    // Health stats
    val activeEpisodes = remember(episodes) {
        episodes.filter { it.episode.endDate == null }
    }
    val activeMedsCount = remember(activeEpisodes, now) {
        activeEpisodes.sumOf { ep ->
            ep.medications.count { it.endDate >= now }
        }.let { count ->
            if (count > 0) count else activeEpisodes.sumOf { it.medications.size }
        }
    }
    val latestActiveEpisode = activeEpisodes.firstOrNull()

    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(HomeBgTop, HomeBgBottom)
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 14.dp + navBarBottomPadding),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // 1. Greeting Header + Menu Button + Export/Download/Sync Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileMenuButton(
                            profileRefreshKey = profileRefreshKey,
                            size = 38.dp,
                            borderColor = AccentSky.copy(alpha = 0.85f),
                            onClick = onOpenMenu
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showEditNameDialog = true }
                        ) {
                            Text(
                                text = greeting,
                                color = HomeTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = displayName,
                                color = HomeTextPrimary,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeaderCircleAction(
                            icon = Icons.Default.Download,
                            contentDescription = "Download Multi-Tab Excel",
                            tint = AccentBlue,
                            onClick = onExportAllExcel
                        )
                        HeaderCircleAction(
                            icon = Icons.Default.Email,
                            contentDescription = "Email Multi-Tab Excel",
                            tint = AccentPink,
                            onClick = onEmailAllExcel
                        )
                        if (!transactionState.isSmsPermissionGranted) {
                            HeaderCircleAction(
                                icon = Icons.Default.Sms,
                                contentDescription = "Enable SMS Auto-Fetch",
                                tint = AccentAmber,
                                borderColor = AccentAmber.copy(alpha = 0.5f),
                                onClick = onRequestSmsPermission
                            )
                        } else {
                            HeaderCircleAction(
                                icon = Icons.Default.Refresh,
                                contentDescription = "Sync SMS",
                                tint = HomeTextSecondary,
                                onClick = onSyncSmsInbox
                            )
                        }
                    }
                }
            }

            // 2. Ask Anything / Smart Query Search Bar (compact Cashflow pill)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = HomeCardBg.copy(alpha = 0.90f),
                    border = BorderStroke(1.5.dp, CashflowBorderBrush)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(AccentBlue.copy(alpha = 0.10f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search or Ask",
                            tint = AccentPink,
                            modifier = Modifier.size(19.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Ask or speak (fuel spend, who owes me...)",
                                    color = HomeTextSecondary.copy(alpha = 0.72f),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = HomeTextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(AccentSky),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear Query",
                                tint = HomeTextSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable {
                                        searchQuery = ""
                                        focusManager.clearFocus()
                                    }
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = AccentPurple.copy(alpha = 0.22f),
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                        putExtra(
                                            RecognizerIntent.EXTRA_PROMPT,
                                            "Ask about expenses, tasks, splitwise, cashflow or health"
                                        )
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
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Voice Search",
                                    tint = AccentPink,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Query Result Card (shown when user asks a question or searches)
            if (queryResult != null) {
                item {
                    FrostedHomeCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderBrush = CashflowBorderBrush,
                        tintAccent = AccentBlue
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = queryResult.headline,
                                        color = HomeTextPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = queryResult.subtext,
                                        color = HomeTextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                if (queryResult.primaryTab != null && queryResult.primaryActionLabel != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = AccentPurple.copy(alpha = 0.22f),
                                        modifier = Modifier.clickable {
                                            onNavigateToTab(queryResult.primaryTab)
                                        }
                                    ) {
                                        Text(
                                            text = queryResult.primaryActionLabel,
                                            color = AccentPink,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            if (queryResult.items.isNotEmpty()) {
                                HorizontalDivider(color = HomeCardBorder.copy(alpha = 0.6f))
                                queryResult.items.forEach { resItem ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onNavigateToTab(resItem.targetTab) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = AccentBlue.copy(alpha = 0.18f)
                                                ) {
                                                    Text(
                                                        text = resItem.badge,
                                                        color = AccentBlue,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                                Text(
                                                    text = resItem.title,
                                                    color = HomeTextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (resItem.subtitle.isNotBlank()) {
                                                Text(
                                                    text = resItem.subtitle,
                                                    color = HomeTextSecondary.copy(alpha = 0.85f),
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (resItem.trailingValue.isNotBlank()) {
                                            Text(
                                                text = resItem.trailingValue,
                                                color = AccentPink,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Expenses Widget with Pivot Chart (replaces Daily Goal & Calendar!)
            item {
                ExpensesPivotWidgetCard(
                    filterLabel = transactionState.selectedFilter.label,
                    totalSpent = transactionState.totalExpenseMonth,
                    totalIncome = transactionState.totalIncomeMonth,
                    transactionCount = if (transactionState.selectedCategories.isEmpty()) {
                        transactionState.pivotTransactionCount
                    } else {
                        transactionState.transactions.size
                    },
                    categoryBreakdown = transactionState.categoryBreakdown,
                    excludedCategories = if (transactionState.selectedCategories.isEmpty()) {
                        transactionState.pivotExcludedCategories
                    } else {
                        emptySet()
                    },
                    currencyFormat = currencyFormat,
                    onEditCategories = { showPivotCategoriesDialog = true },
                    onClick = { onNavigateToTab(1) }
                )
            }

            // 4. Two-Column Bento Grid: Tasks + Notes
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    // Left Bento: Tasks
                    FrostedHomeCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onNavigateToTab(2) },
                        borderBrush = CashflowBorderBrush,
                        tintAccent = AccentBlue
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(11.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(AccentAmber.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = AccentAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = AccentAmber.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = "Tasks",
                                        color = AccentAmber,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = when {
                                    overdueTasks > 0 -> "$overdueTasks Overdue\n$pendingTasks Pending"
                                    pendingTasks > 0 -> "$pendingTasks Pending\n$completedTasks Done"
                                    completedTasks > 0 -> "All $completedTasks\nCompleted!"
                                    else -> "No tasks\nlogged yet"
                                },
                                color = if (overdueTasks > 0) AccentAmber else HomeTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 18.sp
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = if (nextTask != null) {
                                    "Next: ${nextTask.title} (${taskDateFormat.format(Date(nextTask.dueDateTime))})"
                                } else {
                                    "Tap to manage tasks"
                                },
                                color = HomeTextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Right Bento: Notes (moved into Splitwise's place)
                    val totalNotes = noteState.allNotes.size
                    val pinnedCount = noteState.pinnedCount
                    val latestNote = noteState.allNotes.firstOrNull()
                    val latestNoteSubtitle = remember(latestNote) {
                        if (latestNote == null) {
                            "Tap to add notes & lists"
                        } else {
                            val titleOrFallback = latestNote.title.ifBlank {
                                if (latestNote.isChecklist) {
                                    val items = NoteChecklistHelper.parseItems(latestNote.content)
                                    items.firstOrNull { it.text.isNotBlank() }?.text ?: "Checklist"
                                } else {
                                    latestNote.content.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: "Note"
                                }
                            }
                            "Latest: $titleOrFallback"
                        }
                    }

                    FrostedHomeCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onNavigateToTab(6) },
                        borderBrush = CashflowBorderBrush,
                        tintAccent = AccentBlue
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(11.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(AccentBlue.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.StickyNote2,
                                        contentDescription = null,
                                        tint = AccentSky,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = AccentBlue.copy(alpha = 0.22f),
                                        modifier = Modifier
                                            .size(21.dp)
                                            .clip(CircleShape)
                                            .clickable { onOpenNewNote(false) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = "New Note",
                                                tint = AccentSky,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = AccentBlue.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = "Notes",
                                            color = AccentBlue,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = when {
                                    totalNotes == 0 -> "No notes\nlogged yet"
                                    pinnedCount > 0 -> "$totalNotes ${if (totalNotes == 1) "Note" else "Notes"}\n$pinnedCount Pinned"
                                    else -> "$totalNotes ${if (totalNotes == 1) "Note" else "Notes"}\n${noteState.checklistCount} Lists"
                                },
                                color = HomeTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 18.sp
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = latestNoteSubtitle,
                                color = HomeTextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 5. Two-Column Bento Grid: Health & Meds + Cashflow in a single row
            item {
                val partyCount = khatabookState.customers.size
                val latestParty = khatabookState.customers.firstOrNull()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    // Left Bento: Health & Meds
                    FrostedHomeCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onNavigateToTab(4) },
                        borderBrush = CashflowBorderBrush,
                        tintAccent = AccentBlue
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(11.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(AccentMint.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MedicalServices,
                                        contentDescription = null,
                                        tint = AccentMint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (activeEpisodes.isNotEmpty()) {
                                        AccentAmber.copy(alpha = 0.18f)
                                    } else {
                                        AccentMint.copy(alpha = 0.16f)
                                    }
                                ) {
                                    Text(
                                        text = if (activeEpisodes.isNotEmpty()) {
                                            "${activeEpisodes.size} Active"
                                        } else {
                                            "Health"
                                        },
                                        color = if (activeEpisodes.isNotEmpty()) AccentAmber else AccentMint,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = when {
                                    latestActiveEpisode != null ->
                                        "${activeEpisodes.size} Active\n${latestActiveEpisode.episode.title}"
                                    patients.isNotEmpty() ->
                                        "All Healthy\n${patients.size} ${if (patients.size == 1) "Profile" else "Profiles"}"
                                    else -> "Health & Meds\nNo logs yet"
                                },
                                color = HomeTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 18.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = if (latestActiveEpisode != null) {
                                    "$activeMedsCount active med(s)"
                                } else {
                                    "${patients.size} profiles • ${episodes.size} records"
                                },
                                color = HomeTextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Right Bento: Cashflow
                    FrostedHomeCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onNavigateToTab(5) },
                        borderBrush = CashflowBorderBrush,
                        tintAccent = AccentBlue
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(11.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(AccentBlue.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CurrencyExchange,
                                        contentDescription = null,
                                        tint = AccentBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = AccentBlue.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = "Cashflow",
                                        color = AccentBlue,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Get",
                                        color = HomeTextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = currencyFormat.format(khatabookState.totalYouWillGet),
                                        color = AccentMint,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Give",
                                        color = HomeTextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = currencyFormat.format(khatabookState.totalYouWillGive),
                                        color = AccentRose,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = when {
                                    latestParty != null -> "$partyCount ${if (partyCount == 1) "party" else "parties"} • ${latestParty.customer.name}"
                                    partyCount > 0 -> "$partyCount ${if (partyCount == 1) "party" else "parties"}"
                                    else -> "Tap to log You Gave/Got"
                                },
                                color = HomeTextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 6. Wide Card: Splitwise (moved to last)
            item {
                SplitwiseWidgetCard(
                    splitwiseState = splitwiseState,
                    onClick = { onNavigateToTab(3) }
                )
            }
        }
    }

    if (showProfileDialog) {
        ProfileDialog(onDismiss = { showProfileDialog = false })
    }

    if (showEditNameDialog) {
        var draftName by remember {
            mutableStateOf(
                customDisplayName.ifBlank {
                    savedGoogleName.ifBlank {
                        if (savedGoogleEmail.isNotBlank()) formatUsernameFromEmail(savedGoogleEmail) else ""
                    }
                }
            )
        }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Set Your Name", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    label = { Text("Username") },
                    placeholder = { Text("e.g. Lokesh") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = draftName.trim()
                        customDisplayName = cleaned
                        prefs.edit { putString(KEY_DISPLAY_NAME, cleaned) }
                        showEditNameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPivotCategoriesDialog) {
        val allPivotCategories = remember(transactionState.allTransactions) {
            (appCategories + transactionState.allTransactions.map { it.category.trim() }.filter { it.isNotBlank() })
                .map { it.trim() }
                .distinctBy { it.lowercase() }
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
        }
        PivotCategoriesDialog(
            allCategories = allPivotCategories,
            excludedCategories = transactionState.pivotExcludedCategories,
            onDismiss = { showPivotCategoriesDialog = false },
            onApplyExcluded = { newExcluded ->
                onPivotExcludedCategoriesChanged(newExcluded)
            }
        )
    }
}

@Composable
private fun SplitwiseWidgetCard(
    splitwiseState: SplitwiseUiState,
    onClick: () -> Unit
) {
    val groupCount = splitwiseState.groups.size
    val friendCount = splitwiseState.members.size

    FrostedHomeCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        borderBrush = CashflowBorderBrush,
        tintAccent = AccentBlue
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF6D28D9), AccentPurple)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Splitwise",
                            color = HomeTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = AccentPurple.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "$groupCount ${if (groupCount == 1) "Group" else "Groups"}",
                                color = AccentPurple,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(1.dp))

                    val subtitleText = when {
                        splitwiseState.totalOwed == 0.0 && splitwiseState.totalOwing == 0.0 ->
                            "$friendCount friends • All settled up"
                        else ->
                            "$friendCount friends • Split group & friend expenses"
                    }
                    Text(
                        text = subtitleText,
                        color = HomeTextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open Splitwise",
                    tint = AccentBlue.copy(alpha = 0.85f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(11.dp),
                    color = AccentMint.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AccentMint.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Owed to you",
                            color = HomeTextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = formatInr(splitwiseState.totalOwed),
                            color = AccentMint,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(11.dp),
                    color = AccentRose.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AccentRose.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "You owe",
                            color = HomeTextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = formatInr(splitwiseState.totalOwing),
                            color = AccentRose,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpensesPivotWidgetCard(
    filterLabel: String,
    totalSpent: Double,
    totalIncome: Double,
    transactionCount: Int,
    categoryBreakdown: List<CategorySpend>,
    excludedCategories: Set<String>,
    currencyFormat: NumberFormat,
    onEditCategories: () -> Unit,
    onClick: () -> Unit
) {
    FrostedHomeCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        borderBrush = CashflowBorderBrush,
        tintAccent = AccentBlue
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(AccentPink.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PieChart,
                            contentDescription = null,
                            tint = AccentPink,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = "Expenses Pivot • $filterLabel",
                        color = HomeTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = Color.White.copy(alpha = 0.10f),
                        modifier = Modifier.clickable { onEditCategories() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Pivot Categories",
                                tint = AccentBlue,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = if (excludedCategories.isNotEmpty()) "Excl. ${excludedCategories.size}" else "All",
                                color = AccentBlue,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = AccentPink.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "$transactionCount records",
                            color = AccentPink,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Pivot Donut Chart
                val total = totalSpent.coerceAtLeast(1.0)
                Box(
                    modifier = Modifier.size(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 12.dp.toPx()
                        if (categoryBreakdown.isEmpty() || totalSpent <= 0.0) {
                            drawArc(
                                color = Color.White.copy(alpha = 0.12f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        } else {
                            var startAngle = -90f
                            categoryBreakdown.forEachIndexed { index, cat ->
                                val sweep = (cat.totalAmount / total).toFloat() * 360f
                                if (sweep > 0f) {
                                    drawArc(
                                        color = PivotColors[index % PivotColors.size],
                                        startAngle = startAngle,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                    startAngle += sweep
                                }
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Spent",
                            color = HomeTextSecondary,
                            fontSize = 10.sp
                        )
                        Text(
                            text = currencyFormat.format(totalSpent),
                            color = HomeTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                // Category Legend / Pivot Breakdown
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (categoryBreakdown.isEmpty()) {
                        Text(
                            text = "No expense breakdown for $filterLabel yet.",
                            color = HomeTextSecondary,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "Tap to view or add expenses",
                            color = AccentBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        categoryBreakdown.take(4).forEachIndexed { index, cat ->
                            val color = PivotColors[index % PivotColors.size]
                            val pct = ((cat.totalAmount / total) * 100).toInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                    Text(
                                        text = cat.category,
                                        color = HomeTextPrimary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${currencyFormat.format(cat.totalAmount)} ($pct%)",
                                    color = HomeTextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (categoryBreakdown.size > 4) {
                            Text(
                                text = "+${categoryBreakdown.size - 4} more categories",
                                color = AccentPink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (totalIncome > 0.0) {
                        Text(
                            text = "Income: ${currencyFormat.format(totalIncome)}",
                            color = AccentMint,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (excludedCategories.isNotEmpty()) {
                        Text(
                            text = "Excl: ${excludedCategories.sorted().joinToString(", ")}",
                            color = HomeTextSecondary.copy(alpha = 0.75f),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { onEditCategories() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCircleAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    borderColor: Color = HomeCardBorder,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = HomeCardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun FrostedHomeCard(
    modifier: Modifier = Modifier,
    borderColor: Color = HomeCardBorder.copy(alpha = 0.85f),
    borderBrush: Brush? = null,
    tintAccent: Color? = null,
    content: @Composable () -> Unit
) {
    val effectiveBorder = if (borderBrush != null) {
        BorderStroke(1.5.dp, borderBrush)
    } else {
        BorderStroke(1.dp, borderColor)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = HomeCardBg.copy(alpha = 0.90f),
        border = effectiveBorder
    ) {
        if (tintAccent != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                tintAccent.copy(alpha = 0.10f),
                                Color.Transparent
                            )
                        )
                    )
            ) {
                content()
            }
        } else {
            content()
        }
    }
}

private fun formatUsernameFromEmail(email: String): String {
    val raw = email.substringBefore("@")
        .replace(Regex("[._-]+"), " ")
        .trim()
    if (raw.isBlank()) return "User"
    return raw.split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .joinToString(" ") { part ->
            part.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
            }
        }
}
