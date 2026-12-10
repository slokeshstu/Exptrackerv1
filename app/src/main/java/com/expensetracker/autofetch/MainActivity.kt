package com.expensetracker.autofetch

import android.Manifest
import android.accounts.AccountManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.expensetracker.autofetch.data.local.AppPreferences
import com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager
import com.expensetracker.autofetch.domain.BiometricLockHelper
import com.expensetracker.autofetch.service.BankNotificationListener
import java.util.Locale
import kotlinx.coroutines.launch
import com.expensetracker.autofetch.ui.screens.BiometricLockScreen
import com.expensetracker.autofetch.ui.screens.DashboardScreen
import com.expensetracker.autofetch.ui.screens.HealthTabScreen
import com.expensetracker.autofetch.ui.screens.HomeScreen
import com.expensetracker.autofetch.ui.screens.KhatabookScreen
import com.expensetracker.autofetch.ui.screens.NotesScreen
import com.expensetracker.autofetch.ui.screens.ProfileScreen
import com.expensetracker.autofetch.ui.screens.TaskScreen
import com.expensetracker.autofetch.ui.screens.splitwise.SplitwiseScreen
import com.expensetracker.autofetch.ui.theme.ExpenseTrackerTheme
import com.expensetracker.autofetch.ui.viewmodel.HealthViewModel
import com.expensetracker.autofetch.ui.viewmodel.HealthViewModelFactory
import com.expensetracker.autofetch.ui.viewmodel.KhatabookViewModel
import com.expensetracker.autofetch.ui.viewmodel.KhatabookViewModelFactory
import com.expensetracker.autofetch.ui.viewmodel.NoteViewModel
import com.expensetracker.autofetch.ui.viewmodel.NoteViewModelFactory
import com.expensetracker.autofetch.ui.viewmodel.SplitwiseViewModel
import com.expensetracker.autofetch.ui.viewmodel.SplitwiseViewModelFactory
import com.expensetracker.autofetch.ui.viewmodel.TaskViewModel
import com.expensetracker.autofetch.ui.viewmodel.TaskViewModelFactory
import com.expensetracker.autofetch.ui.viewmodel.TransactionViewModel
import com.expensetracker.autofetch.ui.viewmodel.TransactionViewModelFactory

class MainActivity : FragmentActivity() {

    private val transactionViewModel: TransactionViewModel by viewModels {
        TransactionViewModelFactory((application as ExpenseApplication).repository)
    }

    private val taskViewModel: TaskViewModel by viewModels {
        TaskViewModelFactory((application as ExpenseApplication).taskRepository)
    }

    private val splitwiseViewModel: SplitwiseViewModel by viewModels {
        SplitwiseViewModelFactory((application as ExpenseApplication).splitwiseRepository)
    }

    private val healthViewModel: HealthViewModel by viewModels {
        HealthViewModelFactory((application as ExpenseApplication).database.medicalDao())
    }

    private val khatabookViewModel: KhatabookViewModel by viewModels {
        KhatabookViewModelFactory((application as ExpenseApplication).khatabookRepository)
    }

    private val noteViewModel: NoteViewModel by viewModels {
        NoteViewModelFactory((application as ExpenseApplication).noteRepository)
    }

