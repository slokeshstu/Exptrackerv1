package com.expensetracker.autofetch.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.text.font.FontStyle
import com.expensetracker.autofetch.data.local.AppDatabase
import com.expensetracker.autofetch.data.local.DatabaseBackupManager
import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.TransactionType
import com.expensetracker.autofetch.ui.theme.ExpenseRed
import com.expensetracker.autofetch.ui.theme.IncomeGreen
import com.expensetracker.autofetch.ui.viewmodel.DashboardUiState
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

val categorySubCategories = mapOf(
    "Travel" to listOf("Cabs & Rides", "Flights & Trains", "Fuel & Tolls", "General"),
    "Veg" to listOf("Vegetables", "E-Commerce", "Delivery", "Fresh Fruits", "Organic", "General"),
    "Dairy" to listOf("Milk", "Curd", "Paneer", "E-Commerce", "General"),
    "Home Needs" to listOf("Water", "Gas", "E-Commerce", "Online Delivery", "Maintenance", "Appliances", "Cleaning", "General"),
    "Food" to listOf("Restaurants", "Delivery", "Dining Out", "General"),
    "Personal Care" to listOf("Grooming", "Skincare", "Salon", "E-Commerce", "General"),
    "Fruits" to listOf("Fresh Fruits", "Juice", "General"),
    "Snacks" to listOf("Tea & Coffee", "Bakery", "Sweets", "Restaurants", "General"),
    "Pooja" to listOf("Offerings", "Flowers", "Samagri", "General"),
    "Monthly Commitment" to listOf("Electricity", "Rent & Regular", "Rent", "Wi-Fi", "OTT Subscriptions", "Maintenance", "General"),
    "Stationary" to listOf("Books & Supplies", "Books", "Pens", "Office Supplies", "General"),
    "Groceries" to listOf("Supermarket", "Online Delivery", "Delivery", "E-Commerce", "General"),
    "Toys" to listOf("Board Games", "Action Figures", "General"),
    "Entertainment" to listOf("Movies & Events", "Movies", "Gaming", "Events", "General"),
    "Vehicle" to listOf("Fuel", "Service & Repair", "Parking", "E-Commerce", "General"),
    "Bill Payment" to listOf("Electricity", "Water", "Gas", "Credit Card", "General"),
    "Medical" to listOf("Pharmacy & Medicines", "Doctors & Hospitals", "Lab Tests", "General"),
    "Dry Fruits" to listOf("Nuts & Seeds", "E-Commerce", "General"),
    "Recharge" to listOf("Mobile", "DTH", "Fastag", "General"),
    "Yearly Commitment" to listOf("Annual", "Insurance", "Annual Subscriptions", "Tax", "General"),
    "Gift" to listOf("Birthday", "Anniversary", "General"),
    "Office Party" to listOf("Team Lunch", "Snacks", "Celebration", "General"),
    "Add Income" to listOf("Salary", "Freelance", "Dividends", "General")
)