    private val isSmsRestrictedBlocked = mutableStateOf(false)
    private val isAppUnlockedState = mutableStateOf(true)
    private var suppressNextBackgroundLock = false

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        checkPermissionStates()
        val hasReceiveSms = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECEIVE_SMS
        ) == PackageManager.PERMISSION_GRANTED
        val hasReadSms = ContextCompat.checkSelfPermission(
            this, Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasReceiveSms || !hasReadSms) {
            val canShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                this, Manifest.permission.READ_SMS
            ) || ActivityCompat.shouldShowRequestPermissionRationale(
                this, Manifest.permission.RECEIVE_SMS
            )
            if (!canShowRationale) {
                isSmsRestrictedBlocked.value = true
            }
        } else {
            isSmsRestrictedBlocked.value = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            isAppUnlockedState.value = !AppPreferences.isBiometricLockEnabled(this)
        }

        setContent {
            ExpenseTrackerTheme {
                val transactionState by transactionViewModel.uiState.collectAsState()
                val taskState by taskViewModel.uiState.collectAsState()
                val splitwiseState by splitwiseViewModel.uiState.collectAsState()
                val healthPatients by healthViewModel.allPatients.collectAsState()
                val healthEpisodes by healthViewModel.allEpisodes.collectAsState()
                val khatabookState by khatabookViewModel.uiState.collectAsState()
                val noteState by noteViewModel.uiState.collectAsState()
                var selectedTab by rememberSaveable { mutableIntStateOf(0) }
                var openNoteComposerOnStart by rememberSaveable { mutableStateOf(false) }
                var openNoteChecklistOnStart by rememberSaveable { mutableStateOf(false) }
                var showProfileScreen by rememberSaveable { mutableStateOf(false) }
                var profileRefreshKey by rememberSaveable { mutableIntStateOf(0) }
                val isAppUnlocked by isAppUnlockedState
                val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                val drawerScope = rememberCoroutineScope()

                SideEffect {
                    val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars =
                        isAppUnlocked && !showProfileScreen && selectedTab != 0 && selectedTab != 5 && selectedTab != 6
                }

                LaunchedEffect(isAppUnlocked) {
                    if (!isAppUnlocked && AppPreferences.isBiometricLockEnabled(this@MainActivity)) {
                        triggerBiometricUnlock()
                    }
                }

                if (!isAppUnlocked && AppPreferences.isBiometricLockEnabled(this@MainActivity)) {
                    BiometricLockScreen(onUnlockClick = { triggerBiometricUnlock() })
                } else {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        gesturesEnabled = !showProfileScreen,
                        drawerContent = {
                            AppMenuDrawerSheet(
                                selectedTab = selectedTab,
                                profileRefreshKey = profileRefreshKey,
                                pendingTasksCount = taskState.allTasks.count { !it.isCompleted },
                                notesCount = noteState.allNotes.size,
                                onOpenProfile = {
                                    drawerScope.launch { drawerState.close() }
                                    showProfileScreen = true
                                },
                                onSelectTab = { tab ->
                                    drawerScope.launch { drawerState.close() }
                                    showProfileScreen = false
                                    selectedTab = tab
                                },
                                onExportAllExcel = {
                                    drawerScope.launch { drawerState.close() }
                                    exportAllDataToExcel()
                                },
                                onEmailAllExcel = {
                                    drawerScope.launch { drawerState.close() }
                                    emailAllDataExcel()
                                }
                            )
                        }
                    ) {
                        BackHandler(enabled = drawerState.isOpen) {
                            drawerScope.launch { drawerState.close() }
                        }

                        if (showProfileScreen) {
                            BackHandler { showProfileScreen = false }
                            ProfileScreen(
                                isSmsGranted = transactionState.isSmsPermissionGranted,
                                isNotificationAccessGranted = transactionState.isNotificationListenerEnabled,
                                onBack = { showProfileScreen = false },
                                onExportAllExcel = { exportAllDataToExcel() },
                                onEmailAllExcel = { emailAllDataExcel() },
                                onSyncSmsInbox = { transactionViewModel.syncSmsInbox(this@MainActivity) },
                                onRequestSmsPermission = { requestSmsPermissions() },
                                onOpenNotificationSettings = { openNotificationListenerSettings() },
                                onSyncToSheets = { ctx, callback ->
                                    transactionViewModel.syncToGoogleSheets(ctx, callback)
                                },
                                onProfileChanged = { profileRefreshKey++ },
                                onLockAppNow = {
                                    showProfileScreen = false
                                    isAppUnlockedState.value = false
                                }
                            )
                        } else if (selectedTab == 5) {
                            BackHandler(enabled = !drawerState.isOpen) { selectedTab = 0 }
                            KhatabookScreen(
                                state = khatabookState,
                                onBackToHome = { selectedTab = 0 },
                                onAddCustomer = { name, phone, partyType, notes, onCreated ->
                                    khatabookViewModel.addCustomer(name, phone, partyType, notes, onCreated)
                                },
                                onUpdateCustomer = { customer ->
                                    khatabookViewModel.updateCustomer(customer)
                                },
                                onDeleteCustomer = { customerId ->
                                    khatabookViewModel.deleteCustomer(customerId)
                                },
                                onAddEntry = { customerId, amount, type, note, timestamp, billUri ->
                                    khatabookViewModel.addEntry(customerId, amount, type, note, timestamp, billUri)
                                },
                                onUpdateEntry = { entry ->
                                    khatabookViewModel.updateEntry(entry)
                                },
                                onDeleteEntry = { entryId ->
                                    khatabookViewModel.deleteEntry(entryId)
                                }
                            )
                        } else if (selectedTab == 6) {
                            BackHandler(enabled = !drawerState.isOpen) { selectedTab = 0 }
                            NotesScreen(
                                state = noteState,
                                openComposerOnStart = openNoteComposerOnStart,
                                openChecklistOnStart = openNoteChecklistOnStart,
                                onConsumeStartComposer = {
                                    openNoteComposerOnStart = false
                                    openNoteChecklistOnStart = false
                                },
                                onBackToHome = { selectedTab = 0 },
                                onSearchQueryChanged = { noteViewModel.setSearchQuery(it) },
                                onQuickFilterChanged = { noteViewModel.setQuickFilter(it) },
                                onSelectedLabelChanged = { noteViewModel.setSelectedLabel(it) },
                                onToggleViewMode = { noteViewModel.toggleViewMode() },
                                onAddNote = { title, content, isChecklist, isPinned, labels ->
                                    noteViewModel.addNote(title, content, isChecklist, isPinned, labels)
                                },
                                onUpdateNote = { noteViewModel.updateNote(it) },
                                onTogglePin = { noteViewModel.togglePin(it) },
                                onToggleChecklistItem = { note, idx ->
                                    noteViewModel.toggleChecklistItem(note, idx)
                                },
                                onDeleteNote = { noteViewModel.deleteNote(it) }
                            )
                        } else {
                            BackHandler(enabled = selectedTab != 0 && !drawerState.isOpen) {
                                selectedTab = 0
                            }

                            Scaffold(
                                containerColor = if (selectedTab == 0) Color(0xFF130F21) else MaterialTheme.colorScheme.background
                            ) { paddingValues ->
                                Box(
                                    modifier = if (selectedTab == 0) {
                                        Modifier.fillMaxSize()
                                    } else {
                                        Modifier
                                            .fillMaxSize()
                                            .padding(paddingValues)
                                    }
                                ) {
                                    when (selectedTab) {
                                        0 -> HomeScreen(
                                            transactionState = transactionState,
                                            taskState = taskState,
                                            splitwiseState = splitwiseState,
                                            patients = healthPatients,
                                            episodes = healthEpisodes,
                                            khatabookState = khatabookState,
                                            noteState = noteState,
                                            profileRefreshKey = profileRefreshKey,
                                            onNavigateToTab = { tab -> selectedTab = tab },
                                            onOpenNewNote = { isChecklist ->
                                                openNoteComposerOnStart = true
                                                openNoteChecklistOnStart = isChecklist
                                                selectedTab = 6
                                            },
                                            onOpenMenu = {
                                                drawerScope.launch { drawerState.open() }
                                            },
                                            onOpenProfile = { showProfileScreen = true },
                                            onExportAllExcel = { exportAllDataToExcel() },
                                            onEmailAllExcel = { emailAllDataExcel() },
                                            onSyncSmsInbox = { transactionViewModel.syncSmsInbox(this@MainActivity) },
                                            onRequestSmsPermission = { requestSmsPermissions() },
                                            onPivotExcludedCategoriesChanged = { excluded ->
                                                transactionViewModel.setPivotExcludedCategories(excluded)
                                            }
                                        )
                                        1 -> DashboardScreen(
                                            state = transactionState,
                                            isSmsRestrictedBlocked = isSmsRestrictedBlocked.value,
                                            onDismissSmsRestrictedDialog = { isSmsRestrictedBlocked.value = false },
                                            onRequestSmsPermission = { requestSmsPermissions() },
                                            onOpenNotificationSettings = { openNotificationListenerSettings() },
                                            onDeleteTransaction = { id -> transactionViewModel.deleteTransaction(id) },
                                            onAddTransaction = { amount, merchant, category, description, type, account, timestamp ->
                                                transactionViewModel.addTransaction(amount, merchant, category, description, type, account, timestamp)
                                            },
                                            onUpdateTransaction = { tx, amount, merchant, category, description, type, account, newTimestamp ->
                                                transactionViewModel.updateTransaction(
                                                    id = tx.id,
                                                    amount = amount,
                                                    merchant = merchant,
                                                    category = category,
                                                    description = description,
                                                    type = type,
                                                    accountOrCard = account,
                                                    timestamp = newTimestamp,
                                                    source = tx.source,
                                                    rawText = tx.rawText,
                                                    dedupHash = tx.dedupHash
                                                )
                                            },
                                            onExportToSheets = { exportAllDataToExcel() },
                                            onEmailCsv = { emailAllDataExcel() },
                                            onSyncToSheets = { ctx, callback ->
                                                transactionViewModel.syncToGoogleSheets(ctx, callback)
                                            },
                                            onDateFilterSelected = { filter ->
                                                transactionViewModel.setDateFilter(filter)
                                            },
                                            onCustomDateRangeSelected = { start, end ->
                                                transactionViewModel.setCustomDateRange(start, end)
                                            },
                                            onCategoryFilterSelected = { categories ->
                                                transactionViewModel.setCategoryFilter(categories)
                                            },
                                            onPivotExcludedCategoriesChanged = { excluded ->
                                                transactionViewModel.setPivotExcludedCategories(excluded)
                                            },
                                            onAmountRangeFilterSelected = { min, max ->
                                                transactionViewModel.setAmountRangeFilter(min, max)
                                            },
                                            onClearAllFilters = {
                                                transactionViewModel.clearAllFilters()
                                            },
                                            onSyncSmsInbox = {
                                                transactionViewModel.syncSmsInbox(this@MainActivity)
                                            },
                                            profileRefreshKey = profileRefreshKey,
                                            onOpenProfile = { showProfileScreen = true },
                                            onOpenMenu = {
                                                drawerScope.launch { drawerState.open() }
                                            }
                                        )
                                        2 -> TaskScreen(
                                            state = taskState,
                                            onFilterChanged = { filter -> taskViewModel.setFilter(filter) },
                                            onSearchQueryChanged = { query -> taskViewModel.setSearchQuery(query) },
                                            onAddTask = { title, desc, dueTime, priority, recurrence ->
                                                taskViewModel.addTask(title, desc, dueTime, priority, recurrence)
                                            },
                                            onUpdateTask = { task ->
                                                taskViewModel.updateTask(task)
                                            },
                                            onUpdateCompletion = { task, completed ->
                                                taskViewModel.updateTaskCompletion(task, completed)
                                            },
                                            onPostponeTask = { task, newDue ->
                                                taskViewModel.postponeTask(task, newDue)
                                            },
                                            onDeleteTask = { id -> taskViewModel.deleteTask(id) },
                                            profileRefreshKey = profileRefreshKey,
                                            onOpenMenu = {
                                                drawerScope.launch { drawerState.open() }
                                            }
                                        )
                                        3 -> SplitwiseScreen(
                                            viewModel = splitwiseViewModel,
                                            profileRefreshKey = profileRefreshKey,
                                            onOpenMenu = {
                                                drawerScope.launch { drawerState.open() }
                                            }
                                        )
                                        4 -> HealthTabScreen(
                                            viewModel = healthViewModel,
                                            profileRefreshKey = profileRefreshKey,
                                            onOpenMenu = {
                                                drawerScope.launch { drawerState.open() }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun triggerBiometricUnlock() {
        if (!BiometricLockHelper.canAuthenticate(this)) {
            isAppUnlockedState.value = true
            return
        }
        BiometricLockHelper.authenticate(
            activity = this,
            title = "Unlock Handy Book",
            subtitle = "Verify your fingerprint or device PIN",
            onSuccess = { isAppUnlockedState.value = true },
            onError = { /* Keep lock screen visible with Unlock button */ }
        )
    }

    private fun exportAllDataToExcel() {
        lifecycleScope.launch {
            try {
                val db = (application as ExpenseApplication).database
                val result = com.expensetracker.autofetch.data.local.WorkbookExcelExporter.exportAllDataWorkbook(
                    context = this@MainActivity,
                    database = db,
                    saveCopyToDownloads = true
                )
                val savedBillsCount = if (result.attachedBillFiles.isNotEmpty()) {
                    com.expensetracker.autofetch.data.local.KhataBillAttachmentHelper
                        .saveBillFilesToDownloads(this@MainActivity, result.attachedBillFiles)
                } else {
                    0
                }
                if (result.savedToDownloads || savedBillsCount > 0) {
                    val billMsg = if (savedBillsCount > 0) " + $savedBillsCount bill(s) in Downloads/HandyBook_Bills" else ""
                    android.widget.Toast.makeText(
                        this@MainActivity,
                        "Downloaded ${result.downloadsLocationNote}$billMsg",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
                val workbookUri = androidx.core.content.FileProvider.getUriForFile(
                    this@MainActivity,
                    "$packageName.fileprovider",
                    result.cacheFile
                )
                val attachmentUris = arrayListOf(workbookUri)
                result.attachedBillFiles.forEach { billFile ->
                    runCatching {
                        attachmentUris += androidx.core.content.FileProvider.getUriForFile(
                            this@MainActivity,
                            "$packageName.fileprovider",
                            billFile
                        )
                    }
                }
                val intent = if (attachmentUris.size > 1) {
                    Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                        type = "*/*"
                        putParcelableArrayListExtra(Intent.EXTRA_STREAM, attachmentUris)
                        putExtra(Intent.EXTRA_SUBJECT, "Handy Book All Data Export & Attached Bills")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                } else {
                    Intent(Intent.ACTION_SEND).apply {
                        type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        putExtra(Intent.EXTRA_STREAM, workbookUri)
                        putExtra(Intent.EXTRA_SUBJECT, "Handy Book All Data Export (.xlsx)")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
                suppressNextBackgroundLock = true
                startActivity(Intent.createChooser(intent, "Open / Save Excel Workbook"))
            } catch (e: Exception) {
                e.printStackTrace()
                android.widget.Toast.makeText(
                    this@MainActivity,
                    "Excel export failed: ${e.message}",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun emailAllDataExcel() {
        lifecycleScope.launch {
            try {
                val db = (application as ExpenseApplication).database
                val result = com.expensetracker.autofetch.data.local.WorkbookExcelExporter.exportAllDataWorkbook(
                    context = this@MainActivity,
                    database = db,
                    saveCopyToDownloads = false
                )
                val workbookUri = androidx.core.content.FileProvider.getUriForFile(
                    this@MainActivity,
                    "$packageName.fileprovider",
                    result.cacheFile
                )
                val attachmentUris = arrayListOf(workbookUri)
                result.attachedBillFiles.forEach { billFile ->
                    runCatching {
                        attachmentUris += androidx.core.content.FileProvider.getUriForFile(
                            this@MainActivity,
                            "$packageName.fileprovider",
                            billFile
                        )
                    }
                }
                val billSuffix = if (result.attachedBillFiles.isNotEmpty()) {
                    " and ${result.attachedBillFiles.size} attached bill file(s)"
                } else {
                    ""
                }
                val subject = "Handy Book Full Report (Expenses, Tasks, Splitwise, Health, Cashflow)"
                val body = "Please find attached your Handy Book Excel workbook with Expenses, Tasks, Splitwise, Health, and Cashflow tabs$billSuffix."
                val intent = if (attachmentUris.size > 1) {
                    Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                        setPackage("com.google.android.gm")
                        type = "*/*"
                        putParcelableArrayListExtra(Intent.EXTRA_STREAM, attachmentUris)
                        putExtra(Intent.EXTRA_SUBJECT, subject)
                        putExtra(Intent.EXTRA_TEXT, body)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                } else {
                    Intent(Intent.ACTION_SEND).apply {
                        setPackage("com.google.android.gm")
                        type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        putExtra(Intent.EXTRA_STREAM, workbookUri)
                        putExtra(Intent.EXTRA_SUBJECT, subject)
                        putExtra(Intent.EXTRA_TEXT, body)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
                suppressNextBackgroundLock = true
                try {
                    startActivity(intent)
                } catch (_: Exception) {
                    val fallbackIntent = Intent(intent).apply {
                        setPackage(null)
                    }
                    startActivity(Intent.createChooser(fallbackIntent, "Send Handy Book Report"))
                }
            } catch (e: Exception) {
                e.printStackTrace()
                android.widget.Toast.makeText(
                    this@MainActivity,
                    "Email export failed: ${e.message}",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        val recentExternal = AppPreferences.consumeRecentExternalLaunch()
        if (!isChangingConfigurations &&
            !suppressNextBackgroundLock &&
            !recentExternal &&
            AppPreferences.isBiometricLockEnabled(this) &&
            AppPreferences.isLockOnBackgroundEnabled(this)
        ) {
            isAppUnlockedState.value = false
        }
    }

    override fun onResume() {
        super.onResume()
        suppressNextBackgroundLock = false
        checkPermissionStates()
    }

    private fun checkPermissionStates() {
        val hasReceiveSms = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECEIVE_SMS
        ) == PackageManager.PERMISSION_GRANTED
        val hasReadSms = ContextCompat.checkSelfPermission(
            this, Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        val hasSms = hasReceiveSms && hasReadSms

        if (hasSms) {
            isSmsRestrictedBlocked.value = false
        }

        val hasNotificationAccess = isNotificationListenerEnabled()
        transactionViewModel.updatePermissions(hasSms, hasNotificationAccess)

        if (hasReadSms) {
            transactionViewModel.syncSmsInbox(this)
        }
    }

    private fun requestSmsPermissions() {
        suppressNextBackgroundLock = true
        val permissions = mutableListOf(
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_SMS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        requestPermissionLauncher.launch(permissions.toTypedArray())
    }

    private fun openNotificationListenerSettings() {
        suppressNextBackgroundLock = true
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val cn = ComponentName(this, BankNotificationListener::class.java)
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        return flat != null && flat.contains(cn.flattenToString())
    }
}

private data class AppMenuTab(
    val index: Int,
    val label: String,
    val icon: ImageVector,
    val accent: Color,
    val badge: String? = null
)

@Composable
private fun AppMenuDrawerSheet(
    selectedTab: Int,
    profileRefreshKey: Int,
    pendingTasksCount: Int,
    notesCount: Int,
    onOpenProfile: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onExportAllExcel: () -> Unit,
    onEmailAllExcel: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("home_ui_prefs", Context.MODE_PRIVATE) }
    val customDisplayName = remember(profileRefreshKey) {
        prefs.getString("display_name", "") ?: ""
    }
    val savedGoogleName = remember(profileRefreshKey) { GoogleSheetsSyncManager.getSavedName(context) }
    val savedGoogleEmail = remember(profileRefreshKey) { GoogleSheetsSyncManager.getSavedEmail(context) }
    val deviceGoogleEmail = remember {
        try {
            AccountManager.get(context).getAccountsByType("com.google").firstOrNull()?.name ?: ""
        } catch (_: Exception) {
            ""
        }
    }
    val displayName = remember(customDisplayName, savedGoogleName, savedGoogleEmail, deviceGoogleEmail) {
        when {
            customDisplayName.isNotBlank() -> customDisplayName
            savedGoogleName.isNotBlank() -> savedGoogleName
            savedGoogleEmail.isNotBlank() -> formatDrawerUsername(savedGoogleEmail)
            deviceGoogleEmail.isNotBlank() -> formatDrawerUsername(deviceGoogleEmail)
            else -> "User"
        }
    }
    val displayEmail = savedGoogleEmail.ifBlank { deviceGoogleEmail.ifBlank { "Profile, Backup & Settings" } }
    val avatarVersion = remember(profileRefreshKey) { AppPreferences.getProfileAvatarVersion(context) }
    val avatarFile = remember(avatarVersion) { AppPreferences.getProfileAvatarFile(context) }

    val drawerBorderBrush = remember {
        Brush.linearGradient(
            colors = listOf(Color(0xFF6DA6FF).copy(alpha = 0.80f), Color(0xFF38BDF8).copy(alpha = 0.50f))
        )
    }

    val menuTabs = remember(pendingTasksCount, notesCount) {
        listOf(
            AppMenuTab(0, "Home", Icons.Default.Home, Color(0xFF6DA6FF)),
            AppMenuTab(1, "Expenses", Icons.AutoMirrored.Filled.ReceiptLong, Color(0xFFEC72E9)),
            AppMenuTab(
                2,
                "Tasks",
                Icons.Default.CheckCircle,
                Color(0xFFFBBF24),
                badge = if (pendingTasksCount > 0) pendingTasksCount.toString() else null
            ),
            AppMenuTab(3, "Splitwise", Icons.Default.Group, Color(0xFFA77DF8)),
            AppMenuTab(4, "Health", Icons.Default.MedicalServices, Color(0xFF34D399)),
            AppMenuTab(5, "Cashflow", Icons.Default.CurrencyExchange, Color(0xFF38BDF8)),
            AppMenuTab(
                6,
                "Notes",
                Icons.AutoMirrored.Filled.StickyNote2,
                Color(0xFF6DA6FF),
                badge = if (notesCount > 0) notesCount.toString() else null
            )
        )
    }

    ModalDrawerSheet(
        modifier = Modifier.width(304.dp),
        drawerContainerColor = Color(0xFF151026),
        drawerContentColor = Color(0xFFF8F7FF)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF1A152C), Color(0xFF130F21))
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Top of Menu Bar: Profile Section
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenProfile),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF261F3E).copy(alpha = 0.92f),
                border = BorderStroke(1.5.dp, drawerBorderBrush)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF6DA6FF).copy(alpha = 0.12f), Color.Transparent)
                            )
                        )
                        .padding(11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (avatarFile != null) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF261F3E),
                            border = BorderStroke(1.5.dp, Color(0xFF38BDF8)),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(avatarFile)
                                    .memoryCacheKey("drawer_avatar_$avatarVersion")
                                    .diskCacheKey("drawer_avatar_$avatarVersion")
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Profile",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFF1D4ED8), Color(0xFF0EA5E9))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "Profile",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            color = Color(0xFFF8F7FF),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = displayEmail,
                            color = Color(0xFFB5ACD4),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = Color(0xFF6DA6FF).copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "Profile & Settings",
                                color = Color(0xFF38BDF8),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open Profile",
                        tint = Color(0xFF6DA6FF)
                    )
                }
            }

            HorizontalDivider(color = Color(0xFF6DA6FF).copy(alpha = 0.22f))

            Text(
                text = "SECTIONS",
                color = Color(0xFFB5ACD4),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                menuTabs.forEach { tab ->
                    val isSelected = selectedTab == tab.index
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectTab(tab.index) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) Color(0xFF261F3E).copy(alpha = 0.95f) else Color(0xFF261F3E).copy(alpha = 0.45f),
                        border = if (isSelected) {
                            BorderStroke(1.5.dp, drawerBorderBrush)
                        } else {
                            BorderStroke(1.dp, Color(0xFF6DA6FF).copy(alpha = 0.18f))
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(tab.accent.copy(alpha = if (isSelected) 0.24f else 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = tab.accent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Text(
                                text = tab.label,
                                color = if (isSelected) Color(0xFFF8F7FF) else Color(0xFFD7D1EC),
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )

                            if (tab.badge != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = tab.accent.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = tab.badge,
                                        color = tab.accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            } else if (isSelected) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = Color(0xFF6DA6FF).copy(alpha = 0.22f))

            Text(
                text = "QUICK ACTIONS",
                color = Color(0xFFB5ACD4),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onExportAllExcel),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF261F3E).copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, Color(0xFF6DA6FF).copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Export Excel",
                            tint = Color(0xFF6DA6FF),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Excel",
                            color = Color(0xFFF8F7FF),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onEmailAllExcel),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF261F3E).copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, Color(0xFF6DA6FF).copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = "Email Report",
                            tint = Color(0xFFEC72E9),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Email",
                            color = Color(0xFFF8F7FF),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenProfile),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF261F3E).copy(alpha = 0.70f),
                border = BorderStroke(1.dp, Color(0xFF6DA6FF).copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Backup, Lock & Preferences",
                        color = Color(0xFFD7D1EC),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

private fun formatDrawerUsername(email: String): String {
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