fun deduceCategory(
    descriptionText: String,
    merchantText: String,
    existingTransactions: List<TransactionEntity>
): String? {
    val trimmedDesc = descriptionText.trim()
    val trimmedMerchant = merchantText.trim()

    // 1. Exact match against existing transaction description (user's past entered data takes top priority!)
    if (trimmedDesc.isNotBlank()) {
        val matchDesc = existingTransactions.lastOrNull { 
            it.description.isNotBlank() && it.description.equals(trimmedDesc, ignoreCase = true) 
        }
        if (matchDesc != null && matchDesc.category.isNotBlank()) {
            return matchDesc.category
        }
    }

    // 2. Definite keyword match on Description (e.g. "Rapido from school" -> "rapido" -> "Travel")
    if (trimmedDesc.isNotBlank()) {
        val found = com.expensetracker.autofetch.parser.CategorizationEngine.findCategory(trimmedDesc)
        if (found != null) return found.first
    }

    // 3. Partial match against existing transaction description (user past entered data!)
    if (trimmedDesc.length >= 3) {
        val matchDescPartial = existingTransactions.lastOrNull { 
            it.description.isNotBlank() && (it.description.contains(trimmedDesc, ignoreCase = true) || trimmedDesc.contains(it.description, ignoreCase = true))
        }
        if (matchDescPartial != null && matchDescPartial.category.isNotBlank()) {
            return matchDescPartial.category
        }
    }

    // 4. Definite keyword match on Merchant (e.g. "Rapido" -> "Travel")
    if (trimmedMerchant.isNotBlank()) {
        val found = com.expensetracker.autofetch.parser.CategorizationEngine.findCategory(trimmedMerchant)
        if (found != null) return found.first
    }

    // 5. Exact match against existing transaction merchant (only non-blank exact match)
    if (trimmedMerchant.isNotBlank()) {
        val matchMerchant = existingTransactions.lastOrNull { 
            it.merchant.isNotBlank() && it.merchant.equals(trimmedMerchant, ignoreCase = true) 
        }
        if (matchMerchant != null && matchMerchant.category.isNotBlank()) {
            return matchMerchant.category
        }
    }

    return null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onRequestSmsPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onAddTransaction: (Double, String, String, String, String, TransactionType, String?, Long) -> Unit,
    onUpdateTransaction: (TransactionEntity, Double, String, String, String, String, TransactionType, String?, Long) -> Unit,
    onExportToSheets: () -> Unit,
    onEmailCsv: () -> Unit,
    onSyncToSheets: (android.content.Context, (Boolean) -> Unit) -> Unit,
    onDateFilterSelected: (com.expensetracker.autofetch.ui.viewmodel.DateFilter) -> Unit = {},
    onCustomDateRangeSelected: (Long, Long) -> Unit = { _, _ -> },
    onSyncSmsInbox: () -> Unit = {}
) {
    val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    var showAddDialog by remember { mutableStateOf(false) }
    var showSheetsConfig by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var viewingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var drillingCategory by remember { mutableStateOf<String?>(null) }
    var showOverallCategoryDialog by remember { mutableStateOf(false) }
    var showSmsConsentDialog by remember { mutableStateOf(false) }
    var showRestrictedSettingsDialog by remember { mutableStateOf(false) }
    var showCustomDateDialog by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(top = 0.dp),
                title = {
                    Text(
                        "Handy Book",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 20.sp
                    )
                },
                actions = {
                    IconButton(onClick = { showProfileDialog = true }) {
                        Icon(Icons.Default.AccountCircle, contentDescription = "Profile & Account", tint = MaterialTheme.colorScheme.onBackground)
                    }
                    IconButton(onClick = onExportToSheets) {
                        Icon(Icons.Default.Download, contentDescription = "Export CSV", tint = MaterialTheme.colorScheme.onBackground)
                    }
                    IconButton(onClick = onEmailCsv) {
                        Icon(Icons.Default.Email, contentDescription = "Email CSV Report", tint = MaterialTheme.colorScheme.onBackground)
                    }
                    IconButton(onClick = {
                        coroutineScope.launch {
                            isRefreshing = true
                            onSyncSmsInbox()
                            kotlinx.coroutines.delay(600)
                            isRefreshing = false
                        }
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.onBackground)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            val gradientBrush = androidx.compose.ui.graphics.Brush.linearGradient(
                colors = listOf(Color(0xFF3B28CC), Color(0xFF14B8A6))
            )
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clickable { showAddDialog = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Transaction",
                    tint = Color.Unspecified,
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer(alpha = 0.99f)
                        .drawWithCache {
                            onDrawWithContent {
                                drawContent()
                                drawRect(brush = gradientBrush, blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop)
                            }
                        }
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                coroutineScope.launch {
                    isRefreshing = true
                    onSyncSmsInbox()
                    kotlinx.coroutines.delay(600)
                    isRefreshing = false
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Permission Banner (if either is missing)
                if (!state.isSmsPermissionGranted || !state.isNotificationListenerEnabled) {
                    item {
                        PermissionCard(
                            hasSms = state.isSmsPermissionGranted,
                            hasNotificationAccess = state.isNotificationListenerEnabled,
                            onRequestSms = { showSmsConsentDialog = true },
                            onOpenSettings = {
                                try {
                                    onOpenNotificationSettings()
                                } catch (_: Exception) {
                                    showRestrictedSettingsDialog = true
                                }
                            }
                        )
                    }
                }

                // Summary Totals (Single Pivot Widget at Top)
                item {
                    CategoryPieChartCard(
                        modifier = Modifier.fillMaxWidth(),
                        categorySpendList = state.categoryBreakdown,
                        totalSpent = state.totalExpenseMonth,
                        currencyFormat = currencyFormat,
                        onClick = { showOverallCategoryDialog = true }
                    )
                }

                // Recent Transactions Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Transaction Details",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            var expandedFilter by remember { mutableStateOf(false) }
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.clickable { expandedFilter = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(state.selectedFilter.label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                                DropdownMenu(
                                    expanded = expandedFilter,
                                    onDismissRequest = { expandedFilter = false }
                                ) {
                                    com.expensetracker.autofetch.ui.viewmodel.DateFilter.entries.forEach { filter ->
                                        DropdownMenuItem(
                                            text = { Text(filter.label) },
                                            onClick = {
                                                if (filter == com.expensetracker.autofetch.ui.viewmodel.DateFilter.CUSTOM) {
                                                    showCustomDateDialog = true
                                                } else {
                                                    onDateFilterSelected(filter)
                                                }
                                                expandedFilter = false
                                            }
                                        )
                                    }
                                }
                            }
                            Text(
                                "${state.transactions.size} records",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                        }
                    }
                }

                // Transactions List
                if (state.transactions.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No transactions yet. Add manually or wait for SMS/notifications.",
                                color = Color.Gray,
                                fontSize = 14.sp
                            )
                        }
                    }
                } else {
                    items(state.transactions, key = { it.id }) { tx ->
                        TransactionItem(
                            transaction = tx,
                            currencyFormat = currencyFormat,
                            onClick = { viewingTransaction = tx },
                            onEdit = { editingTransaction = tx },
                            onDelete = { onDeleteTransaction(tx.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddTransactionDialog(
            existingTransactions = state.transactions,
            onDismiss = { showAddDialog = false },
            onAdd = onAddTransaction
        )
    }

    if (showSheetsConfig) {
        GoogleSheetsSyncDialog(
            context = androidx.compose.ui.platform.LocalContext.current,
            onSyncNow = onSyncToSheets,
            onDismiss = { showSheetsConfig = false }
        )
    }

    if (showProfileDialog) {
        ProfileDialog(
            onDismiss = { showProfileDialog = false }
        )
    }

    editingTransaction?.let { tx ->
        EditTransactionDialog(
            transaction = tx,
            existingTransactions = state.transactions,
            onDismiss = { editingTransaction = null },
            onDelete = onDeleteTransaction,
            onAdd = onAddTransaction,
            onSave = { amount, merchant, category, subCategory, description, type, account, newTimestamp ->
                onUpdateTransaction(tx, amount, merchant, category, subCategory, description, type, account, newTimestamp)
            }
        )
    }

    viewingTransaction?.let { tx ->
        TransactionDetailsDialog(
            transaction = tx,
            currencyFormat = currencyFormat,
            onEdit = {
                viewingTransaction = null
                editingTransaction = tx
            },
            onDelete = {
                onDeleteTransaction(tx.id)
                viewingTransaction = null
            },
            onDismiss = { viewingTransaction = null }
        )
    }

    if (showOverallCategoryDialog) {
        val sortedCategories = remember(state.categoryBreakdown) {
            state.categoryBreakdown.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.category })
        }
        AlertDialog(
            onDismissRequest = { showOverallCategoryDialog = false },
            containerColor = Color.White,
            title = { Text("Overall Category Spends", fontWeight = FontWeight.Bold, color = Color(0xFF0F172A)) },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(350.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sortedCategories, key = { it.category }) { cat ->
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showOverallCategoryDialog = false
                                    drillingCategory = cat.category
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(cat.category, fontWeight = FontWeight.Medium, color = Color(0xFF0F172A), fontSize = 14.sp)
                                Text(currencyFormat.format(cat.totalAmount), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showOverallCategoryDialog = false }) {
                    Text("Close")
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }

    if (showSmsConsentDialog) {
        SmsConsentDialog(
            onDismiss = { showSmsConsentDialog = false },
            onConfirm = onRequestSmsPermission
        )
    }

    if (showRestrictedSettingsDialog) {
        RestrictedSettingsDialog(
            context = androidx.compose.ui.platform.LocalContext.current,
            onDismiss = { showRestrictedSettingsDialog = false }
        )
    }

    if (showCustomDateDialog) {
        CustomDateRangeDialog(
            onDismiss = { showCustomDateDialog = false },
            onConfirm = { start, end ->
                onCustomDateRangeSelected(start, end)
            }
        )
    }

    drillingCategory?.let { cat ->
        CategoryDrillDownDialog(
            categoryName = cat,
            transactions = state.transactions,
            currencyFormat = currencyFormat,
            onDismiss = {
                drillingCategory = null
                showOverallCategoryDialog = true
            },
            onTransactionClick = { tx ->
                drillingCategory = null
                viewingTransaction = tx
            }
        )
    }
}

@Composable
fun GoogleSheetsSyncDialog(
    context: android.content.Context,
    onSyncNow: (android.content.Context, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var webUrl by remember { mutableStateOf(com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager.getWebUrl(context)) }
    var isSyncing by remember { mutableStateOf(false) }
    var syncResultMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Google Sheets Sync", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Click 'Sync All Now' to manually update and push all local transactions to your Google Sheet.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = webUrl,
                    onValueChange = { webUrl = it },
                    label = { Text("Google Apps Script Web App URL") },
                    placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager.saveWebUrl(context, webUrl)
                        isSyncing = true
                        syncResultMessage = null
                        onSyncNow(context) { success ->
                            isSyncing = false
                            syncResultMessage = if (success) "✔ Successfully synced all data!" else "❌ Sync failed. Check URL / Apps Script."
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Syncing...")
                    } else {
                        Text("Sync All Now")
                    }
                }

                syncResultMessage?.let { msg ->
                    Text(
                        text = msg,
                        color = if (msg.startsWith("✔")) IncomeGreen else ExpenseRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "How to setup (1-minute guide):\n" +
                            "1. Open your Google Sheet > Extensions > Apps Script.\n" +
                            "2. Paste the script snippet provided in instructions.\n" +
                            "3. Click Deploy > New Deployment > Web app.\n" +
                            "4. Set 'Execute as: Me' and 'Who has access: Anyone'.\n" +
                            "5. Copy the Web app URL and paste it above.",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager.saveWebUrl(context, webUrl)
                    onDismiss()
                }
            ) {
                Text("Save & Close")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun customTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color(0xFFF8FAFC),
    focusedBorderColor = Color(0xFF4F46E5),
    unfocusedBorderColor = Color(0xFFCBD5E1),
    focusedTextColor = Color(0xFF0F172A),
    unfocusedTextColor = Color(0xFF0F172A),
    focusedLabelColor = Color(0xFF4F46E5),
    unfocusedLabelColor = Color(0xFF64748B)
)

val customTextFieldShape = RoundedCornerShape(12.dp)

@Composable
fun AddTransactionDialog(
    existingTransactions: List<TransactionEntity>,
    onDismiss: () -> Unit,
    onAdd: (Double, String, String, String, String, TransactionType, String?, Long) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var merchantText by remember { mutableStateOf("") }
    var descriptionText by remember { mutableStateOf("") }
    var accountText by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TransactionType.DEBIT) }
    var isRefunded by remember { mutableStateOf(false) }
    var refundRemarksText by remember { mutableStateOf("") }
    
    // Main category if no splits
    var categoryText by remember { mutableStateOf("Food") }
    var expandedCategory by remember { mutableStateOf(false) }
    var showAllCategories by remember { mutableStateOf(false) }
    var expandedMerchant by remember { mutableStateOf(false) }
    var showAllMerchants by remember { mutableStateOf(false) }

    // Auto-populate category based on definite keywords, then past entries
    LaunchedEffect(descriptionText, merchantText) {
        val cat = deduceCategory(descriptionText, merchantText, existingTransactions)
        if (cat != null) {
            categoryText = cat
        }
    }

    // Split items list
    data class SplitItem(
        val amount: String = "",
        val description: String = "",
        val category: String = categoryText
    )
    val splitItems = remember { mutableStateListOf<SplitItem>() }

    val previousMerchants = remember(existingTransactions) {
        existingTransactions.map { it.merchant }.distinct().filter { it.isNotBlank() }.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }
    val filteredMerchants = remember(previousMerchants, merchantText, showAllMerchants) {
        if (showAllMerchants || merchantText.isBlank()) previousMerchants
        else previousMerchants.filter { it.contains(merchantText, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Manual Transaction", fontWeight = FontWeight.Bold, color = Color(0xFF047857), fontSize = 18.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { type = TransactionType.DEBIT },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == TransactionType.DEBIT) ExpenseRed else Color(0xFF262A3B)
                        )
                    ) {
                        Text("Expense")
                    }
                    Button(
                        onClick = { 
                            type = TransactionType.CREDIT
                            isRefunded = false
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == TransactionType.CREDIT) IncomeGreen else Color(0xFF262A3B)
                        )
                    ) {
                        Text("Income")
                    }
                }

                if (type == TransactionType.DEBIT) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Add Refund?",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = isRefunded,
                            onCheckedChange = { isRefunded = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF0891B2),
                                uncheckedTrackColor = Color(0xFF374151)
                            )
                        )
                    }
                    if (isRefunded) {
                        OutlinedTextField(
                            value = refundRemarksText,
                            onValueChange = { refundRemarksText = it },
                            label = { Text("Refund Remarks / Reason (e.g. EMI Reversal)") },
                            singleLine = true,
                            shape = customTextFieldShape,
                            colors = customTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Total Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = customTextFieldShape,
                    colors = customTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                // Merchant with Dropdown Suggestions
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = merchantText,
                        onValueChange = { 
                            merchantText = it
                            showAllMerchants = false
                            expandedMerchant = it.isNotBlank() && previousMerchants.any { m -> m.contains(it, ignoreCase = true) }
                        },
                        label = { Text("Merchant Name") },
                        trailingIcon = {
                            IconButton(onClick = { 
                                if (expandedMerchant) {
                                    expandedMerchant = false
                                    showAllMerchants = false
                                } else {
                                    showAllMerchants = true
                                    expandedMerchant = true
                                }
                            }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        },
                        singleLine = true,
                        shape = customTextFieldShape,
                        colors = customTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filteredMerchants.isNotEmpty()) {
                        DropdownMenu(
                            expanded = expandedMerchant,
                            onDismissRequest = { 
                                expandedMerchant = false 
                                showAllMerchants = false
                            },
                            properties = PopupProperties(focusable = false),
                            modifier = Modifier.fillMaxWidth(0.8f).heightIn(max = 280.dp)
                        ) {
                            filteredMerchants.forEach { merchant ->
                                DropdownMenuItem(
                                    text = { Text(merchant) },
                                    onClick = {
                                        merchantText = merchant
                                        expandedMerchant = false
                                        showAllMerchants = false
                                    }
                                )
                            }
                        }
                    }
                }

                val previousDescriptions = remember(existingTransactions) {
                    existingTransactions.map { it.description }.distinct().filter { it.isNotBlank() }.sortedWith(String.CASE_INSENSITIVE_ORDER)
                }

                // Main Description with suggestions (Above Category)
                var expandedMainDesc by remember { mutableStateOf(false) }
                var showAllDescriptions by remember { mutableStateOf(false) }
                val filteredMainDesc = remember(previousDescriptions, descriptionText, showAllDescriptions) {
                    if (showAllDescriptions || descriptionText.isBlank()) previousDescriptions
                    else previousDescriptions.filter { it.contains(descriptionText, ignoreCase = true) }.sortedWith(String.CASE_INSENSITIVE_ORDER)
                }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = descriptionText,
                        onValueChange = { 
                            descriptionText = it
                            showAllDescriptions = false
                            expandedMainDesc = it.isNotBlank() && previousDescriptions.any { d -> d.contains(it, ignoreCase = true) }
                        },
                        label = { Text("Description") },
                        trailingIcon = {
                            IconButton(onClick = { 
                                if (expandedMainDesc) {
                                    expandedMainDesc = false
                                    showAllDescriptions = false
                                } else {
                                    showAllDescriptions = true
                                    expandedMainDesc = true
                                }
                            }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        },
                        singleLine = true,
                        shape = customTextFieldShape,
                        colors = customTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filteredMainDesc.isNotEmpty()) {
                        DropdownMenu(
                            expanded = expandedMainDesc,
                            onDismissRequest = { 
                                expandedMainDesc = false 
                                showAllDescriptions = false
                            },
                            properties = PopupProperties(focusable = false),
                            modifier = Modifier.fillMaxWidth(0.8f).heightIn(max = 280.dp)
                        ) {
                            filteredMainDesc.forEach { desc ->
                                DropdownMenuItem(
                                    text = { Text(desc) },
                                    onClick = {
                                        descriptionText = desc
                                        val cat = deduceCategory(desc, merchantText, existingTransactions)
                                        if (cat != null) {
                                            categoryText = cat
                                        }
                                        expandedMainDesc = false
                                        showAllDescriptions = false
                                    }
                                )
                            }
                        }
                    }
                }

                val allCategories = remember { categorySubCategories.keys.sortedWith(String.CASE_INSENSITIVE_ORDER) }
                val filteredCategories = remember(allCategories, categoryText, showAllCategories) {
                    if (showAllCategories || categoryText.isBlank()) allCategories
                    else allCategories.filter { it.contains(categoryText, ignoreCase = true) }
                }

                // Category Always Visible
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = categoryText,
                        onValueChange = { 
                            categoryText = it
                            showAllCategories = false
                            expandedCategory = it.isNotBlank() && allCategories.any { c -> c.contains(it, ignoreCase = true) }
                        },
                        label = { Text("Category") },
                        trailingIcon = {
                            IconButton(onClick = { 
                                if (expandedCategory) {
                                    expandedCategory = false
                                    showAllCategories = false
                                } else {
                                    showAllCategories = true
                                    expandedCategory = true
                                }
                            }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        },
                        singleLine = true,
                        shape = customTextFieldShape,
                        colors = customTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filteredCategories.isNotEmpty()) {
                        DropdownMenu(
                            expanded = expandedCategory,
                            onDismissRequest = { 
                                expandedCategory = false 
                                showAllCategories = false
                            },
                            properties = PopupProperties(focusable = false),
                            modifier = Modifier.fillMaxWidth(0.8f).heightIn(max = 280.dp)
                        ) {
                            filteredCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat) },
                                    onClick = {
                                        categoryText = cat
                                        expandedCategory = false
                                        showAllCategories = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Split / Sub-items Section
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Split into Sub-Items", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF047857))
                        TextButton(onClick = { 
                            splitItems.add(SplitItem("", "")) 
                        }) {
                            Text("+ Add Split", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                val totalAmount = amountText.toDoubleOrNull() ?: 0.0
                val sumSplits = splitItems.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }

                splitItems.forEachIndexed { index, item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Split #${index + 1}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                IconButton(onClick = { splitItems.removeAt(index) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove Split", tint = ExpenseRed)
                                }
                            }
                            OutlinedTextField(
                                value = item.amount,
                                onValueChange = { splitItems[index] = item.copy(amount = it) },
                                label = { Text("Split Amount (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = customTextFieldShape,
                                colors = customTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Description with suggestions
                            var expandedSplitDesc by remember(index) { mutableStateOf(false) }
                            var showAllSplitDesc by remember(index) { mutableStateOf(false) }
                            val filteredSplitDesc = remember(previousDescriptions, item.description, showAllSplitDesc) {
                                if (showAllSplitDesc || item.description.isBlank()) previousDescriptions
                                else previousDescriptions.filter { it.contains(item.description, ignoreCase = true) }.sortedWith(String.CASE_INSENSITIVE_ORDER)
                            }
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = item.description,
                                    onValueChange = { desc ->
                                        showAllSplitDesc = false
                                        expandedSplitDesc = desc.isNotBlank() && previousDescriptions.any { d -> d.contains(desc, ignoreCase = true) }
                                        val inferredCat = deduceCategory(desc, "", existingTransactions) ?: item.category
                                        splitItems[index] = item.copy(description = desc, category = inferredCat)
                                    },
                                    label = { Text("Description") },
                                    trailingIcon = {
                                        IconButton(onClick = { 
                                            if (expandedSplitDesc) {
                                                expandedSplitDesc = false
                                                showAllSplitDesc = false
                                            } else {
                                                showAllSplitDesc = true
                                                expandedSplitDesc = true
                                            }
                                        }) {
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                        }
                                    },
                                    singleLine = true,
                                    shape = customTextFieldShape,
                                    colors = customTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (filteredSplitDesc.isNotEmpty()) {
                                    DropdownMenu(
                                        expanded = expandedSplitDesc,
                                        onDismissRequest = { 
                                            expandedSplitDesc = false 
                                            showAllSplitDesc = false
                                        },
                                        properties = PopupProperties(focusable = false),
                                        modifier = Modifier.fillMaxWidth(0.8f).heightIn(max = 280.dp)
                                    ) {
                                        filteredSplitDesc.forEach { desc ->
                                            DropdownMenuItem(
                                                text = { Text(desc) },
                                                onClick = {
                                                    val inferredCat = deduceCategory(desc, "", existingTransactions) ?: item.category
                                                    splitItems[index] = item.copy(description = desc, category = inferredCat)
                                                    expandedSplitDesc = false
                                                    showAllSplitDesc = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Category with dropdown
                            var expandedSplitCat by remember(index) { mutableStateOf(false) }
                            var showAllSplitCat by remember(index) { mutableStateOf(false) }
                            val filteredSplitCat = remember(allCategories, item.category, showAllSplitCat) {
                                if (showAllSplitCat || item.category.isBlank()) allCategories
                                else allCategories.filter { it.contains(item.category, ignoreCase = true) }
                            }
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = item.category,
                                    onValueChange = { 
                                        showAllSplitCat = false
                                        expandedSplitCat = it.isNotBlank() && allCategories.any { c -> c.contains(it, ignoreCase = true) }
                                        splitItems[index] = item.copy(category = it) 
                                    },
                                    label = { Text("Category") },
                                    trailingIcon = {
                                        IconButton(onClick = { 
                                            if (expandedSplitCat) {
                                                expandedSplitCat = false
                                                showAllSplitCat = false
                                            } else {
                                                showAllSplitCat = true
                                                expandedSplitCat = true
                                            }
                                        }) {
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                        }
                                    },
                                    singleLine = true,
                                    shape = customTextFieldShape,
                                    colors = customTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (filteredSplitCat.isNotEmpty()) {
                                    DropdownMenu(
                                        expanded = expandedSplitCat,
                                        onDismissRequest = { 
                                            expandedSplitCat = false 
                                            showAllSplitCat = false
                                        },
                                        properties = PopupProperties(focusable = false),
                                        modifier = Modifier.fillMaxWidth(0.8f).heightIn(max = 280.dp)
                                    ) {
                                        filteredSplitCat.forEach { cat ->
                                            DropdownMenuItem(
                                                text = { Text(cat) },
                                                onClick = {
                                                    splitItems[index] = item.copy(category = cat)
                                                    expandedSplitCat = false
                                                    showAllSplitCat = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (splitItems.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { splitItems.add(SplitItem("", "")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ Add Split")
                    }

                    val diff = totalAmount - sumSplits
                    val isValid = kotlin.math.abs(diff) <= 0.90
                    val statusText = if (isValid) "✓ Splits match total amount" else "⚠️ Difference: ₹${String.format(Locale.getDefault(), "%.2f", diff)} (Allowed: up to ₹0.90)"
                    Text(
                        text = statusText,
                        color = if (isValid) IncomeGreen else ExpenseRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = accountText,
                    onValueChange = { accountText = it },
                    label = { Text("Last 4 Digits") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = customTextFieldShape,
                    colors = customTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        shape = RoundedCornerShape(24.dp),
        confirmButton = {
            Button(
                onClick = {
                    val merchant = merchantText.trim()
                    val description = descriptionText.trim()
                    val account = accountText.takeIf { it.isNotBlank() }
                    val finalType = if (type == TransactionType.DEBIT && isRefunded) TransactionType.REFUND else type
                    val descToSave = if (isRefunded) refundRemarksText.trim().ifBlank { description.ifBlank { "Refund / Reversal" } } else description
                    
                    if (splitItems.isNotEmpty()) {
                        val totalAmount = amountText.toDoubleOrNull() ?: 0.0
                        val sumSplits = splitItems.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }
                        if (kotlin.math.abs(totalAmount - sumSplits) > 0.90) {
                            return@Button
                        }
                        // Add each split item as a transaction
                        splitItems.forEach { split ->
                            val splitAmount = split.amount.toDoubleOrNull() ?: 0.0
                            if (splitAmount > 0.0) {
                                onAdd(
                                    splitAmount,
                                    merchant,
                                    split.category.trim().ifBlank { categoryText.trim() },
                                    "General",
                                    split.description.trim().ifBlank { descToSave },
                                    finalType,
                                    account,
                                    System.currentTimeMillis()
                                )
                            }
                        }
                        onDismiss()
                    } else {
                        val amount = amountText.toDoubleOrNull() ?: 0.0
                        if (amount > 0.0) {
                            onAdd(
                                amount,
                                merchant,
                                categoryText.trim(),
                                "General",
                                descToSave,
                                finalType,
                                account,
                                System.currentTimeMillis()
                            )
                            onDismiss()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRefunded) Color(0xFF0891B2) else when (type) {
                        TransactionType.DEBIT -> ExpenseRed
                        TransactionType.CREDIT -> IncomeGreen
                        TransactionType.REFUND -> Color(0xFF0891B2)
                    }
                )
            ) {
                Text(if (isRefunded) "Add Refund" else if (type == TransactionType.CREDIT) "Add Income" else "Add Expense")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}



@Composable
fun TransactionItem(
    transaction: TransactionEntity,
    currencyFormat: NumberFormat,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd-MMM HH:mm", Locale.getDefault()) }
    val isDebit = transaction.type == TransactionType.DEBIT
    val isRefund = transaction.type == TransactionType.REFUND

    Card(
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFEDFBF7)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCBD5E1)),
        modifier = Modifier
            .clickable(onClick = onClick)
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Top row: Action buttons (Edit & Delete) on the right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onEdit, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.Gray, modifier = Modifier.size(14.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ExpenseRed, modifier = Modifier.size(14.dp))
                }
            }

            // Middle row: Title (left) & Amount (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isRefund) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(Color(0xFFE0F2FE), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Replay,
                                contentDescription = "Refund",
                                tint = Color(0xFF0891B2),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    val title = if (transaction.description.isNotBlank()) transaction.description else transaction.merchant
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E3A8A), // Dark Blue for Description
                        fontSize = 15.sp,
                        maxLines = 1
                    )
                }
                Text(
                    text = when {
                        isDebit -> currencyFormat.format(transaction.amount).replace("₹", "").trim()
                        isRefund -> "+ ${currencyFormat.format(transaction.amount)}"
                        else -> "+" + currencyFormat.format(transaction.amount).replace("₹", "").trim()
                    },
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isDebit -> Color(0xFF0F172A)
                        isRefund -> Color(0xFF0891B2)
                        else -> IncomeGreen
                    },
                    fontSize = 15.sp
                )
            }

            // Bottom row: Category (left) & Date/Time (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = transaction.category,
                        color = Color(0xFF047857), // Dark Green for Category
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (isRefund) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFE0F2FE),
                            contentColor = Color(0xFF0891B2)
                        ) {
                            Text(
                                text = "↩ Refund",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = dateFormat.format(Date(transaction.timestamp)),
                    color = Color(0xFF64748B),
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun EditTransactionDialog(
    transaction: TransactionEntity,
    existingTransactions: List<TransactionEntity>,
    onDismiss: () -> Unit,
    onDelete: (Long) -> Unit,
    onAdd: (Double, String, String, String, String, TransactionType, String?, Long) -> Unit,
    onSave: (Double, String, String, String, String, TransactionType, String?, Long) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var amountText by remember { mutableStateOf(transaction.amount.toString()) }
    var merchantText by remember { mutableStateOf(transaction.merchant) }
    var descriptionText by remember { 
        mutableStateOf(
            if (transaction.description.equals(transaction.merchant, ignoreCase = true)) "" 
            else transaction.description
        ) 
    }
    var categoryText by remember { mutableStateOf(transaction.category) }
    var accountText by remember { mutableStateOf(transaction.accountOrCard ?: "") }
    var type by remember { mutableStateOf(if (transaction.type == TransactionType.REFUND) TransactionType.DEBIT else transaction.type) }
    var isRefunded by remember { mutableStateOf(transaction.type == TransactionType.REFUND) }
    var refundRemarksText by remember { mutableStateOf(if (transaction.type == TransactionType.REFUND) transaction.description else "") }
    val dateTimeFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    var dateText by remember { mutableStateOf(dateTimeFormat.format(Date(transaction.timestamp))) }
    var expandedCategory by remember { mutableStateOf(false) }
    var showAllCategories by remember { mutableStateOf(false) }
    var expandedMerchant by remember { mutableStateOf(false) }
    var showAllMerchants by remember { mutableStateOf(false) }

    var isInitialLaunch by remember { mutableStateOf(true) }

    // Auto-populate category based on definite keywords, then past entries
    LaunchedEffect(descriptionText, merchantText) {
        if (isInitialLaunch) {
            isInitialLaunch = false
            return@LaunchedEffect
        }
        val cat = deduceCategory(descriptionText, merchantText, existingTransactions)
        if (cat != null) {
            categoryText = cat
        }
    }

    val previousMerchants = remember(existingTransactions) {
        existingTransactions.map { it.merchant }.distinct().filter { it.isNotBlank() }.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }
    val filteredMerchants = remember(previousMerchants, merchantText, showAllMerchants) {
        if (showAllMerchants || merchantText.isBlank()) previousMerchants
        else previousMerchants.filter { it.contains(merchantText, ignoreCase = true) }
    }

    data class SplitItem(
        val amount: String = "",
        val description: String = "",
        val category: String = categoryText
    )
    val splitItems = remember { mutableStateListOf<SplitItem>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Transaction", fontWeight = FontWeight.Bold, color = Color(0xFF047857), fontSize = 18.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { type = TransactionType.DEBIT },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == TransactionType.DEBIT) ExpenseRed else Color(0xFF262A3B)
                        )
                    ) {
                        Text("Expense")
                    }
                    Button(
                        onClick = { 
                            type = TransactionType.CREDIT
                            isRefunded = false
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == TransactionType.CREDIT) IncomeGreen else Color(0xFF262A3B)
                        )
                    ) {
                        Text("Income")
                    }
                }

                if (type == TransactionType.DEBIT) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Add Refund?",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = isRefunded,
                            onCheckedChange = { isRefunded = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF0891B2),
                                uncheckedTrackColor = Color(0xFF374151)
                            )
                        )
                    }
                    if (isRefunded) {
                        OutlinedTextField(
                            value = refundRemarksText,
                            onValueChange = { refundRemarksText = it },
                            label = { Text("Refund Remarks / Reason (e.g. EMI Reversal)") },
                            singleLine = true,
                            shape = customTextFieldShape,
                            colors = customTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = customTextFieldShape,
                    colors = customTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                // Merchant with Dropdown Suggestions
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = merchantText,
                        onValueChange = { 
                            merchantText = it
                            showAllMerchants = false
                            expandedMerchant = it.isNotBlank() && previousMerchants.any { m -> m.contains(it, ignoreCase = true) }
                        },
                        label = { Text("Merchant Name") },
                        trailingIcon = {
                            IconButton(onClick = { 
                                if (expandedMerchant) {
                                    expandedMerchant = false
                                    showAllMerchants = false
                                } else {
                                    showAllMerchants = true
                                    expandedMerchant = true
                                }
                            }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        },
                        singleLine = true,
                        shape = customTextFieldShape,
                        colors = customTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filteredMerchants.isNotEmpty()) {
                        DropdownMenu(
                            expanded = expandedMerchant,
                            onDismissRequest = { 
                                expandedMerchant = false 
                                showAllMerchants = false
                            },
                            properties = PopupProperties(focusable = false),
                            modifier = Modifier.fillMaxWidth(0.8f).heightIn(max = 280.dp)
                        ) {
                            filteredMerchants.forEach { merchant ->
                                DropdownMenuItem(
                                    text = { Text(merchant) },
                                    onClick = {
                                        merchantText = merchant
                                        expandedMerchant = false
                                        showAllMerchants = false
                                    }
                                )
                            }
                        }
                    }
                }

                // If no split items, show main Category & Sub-Category
                val previousDescriptions = remember(existingTransactions) {
                    existingTransactions.map { it.description }.distinct().filter { it.isNotBlank() }.sortedWith(String.CASE_INSENSITIVE_ORDER)
                }

                // Main Description with suggestions (Above Category)
                var expandedMainDesc by remember { mutableStateOf(false) }
                var showAllDescriptions by remember { mutableStateOf(false) }
                val filteredMainDesc = remember(previousDescriptions, descriptionText, showAllDescriptions) {
                    if (showAllDescriptions || descriptionText.isBlank()) previousDescriptions
                    else previousDescriptions.filter { it.contains(descriptionText, ignoreCase = true) }.sortedWith(String.CASE_INSENSITIVE_ORDER)
                }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = descriptionText,
                        onValueChange = { 
                            descriptionText = it
                            showAllDescriptions = false
                            expandedMainDesc = it.isNotBlank() && previousDescriptions.any { d -> d.contains(it, ignoreCase = true) }
                        },
                        label = { Text("Description") },
                        trailingIcon = {
                            IconButton(onClick = { 
                                if (expandedMainDesc) {
                                    expandedMainDesc = false
                                    showAllDescriptions = false
                                } else {
                                    showAllDescriptions = true
                                    expandedMainDesc = true
                                }
                            }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        },
                        singleLine = true,
                        shape = customTextFieldShape,
                        colors = customTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filteredMainDesc.isNotEmpty()) {
                        DropdownMenu(
                            expanded = expandedMainDesc,
                            onDismissRequest = { 
                                expandedMainDesc = false 
                                showAllDescriptions = false
                            },
                            properties = PopupProperties(focusable = false),
                            modifier = Modifier.fillMaxWidth(0.8f).heightIn(max = 280.dp)
                        ) {
                            filteredMainDesc.forEach { desc ->
                                DropdownMenuItem(
                                    text = { Text(desc) },
                                    onClick = {
                                        descriptionText = desc
                                        val cat = deduceCategory(desc, merchantText, existingTransactions)
                                        if (cat != null) {
                                            categoryText = cat
                                        }
                                        expandedMainDesc = false
                                        showAllDescriptions = false
                                    }
                                )
                            }
                        }
                    }
                }

                // If no split items, show main Category
                if (splitItems.isEmpty()) {
                    val allCategories = remember { categorySubCategories.keys.sortedWith(String.CASE_INSENSITIVE_ORDER) }
                    val filteredCategories = remember(allCategories, categoryText, showAllCategories) {
                        if (showAllCategories || categoryText.isBlank()) allCategories
                        else allCategories.filter { it.contains(categoryText, ignoreCase = true) }
                    }

                    // Category Editable TextField with Suggestions Dropdown
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = categoryText,
                            onValueChange = { 
                                categoryText = it
                                showAllCategories = false
                                expandedCategory = it.isNotBlank() && allCategories.any { c -> c.contains(it, ignoreCase = true) }
                            },
                            label = { Text("Category") },
                            trailingIcon = {
                                IconButton(onClick = { 
                                    if (expandedCategory) {
                                        expandedCategory = false
                                        showAllCategories = false
                                    } else {
                                        showAllCategories = true
                                        expandedCategory = true
                                    }
                                }) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                            },
                            singleLine = true,
                            shape = customTextFieldShape,
                            colors = customTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (filteredCategories.isNotEmpty()) {
                            DropdownMenu(
                                expanded = expandedCategory,
                                onDismissRequest = { 
                                    expandedCategory = false 
                                    showAllCategories = false
                                },
                                properties = PopupProperties(focusable = false),
                                modifier = Modifier.fillMaxWidth(0.8f).heightIn(max = 280.dp)
                            ) {
                                filteredCategories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat) },
                                        onClick = {
                                            categoryText = cat
                                            expandedCategory = false
                                            showAllCategories = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Split / Sub-items Section
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Split into Sub-Items", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF047857))
                        TextButton(onClick = { 
                            splitItems.add(SplitItem("", "")) 
                        }) {
                            Text("+ Add Split", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                val totalAmount = amountText.toDoubleOrNull() ?: transaction.amount
                val sumSplits = splitItems.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }

                splitItems.forEachIndexed { index, item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Split #${index + 1}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                IconButton(onClick = { splitItems.removeAt(index) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove Split", tint = ExpenseRed)
                                }
                            }
                            OutlinedTextField(
                                value = item.amount,
                                onValueChange = { splitItems[index] = item.copy(amount = it) },
                                label = { Text("Split Amount (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = customTextFieldShape,
                                colors = customTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Description with suggestions
                            var expandedSplitDesc by remember(index) { mutableStateOf(false) }
                            var showAllSplitDesc by remember(index) { mutableStateOf(false) }
                            val filteredSplitDesc = remember(previousDescriptions, item.description, showAllSplitDesc) {
                                if (showAllSplitDesc || item.description.isBlank()) previousDescriptions
                                else previousDescriptions.filter { it.contains(item.description, ignoreCase = true) }.sortedWith(String.CASE_INSENSITIVE_ORDER)
                            }
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = item.description,
                                    onValueChange = { desc ->
                                        showAllSplitDesc = false
                                        expandedSplitDesc = desc.isNotBlank() && previousDescriptions.any { d -> d.contains(desc, ignoreCase = true) }
                                        val inferredCat = deduceCategory(desc, "", existingTransactions) ?: item.category
                                        splitItems[index] = item.copy(description = desc, category = inferredCat)
                                    },
                                    label = { Text("Description") },
                                    trailingIcon = {
                                        IconButton(onClick = { 
                                            if (expandedSplitDesc) {
                                                expandedSplitDesc = false
                                                showAllSplitDesc = false
                                            } else {
                                                showAllSplitDesc = true
                                                expandedSplitDesc = true
                                            }
                                        }) {
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                        }
                                    },
                                    singleLine = true,
                                    shape = customTextFieldShape,
                                    colors = customTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (filteredSplitDesc.isNotEmpty()) {
                                    DropdownMenu(
                                        expanded = expandedSplitDesc,
                                        onDismissRequest = { 
                                            expandedSplitDesc = false 
                                            showAllSplitDesc = false
                                        },
                                        properties = PopupProperties(focusable = false),
                                        modifier = Modifier.fillMaxWidth(0.8f).heightIn(max = 280.dp)
                                    ) {
                                        filteredSplitDesc.forEach { desc ->
                                            DropdownMenuItem(
                                                text = { Text(desc) },
                                                onClick = {
                                                    val inferredCat = deduceCategory(desc, "", existingTransactions) ?: item.category
                                                    splitItems[index] = item.copy(description = desc, category = inferredCat)
                                                    expandedSplitDesc = false
                                                    showAllSplitDesc = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Split Category with dropdown
                            var expandedSplitCat by remember(index) { mutableStateOf(false) }
                            var showAllSplitCat by remember(index) { mutableStateOf(false) }
                            val allCategories = remember { categorySubCategories.keys.sortedWith(String.CASE_INSENSITIVE_ORDER) }
                            val filteredSplitCat = remember(allCategories, item.category, showAllSplitCat) {
                                if (showAllSplitCat || item.category.isBlank()) allCategories
                                else allCategories.filter { it.contains(item.category, ignoreCase = true) }
                            }
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = item.category,
                                    onValueChange = { 
                                        showAllSplitCat = false
                                        expandedSplitCat = it.isNotBlank() && allCategories.any { c -> c.contains(it, ignoreCase = true) }
                                        splitItems[index] = item.copy(category = it) 
                                    },
                                    label = { Text("Category") },
                                    trailingIcon = {
                                        IconButton(onClick = { 
                                            if (expandedSplitCat) {
                                                expandedSplitCat = false
                                                showAllSplitCat = false
                                            } else {
                                                showAllSplitCat = true
                                                expandedSplitCat = true
                                            }
                                        }) {
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                        }
                                    },
                                    singleLine = true,
                                    shape = customTextFieldShape,
                                    colors = customTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (filteredSplitCat.isNotEmpty()) {
                                    DropdownMenu(
                                        expanded = expandedSplitCat,
                                        onDismissRequest = { 
                                            expandedSplitCat = false 
                                            showAllSplitCat = false
                                        },
                                        properties = PopupProperties(focusable = false),
                                        modifier = Modifier.fillMaxWidth(0.8f).heightIn(max = 280.dp)
                                    ) {
                                        filteredSplitCat.forEach { cat ->
                                            DropdownMenuItem(
                                                text = { Text(cat) },
                                                onClick = {
                                                    splitItems[index] = item.copy(category = cat)
                                                    expandedSplitCat = false
                                                    showAllSplitCat = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (splitItems.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { splitItems.add(SplitItem("", "", "Food")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ Add Split")
                    }

                    val diff = totalAmount - sumSplits
                    val isValid = kotlin.math.abs(diff) <= 0.90
                    val statusText = if (isValid) "✓ Splits match total amount" else "⚠️ Difference: ₹${String.format(Locale.getDefault(), "%.2f", diff)} (Allowed: up to ₹0.90)"
                    Text(
                        text = statusText,
                        color = if (isValid) IncomeGreen else ExpenseRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = accountText,
                    onValueChange = { accountText = it },
                    label = { Text("Last 4 Digits") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = customTextFieldShape,
                    colors = customTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Date & Time (dd/mm/yyyy hh:mm)") },
                    trailingIcon = {
                        IconButton(onClick = {
                            val cal = Calendar.getInstance().apply {
                                time = try { dateTimeFormat.parse(dateText.trim()) ?: Date() } catch (_: Exception) { Date() }
                            }
                            android.app.DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    android.app.TimePickerDialog(
                                        context,
                                        { _, hourOfDay, minute ->
                                            val selectedCal = Calendar.getInstance().apply {
                                                set(year, month, dayOfMonth, hourOfDay, minute)
                                            }
                                            dateText = dateTimeFormat.format(selectedCal.time)
                                        },
                                        cal.get(Calendar.HOUR_OF_DAY),
                                        cal.get(Calendar.MINUTE),
                                        true
                                    ).show()
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }) {
                            Icon(Icons.Default.DateRange, contentDescription = "Pick Date & Time", tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    singleLine = true,
                    shape = customTextFieldShape,
                    colors = customTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        shape = RoundedCornerShape(24.dp),
        confirmButton = {
            Button(
                onClick = {
                    val merchant = merchantText.trim()
                    val description = descriptionText.trim()
                    val account = accountText.takeIf { it.isNotBlank() }
                    val finalType = if (type == TransactionType.DEBIT && isRefunded) TransactionType.REFUND else type
                    val descToSave = if (isRefunded) refundRemarksText.trim().ifBlank { description.ifBlank { "Refund / Reversal" } } else description
                    val parsedTimestamp = try {
                        dateTimeFormat.parse(dateText.trim())?.time ?: transaction.timestamp
                    } catch (_: Exception) {
                        transaction.timestamp
                    }
                    
                    if (splitItems.isNotEmpty()) {
                        val totalAmount = amountText.toDoubleOrNull() ?: transaction.amount
                        val sumSplits = splitItems.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }
                        if (kotlin.math.abs(totalAmount - sumSplits) > 0.90) {
                            return@Button
                        }
                        onDelete(transaction.id)
                        splitItems.forEach { split ->
                            val splitAmount = split.amount.toDoubleOrNull() ?: 0.0
                            if (splitAmount > 0.0) {
                                onAdd(
                                    splitAmount,
                                    merchant,
                                    split.category.trim().ifBlank { categoryText.trim() },
                                    "General",
                                    split.description.trim().ifBlank { descToSave },
                                    finalType,
                                    account,
                                    parsedTimestamp
                                )
                            }
                        }
                        onDismiss()
                    } else {
                        val amount = amountText.toDoubleOrNull() ?: transaction.amount
                        if (amount > 0.0) {
                            onSave(
                                amount,
                                merchant,
                                categoryText.trim(),
                                "General",
                                descToSave,
                                finalType,
                                account,
                                parsedTimestamp
                            )
                            onDismiss()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRefunded) Color(0xFF0891B2) else when (type) {
                        TransactionType.DEBIT -> ExpenseRed
                        TransactionType.CREDIT -> IncomeGreen
                        TransactionType.REFUND -> Color(0xFF0891B2)
                    }
                )
            ) {
                Text(if (isRefunded) "Save Refund" else if (type == TransactionType.CREDIT) "Save Income" else "Save Expense")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun CategoryDrillDownDialog(
    categoryName: String,
    transactions: List<TransactionEntity>,
    currencyFormat: NumberFormat,
    onDismiss: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit
) {
    val categoryTransactions = transactions.filter { it.category.equals(categoryName, ignoreCase = true) && it.type == TransactionType.DEBIT }
    val total = categoryTransactions.sumOf { it.amount }
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Column {
                Text(categoryName, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF0F172A))
                Text("Total: ${currencyFormat.format(total)}", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            if (categoryTransactions.isEmpty()) {
                Text("No transactions found in this category.", color = Color(0xFF64748B))
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categoryTransactions, key = { it.id }) { tx ->
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onTransactionClick(tx) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (tx.description.isNotBlank()) tx.description else tx.merchant,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDB2777),
                                        fontSize = 14.sp,
                                        maxLines = 1
                                    )
                                    if (tx.description.isNotBlank() && tx.merchant.isNotBlank()) {
                                        Text(text = "Merchant: ${tx.merchant}", fontSize = 11.sp, color = Color(0xFF64748B))
                                    }
                                    Text(text = dateFormat.format(Date(tx.timestamp)), fontSize = 10.sp, color = Color(0xFF64748B))
                                }
                                Text(
                                    text = currencyFormat.format(tx.amount),
                                    fontWeight = FontWeight.Bold,
                                    color = ExpenseRed,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close")
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun PermissionCard(
    hasSms: Boolean,
    hasNotificationAccess: Boolean,
    onRequestSms: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1B4B))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Setup Auto-Ingestion Permissions",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "To auto-capture debit/credit alerts, enable SMS parsing and Notification access.",
                color = Color(0xFFC7D2FE),
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!hasSms) {
                    Button(
                        onClick = onRequestSms,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
                    ) {
                        Text("Grant SMS")
                    }
                }
                if (!hasNotificationAccess) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFA5B4FC))
                    ) {
                        Text("Enable Notifications")
                    }
                }
            }
        }
    }
}



@Composable
fun ProfileDialog(
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var userEmail by remember { mutableStateOf(com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager.getSavedEmail(context)) }
    var userName by remember { mutableStateOf(com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager.getSavedName(context)) }

    val accountManager = android.accounts.AccountManager.get(context)
    val googleAccounts = remember {
        try {
            accountManager.getAccountsByType("com.google")
        } catch (_: Exception) {
            emptyArray()
        }
    }

    var showAccountPicker by remember { mutableStateOf(false) }
    var manualEmailInput by remember { mutableStateOf("") }
    var showManualInput by remember { mutableStateOf(false) }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val coroutineScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)
            coroutineScope.launch {
                val dao = AppDatabase.getDatabase(context).transactionDao()
                val count = DatabaseBackupManager.importTransactions(context, uri, dao)
                if (count >= 0) {
                    Toast.makeText(context, "Successfully restored $count transactions!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Failed to restore backup.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Profile & Data Backup", fontWeight = FontWeight.Bold, color = Color(0xFF047857)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                }

                if (userEmail.isBlank()) {
                    Text(
                        text = "Sign in with your Google account to sync and manage your profile.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )

                    if (showManualInput) {
                        OutlinedTextField(
                            value = manualEmailInput,
                            onValueChange = { manualEmailInput = it },
                            label = { Text("Enter Gmail Address") },
                            singleLine = true,
                            shape = customTextFieldShape,
                            colors = customTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (manualEmailInput.isNotBlank()) {
                                    userEmail = manualEmailInput.trim()
                                    userName = userEmail.substringBefore("@")
                                        .replaceFirstChar { it.uppercase() }
                                    com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager.saveAccount(context, userName, userEmail)
                                    Toast.makeText(context, "Signed in as $userEmail", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Confirm Sign-In")
                        }
                    } else {
                        Button(
                            onClick = {
                                if (googleAccounts.isNotEmpty()) {
                                    showAccountPicker = true
                                } else {
                                    showManualInput = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Sign in with Google")
                        }
                    }

                    if (showAccountPicker && googleAccounts.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Select Google Account:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                        googleAccounts.forEach { acc ->
                            OutlinedButton(
                                onClick = {
                                    userEmail = acc.name
                                    userName = acc.name.substringBefore("@").replaceFirstChar { it.uppercase() }
                                    com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager.saveAccount(context, userName, userEmail)
                                    Toast.makeText(context, "Signed in as $userEmail", Toast.LENGTH_SHORT).show()
                                    showAccountPicker = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(acc.name, fontSize = 13.sp)
                            }
                        }
                    }
                } else {
                    Text(
                        text = userName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = userEmail,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            userName = ""
                            userEmail = ""
                            com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager.clearAccount(context)
                            Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed)
                    ) {
                        Text("Sign Out")
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Local Database Backup & Restore",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Back up your transactions to Google Drive / file or restore from a previous backup when switching phones.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        val dao = AppDatabase.getDatabase(context).transactionDao()
                        val coroutineScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)
                        coroutineScope.launch {
                            val success = DatabaseBackupManager.exportTransactions(context, dao)
                            if (success) {
                                Toast.makeText(context, "Backup file created and share sheet opened.", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Failed to export backup.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share / Cloud Backup")
                }

                Button(
                    onClick = {
                        val dao = AppDatabase.getDatabase(context).transactionDao()
                        val coroutineScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)
                        coroutineScope.launch {
                            DatabaseBackupManager.exportTransactionsLocally(context, dao)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Local Backup (Downloads)")
                }

                OutlinedButton(
                    onClick = {
                        restoreLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF4F46E5))
                ) {
                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Restore from Backup")
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close")
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun TransactionDetailsDialog(
    transaction: TransactionEntity,
    currencyFormat: NumberFormat,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val isDebit = transaction.type == TransactionType.DEBIT
    val isRefund = transaction.type == TransactionType.REFUND
    val typeLabel = when {
        isDebit -> "Expense"
        isRefund -> "Refund"
        else -> "Income"
    }
    val typeColor = when {
        isDebit -> ExpenseRed
        isRefund -> Color(0xFF0891B2)
        else -> IncomeGreen
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Transaction Details", fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ExpenseRed)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = typeLabel,
                        fontWeight = FontWeight.Bold,
                        color = typeColor,
                        fontSize = 16.sp
                    )
                    Text(
                        text = (if (isRefund) "+ " else "") + currencyFormat.format(transaction.amount),
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = typeColor
                    )
                }

                HorizontalDivider()

                DetailRow("Merchant", transaction.merchant, isPink = transaction.description.isBlank())
                if (transaction.description.isNotBlank()) {
                    DetailRow("Description", transaction.description, isPink = true)
                }
                DetailRow("Category", transaction.category)
                DetailRow("Date & Time", dateFormat.format(Date(transaction.timestamp)))
                transaction.accountOrCard?.let { DetailRow("Account / Card", it) }
                DetailRow("Source", transaction.source.name)
                if (transaction.rawText.isNotBlank()) {
                    DetailRow("Raw Text / Alert", transaction.rawText)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close")
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun CustomDateRangeDialog(
    onDismiss: () -> Unit,
    onConfirm: (Long, Long) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var startDateText by remember { mutableStateOf("") }
    var endDateText by remember { mutableStateOf("") }
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Date Range", fontWeight = FontWeight.Bold, color = Color(0xFF047857)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Select or type start and end dates (dd/mm/yyyy):", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = startDateText,
                    onValueChange = { startDateText = it },
                    label = { Text("Start Date (e.g. 01/10/2026)") },
                    trailingIcon = {
                        IconButton(onClick = {
                            val cal = Calendar.getInstance().apply {
                                time = try { dateFormat.parse(startDateText.trim()) ?: Date() } catch (_: Exception) { Date() }
                            }
                            android.app.DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    val selectedCal = Calendar.getInstance().apply { set(year, month, dayOfMonth) }
                                    startDateText = dateFormat.format(selectedCal.time)
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }) {
                            Icon(Icons.Default.DateRange, contentDescription = "Pick Start Date", tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    singleLine = true,
                    shape = customTextFieldShape,
                    colors = customTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endDateText,
                    onValueChange = { endDateText = it },
                    label = { Text("End Date (e.g. 31/10/2026)") },
                    trailingIcon = {
                        IconButton(onClick = {
                            val cal = Calendar.getInstance().apply {
                                time = try { dateFormat.parse(endDateText.trim()) ?: Date() } catch (_: Exception) { Date() }
                            }
                            android.app.DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    val selectedCal = Calendar.getInstance().apply { set(year, month, dayOfMonth) }
                                    endDateText = dateFormat.format(selectedCal.time)
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }) {
                            Icon(Icons.Default.DateRange, contentDescription = "Pick End Date", tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    singleLine = true,
                    shape = customTextFieldShape,
                    colors = customTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    try {
                        val startCal = Calendar.getInstance().apply {
                            time = dateFormat.parse(startDateText.trim()) ?: Date()
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        val endCal = Calendar.getInstance().apply {
                            time = dateFormat.parse(endDateText.trim()) ?: Date()
                            set(Calendar.HOUR_OF_DAY, 23)
                            set(Calendar.MINUTE, 59)
                            set(Calendar.SECOND, 59)
                            set(Calendar.MILLISECOND, 999)
                        }
                        onConfirm(startCal.timeInMillis, endCal.timeInMillis)
                        onDismiss()
                    } catch (_: Exception) {
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
            ) {
                Text("Apply Filter")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun CategoryPieChartCard(
    modifier: Modifier = Modifier,
    categorySpendList: List<com.expensetracker.autofetch.data.local.CategorySpend>,
    totalSpent: Double,
    currencyFormat: NumberFormat,
    onClick: () -> Unit
) {
    val chartColors = listOf(
        Color(0xFF4F46E5), // Indigo
        Color(0xFF0EA5E9), // Cyan
        Color(0xFF10B981), // Green
        Color(0xFFF59E0B), // Amber
        Color(0xFFEF4444), // Red
        Color(0xFF8B5CF6), // Purple
        Color(0xFFEC4899), // Pink
        Color(0xFF14B8A6)  // Teal
    )

    val total = totalSpent.coerceAtLeast(1.0)

    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Category Spends", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
                Icon(Icons.Default.PieChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
            }

            if (categorySpendList.isNotEmpty()) {
                Box(
                    modifier = Modifier.size(70.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                        var startAngle = -90f
                        categorySpendList.forEachIndexed { index, cat ->
                            val sweepAngle = (cat.totalAmount / total).toFloat() * 360f
                            val color = chartColors[index % chartColors.size]
                            drawArc(
                                color = color,
                                startAngle = startAngle,
                                sweepAngle = sweepAngle,
                                useCenter = false,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = 12.dp.toPx(),
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                                )
                            )
                            startAngle += sweepAngle
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Total", fontSize = 8.sp, color = Color.Gray)
                        Text(
                            text = currencyFormat.format(totalSpent).replace(".00", ""),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            maxLines = 1
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    categorySpendList.take(2).forEachIndexed { index, cat ->
                        val color = chartColors[index % chartColors.size]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
                                Text(cat.category, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                            }
                            Text(currencyFormat.format(cat.totalAmount), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (categorySpendList.size > 2) {
                        Text("+ ${categorySpendList.size - 2} more (Tap to view)", fontSize = 8.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            } else {
                Box(modifier = Modifier.size(70.dp), contentAlignment = Alignment.Center) {
                    Text("No spend data", fontSize = 10.sp, color = Color.Gray)
                }
            }
        }
    }
}

@Composable
fun DetailRow(label: String, value: String, isPink: Boolean = false) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, fontSize = 11.sp, color = Color(0xFF64748B), fontWeight = FontWeight.SemiBold)
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = if (isPink) FontWeight.Bold else FontWeight.Normal,
            color = if (isPink) Color(0xFFDB2777) else Color(0xFF0F172A)
        )
    }
}

@Composable
fun SmsConsentDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("SMS Permission Consent", fontWeight = FontWeight.Bold, color = Color(0xFF047857)) },
        text = {
            Text(
                "Handy Book requests access to read incoming SMS messages strictly to auto-detect bank and UPI debit alerts for your expenses.\n\nYour financial data remains 100% offline, private, and secure on your device. We never upload your personal messages to any external servers.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
            ) {
                Text("I Agree & Continue")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun RestrictedSettingsDialog(
    context: android.content.Context,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enable Notifications", fontWeight = FontWeight.Bold, color = Color(0xFF047857)) },
        text = {
            Text(
                "Android 13+ restricts notification access for sideloaded apps (\"Restricted setting\").\n\nTo enable:\n1. Tap 'Open App Info' below.\n2. Tap the **3 dots** (top-right corner).\n3. Select **'Allow restricted settings'**.\n4. Return here and tap Enable Notifications again.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val intent = android.content.Intent(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:${context.packageName}")
                    )
                    context.startActivity(intent)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
            ) {
                Text("Open App Info")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}
