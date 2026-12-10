package com.expensetracker.autofetch.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.expensetracker.autofetch.data.local.AppPreferences
import com.expensetracker.autofetch.data.local.ExportedPdfResult
import com.expensetracker.autofetch.data.local.KhataBillAttachmentHelper
import com.expensetracker.autofetch.data.local.KhatabookPdfExporter
import com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager
import com.expensetracker.autofetch.model.KhataCustomerEntity
import com.expensetracker.autofetch.model.KhataEntryEntity
import com.expensetracker.autofetch.model.KhataEntryType
import com.expensetracker.autofetch.model.KhataPartyType
import com.expensetracker.autofetch.ui.viewmodel.KhataCustomerSummary
import com.expensetracker.autofetch.ui.viewmodel.KhatabookUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val KhataBlue = Color(0xFF1D4ED8)
private val KhataBlueDark = Color(0xFF1E3A8A)
private val KhataBg = Color(0xFFF4F6FA)
private val KhataGetGreen = Color(0xFF059669)
private val KhataGetBg = Color(0xFFECFDF5)
private val KhataGiveRed = Color(0xFFDC2626)
private val KhataGiveBg = Color(0xFFFEF2F2)
private val KhataTextDark = Color(0xFF0F172A)
private val KhataTextGray = Color(0xFF64748B)

private data class KhataLedgerRow(
    val entry: KhataEntryEntity,
    val runningBalanceAfter: Double
)

private data class KhataPdfPreviewState(
    val title: String,
    val result: ExportedPdfResult
)

private data class KhataBillPreviewState(
    val title: String,
    val file: File
)

@Composable
fun KhatabookScreen(
    state: KhatabookUiState,
    onBackToHome: () -> Unit,
    onAddCustomer: (String, String, KhataPartyType, String, (Long) -> Unit) -> Unit,
    onUpdateCustomer: (KhataCustomerEntity) -> Unit,
    onDeleteCustomer: (Long) -> Unit,
    onAddEntry: (Long, Double, KhataEntryType, String, Long, String?) -> Unit,
    onUpdateEntry: (KhataEntryEntity) -> Unit,
    onDeleteEntry: (Long) -> Unit
) {
    var selectedCustomerId by rememberSaveable { mutableStateOf<Long?>(null) }
    var activePdfPreview by remember { mutableStateOf<KhataPdfPreviewState?>(null) }
    var activeBillPreview by remember { mutableStateOf<KhataBillPreviewState?>(null) }

    val selectedSummary = remember(selectedCustomerId, state.customers) {
        selectedCustomerId?.let { id -> state.customers.firstOrNull { it.customer.id == id } }
    }

    if (selectedCustomerId != null && selectedSummary == null) {
        selectedCustomerId = null
    }

    if (activeBillPreview != null) {
        BackHandler { activeBillPreview = null }
        val billState = activeBillPreview!!
        if (KhataBillAttachmentHelper.isPdfBill(billState.file)) {
            KhataPdfPreviewScreen(
                title = billState.title,
                pdfResult = ExportedPdfResult(
                    cacheFile = billState.file,
                    fileName = billState.file.name,
                    savedToDownloads = false,
                    downloadsLocationNote = ""
                ),
                onDismiss = { activeBillPreview = null }
            )
        } else {
            KhataBillImagePreviewScreen(
                title = billState.title,
                billFile = billState.file,
                onDismiss = { activeBillPreview = null }
            )
        }
    } else if (activePdfPreview != null) {
        BackHandler { activePdfPreview = null }
        KhataPdfPreviewScreen(
            title = activePdfPreview!!.title,
            pdfResult = activePdfPreview!!.result,
            onDismiss = { activePdfPreview = null }
        )
    } else if (selectedSummary != null) {
        BackHandler { selectedCustomerId = null }
        KhataCustomerDetailScreen(
            summary = selectedSummary,
            entries = state.entriesByCustomer[selectedSummary.customer.id].orEmpty(),
            onBack = { selectedCustomerId = null },
            onUpdateCustomer = onUpdateCustomer,
            onDeleteCustomer = { id ->
                selectedCustomerId = null
                onDeleteCustomer(id)
            },
            onAddEntry = onAddEntry,
            onUpdateEntry = onUpdateEntry,
            onDeleteEntry = onDeleteEntry,
            onOpenPdfPreview = { title, result ->
                activePdfPreview = KhataPdfPreviewState(title, result)
            },
            onOpenBillPreview = { title, file ->
                activeBillPreview = KhataBillPreviewState(title, file)
            }
        )
    } else {
        KhataCustomerListScreen(
            state = state,
            onBackToHome = onBackToHome,
            onSelectCustomer = { id -> selectedCustomerId = id },
            onAddCustomer = onAddCustomer,
            onOpenPdfPreview = { title, result ->
                activePdfPreview = KhataPdfPreviewState(title, result)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhataCustomerListScreen(
    state: KhatabookUiState,
    onBackToHome: () -> Unit,
    onSelectCustomer: (Long) -> Unit,
    onAddCustomer: (String, String, KhataPartyType, String, (Long) -> Unit) -> Unit,
    onOpenPdfPreview: (String, ExportedPdfResult) -> Unit
) {
    val context = LocalContext.current
    val currencyFmt = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("All") }
    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var showOverallReportDialog by remember { mutableStateOf(false) }

    val filteredCustomers = remember(state.customers, searchQuery, activeFilter) {
        state.customers.filter { summary ->
            val q = searchQuery.trim()
            val matchesQuery = q.isBlank() ||
                summary.customer.name.contains(q, ignoreCase = true) ||
                summary.customer.phoneNumber.contains(q, ignoreCase = true) ||
                summary.customer.notes.contains(q, ignoreCase = true)

            val matchesFilter = when (activeFilter) {
                "You'll Get" -> summary.netBalance > 0.01
                "You'll Give" -> summary.netBalance < -0.01
                "Settled" -> abs(summary.netBalance) <= 0.01
                "Customers" -> summary.customer.partyType == KhataPartyType.CUSTOMER
                "Suppliers" -> summary.customer.partyType == KhataPartyType.SUPPLIER
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    Scaffold(
        containerColor = KhataBg,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CurrencyExchange,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Cashflow",
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = Color.White
                            )
                            Text(
                                text = "${state.customers.size} party account(s)",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackToHome) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Home",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showOverallReportDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = "View / Export PDF Report",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = KhataBlueDark)
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 86.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Signature Khatabook Dual Summary Card
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(KhataBlueDark)
                            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 18.dp)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            shadowElevation = 4.dp
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp, horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { activeFilter = "You'll Give" },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "You will give",
                                            color = KhataTextGray,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = currencyFmt.format(state.totalYouWillGive),
                                            color = KhataGiveRed,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(40.dp)
                                            .background(Color(0xFFE2E8F0))
                                    )

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { activeFilter = "You'll Get" },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "You will get",
                                            color = KhataTextGray,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = currencyFmt.format(state.totalYouWillGet),
                                            color = KhataGetGreen,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                HorizontalDivider(color = Color(0xFFF1F5F9))

                                val net = state.totalYouWillGet - state.totalYouWillGive
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showOverallReportDialog = true }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = when {
                                            net > 0.01 -> "Net Receivable: ${currencyFmt.format(net)}"
                                            net < -0.01 -> "Net Payable: ${currencyFmt.format(-net)}"
                                            else -> "All accounts settled"
                                        },
                                        color = when {
                                            net > 0.01 -> KhataGetGreen
                                            net < -0.01 -> KhataGiveRed
                                            else -> KhataTextGray
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "VIEW REPORT >",
                                        color = KhataBlue,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Search Bar
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search Customer / Supplier or phone...", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = KhataBlue) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .background(Color.White, RoundedCornerShape(14.dp))
                    )
                }

                // Filter Chips
                item {
                    val filters = listOf("All", "You'll Get", "You'll Give", "Settled", "Customers", "Suppliers")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filters.forEach { label ->
                            val selected = activeFilter == label
                            FilterChip(
                                selected = selected,
                                onClick = { activeFilter = label },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = KhataBlue,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                // Empty State or Party List
                if (filteredCustomers.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CurrencyExchange,
                                    contentDescription = null,
                                    tint = KhataBlue.copy(alpha = 0.65f),
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = if (state.customers.isEmpty()) "No Customers Added Yet" else "No matching parties",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = KhataTextDark
                                )
                                Text(
                                    text = if (state.customers.isEmpty()) {
                                        "Add customers or suppliers to track 'You Gave' and 'You Got' cashflow entries."
                                    } else {
                                        "Try clearing your search or changing the active filter."
                                    },
                                    fontSize = 13.sp,
                                    color = KhataTextGray,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(filteredCustomers, key = { it.customer.id }) { summary ->
                        KhataPartyRow(
                            summary = summary,
                            currencyFmt = currencyFmt,
                            dateFmt = dateFmt,
                            onClick = { onSelectCustomer(summary.customer.id) },
                            onRemindClick = {
                                shareKhataReminder(context, summary, currencyFmt)
                            }
                        )
                    }
                }
            }

            // Bottom Sticky Add Customer CTA
            Button(
                onClick = { showAddCustomerDialog = true },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = KhataBlue),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ADD CUSTOMER / PARTY",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }

    if (showAddCustomerDialog) {
        AddOrEditCustomerDialog(
            existing = null,
            onDismiss = { showAddCustomerDialog = false },
            onSave = { name, phone, partyType, notes ->
                onAddCustomer(name, phone, partyType, notes) { newId ->
                    showAddCustomerDialog = false
                    onSelectCustomer(newId)
                }
            }
        )
    }

    if (showOverallReportDialog) {
        KhataOverallReportDialog(
            state = state,
            currencyFmt = currencyFmt,
            onDismiss = { showOverallReportDialog = false },
            onOpenPdfPreview = { title, result ->
                showOverallReportDialog = false
                onOpenPdfPreview(title, result)
            }
        )
    }
}

@Composable
private fun KhataPartyRow(
    summary: KhataCustomerSummary,
    currencyFmt: NumberFormat,
    dateFmt: SimpleDateFormat,
    onClick: () -> Unit,
    onRemindClick: () -> Unit
) {
    val c = summary.customer
    val initials = c.name.split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "K" }

    val isGet = summary.netBalance > 0.01
    val isGive = summary.netBalance < -0.01
    val badgeColor = when {
        isGet -> KhataGetGreen
        isGive -> KhataGiveRed
        else -> KhataBlue
    }
    val badgeBg = when {
        isGet -> KhataGetBg
        isGive -> KhataGiveBg
        else -> Color(0xFFEFF6FF)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.28f)),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = c.name,
                        color = KhataTextDark,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFF1F5F9)
                    ) {
                        Text(
                            text = c.partyType.label,
                            color = KhataTextGray,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }

                val subText = if (summary.lastEntry != null) {
                    val notePart = summary.lastEntry.note.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
                    "${dateFmt.format(Date(summary.lastEntry.timestamp))}$notePart"
                } else {
                    c.phoneNumber.ifBlank { "No entries yet" }
                }
                Text(
                    text = subText,
                    color = KhataTextGray,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = when {
                        isGet -> currencyFmt.format(summary.netBalance)
                        isGive -> currencyFmt.format(-summary.netBalance)
                        else -> "₹0"
                    },
                    color = when {
                        isGet -> KhataGetGreen
                        isGive -> KhataGiveRed
                        else -> KhataTextGray
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = when {
                        isGet -> "You'll get"
                        isGive -> "You'll give"
                        else -> "Settled"
                    },
                    color = KhataTextGray,
                    fontSize = 10.sp
                )
                if (isGet) {
                    Text(
                        text = "REMIND",
                        color = KhataBlue,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clickable(onClick = onRemindClick)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhataCustomerDetailScreen(
    summary: KhataCustomerSummary,
    entries: List<KhataEntryEntity>,
    onBack: () -> Unit,
    onUpdateCustomer: (KhataCustomerEntity) -> Unit,
    onDeleteCustomer: (Long) -> Unit,
    onAddEntry: (Long, Double, KhataEntryType, String, Long, String?) -> Unit,
    onUpdateEntry: (KhataEntryEntity) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onOpenPdfPreview: (String, ExportedPdfResult) -> Unit,
    onOpenBillPreview: (String, File) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customer = summary.customer
    val currencyFmt = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }
    }
    val dateTimeFmt = remember { SimpleDateFormat("dd MMM yy • hh:mm a", Locale.getDefault()) }
    val dateOnlyFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val ledgerRows = remember(entries) {
        val chronological = entries.sortedWith(
            compareBy<KhataEntryEntity> { it.timestamp }.thenBy { it.id }
        )
        var running = 0.0
        val mapped = chronological.map { entry ->
            running += if (entry.type == KhataEntryType.GAVE) entry.amount else -entry.amount
            KhataLedgerRow(entry = entry, runningBalanceAfter = running)
        }
        mapped.reversed()
    }

    var pendingAddType by remember { mutableStateOf<KhataEntryType?>(null) }
    var prefillSettleAmount by remember { mutableStateOf<Double?>(null) }
    var editingEntry by remember { mutableStateOf<KhataEntryEntity?>(null) }
    var showEditCustomerDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }

    fun openPartyPdfPreview() {
        if (isExportingPdf) return
        isExportingPdf = true
        scope.launch {
            try {
                val ownerName = resolveOwnerDisplayName(context)
                val result = KhatabookPdfExporter.exportPartyStatementPdf(
                    context = context,
                    summary = summary,
                    entries = entries,
                    ownerName = ownerName,
                    saveCopyToDownloads = false
                )
                onOpenPdfPreview("${customer.name} • Statement PDF", result)
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(
                    context,
                    "PDF preview failed: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                isExportingPdf = false
            }
        }
    }

    Scaffold(
        containerColor = KhataBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = customer.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append(customer.partyType.label)
                                if (customer.phoneNumber.isNotBlank()) append(" • ${customer.phoneNumber}")
                            },
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    if (customer.phoneNumber.isNotBlank()) {
                        IconButton(
                            onClick = {
                                AppPreferences.markExternalActivityLaunch()
                                val intent = Intent(Intent.ACTION_DIAL, "tel:${customer.phoneNumber}".toUri())
                                try {
                                    context.startActivity(intent)
                                } catch (_: Exception) {}
                            }
                        ) {
                            Icon(Icons.Default.Call, contentDescription = "Call Party", tint = Color.White)
                        }
                    }
                    if (summary.netBalance > 0.01) {
                        IconButton(onClick = { shareKhataReminder(context, summary, currencyFmt) }) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Reminder", tint = Color.White)
                        }
                    }
                    IconButton(
                        enabled = !isExportingPdf,
                        onClick = { openPartyPdfPreview() }
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Preview Party PDF", tint = Color.White)
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More", tint = Color.White)
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Preview & Save PDF") },
                                leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = KhataBlue) },
                                onClick = {
                                    showMenu = false
                                    openPartyPdfPreview()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share Text Statement") },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    sharePartyStatement(context, summary, entries, currencyFmt, dateOnlyFmt)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Edit Party Details") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    showEditCustomerDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Party", color = KhataGiveRed) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = KhataGiveRed) },
                                onClick = {
                                    showMenu = false
                                    showDeleteConfirmDialog = true
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = KhataBlueDark)
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Balance Header Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KhataBlueDark)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = when {
                                        summary.netBalance > 0.01 -> "You will get"
                                        summary.netBalance < -0.01 -> "You will give"
                                        else -> "Account Balance"
                                    },
                                    color = KhataTextGray,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = currencyFmt.format(abs(summary.netBalance)),
                                    color = when {
                                        summary.netBalance > 0.01 -> KhataGetGreen
                                        summary.netBalance < -0.01 -> KhataGiveRed
                                        else -> KhataTextDark
                                    },
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    enabled = !isExportingPdf,
                                    onClick = { openPartyPdfPreview() },
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(1.dp, KhataBlue.copy(alpha = 0.7f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        tint = KhataBlue,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("PDF", color = KhataBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }

                                if (abs(summary.netBalance) > 0.01) {
                                    OutlinedButton(
                                        onClick = {
                                            if (summary.netBalance > 0.01) {
                                                prefillSettleAmount = summary.netBalance
                                                pendingAddType = KhataEntryType.GOT
                                            } else {
                                                prefillSettleAmount = -summary.netBalance
                                                pendingAddType = KhataEntryType.GAVE
                                            }
                                        },
                                        shape = RoundedCornerShape(20.dp),
                                        border = BorderStroke(1.dp, KhataBlue),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("Settle", color = KhataBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                } else {
                                    Surface(shape = RoundedCornerShape(12.dp), color = KhataGetBg) {
                                        Text(
                                            text = "Settled",
                                            color = KhataGetGreen,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Khatabook Ledger Table Column Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFE2E8F0))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ENTRIES",
                        color = KhataTextGray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1.7f)
                    )
                    Text(
                        text = "YOU GAVE",
                        color = KhataGiveRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "YOU GOT",
                        color = KhataGetGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Entries List
                if (ledgerRows.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No transactions with ${customer.name} yet",
                                fontWeight = FontWeight.SemiBold,
                                color = KhataTextDark
                            )
                            Text(
                                text = "Tap 'YOU GAVE ₹' or 'YOU GOT ₹' below to record your first khata entry.",
                                fontSize = 13.sp,
                                color = KhataTextGray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ledgerRows, key = { it.entry.id }) { row ->
                            val billFile = KhataBillAttachmentHelper.resolveBillFile(row.entry.billUri)
                            KhataLedgerEntryCard(
                                row = row,
                                billFile = billFile,
                                currencyFmt = currencyFmt,
                                dateTimeFmt = dateTimeFmt,
                                onBillClick = {
                                    if (billFile != null) {
                                        onOpenBillPreview("${customer.name} • Attached Bill", billFile)
                                    }
                                },
                                onClick = { editingEntry = row.entry }
                            )
                        }
                    }
                }
            }

            // Signature Khatabook Bottom Dual Buttons ("YOU GAVE ₹" / "YOU GOT ₹")
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                color = Color.White,
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            prefillSettleAmount = null
                            pendingAddType = KhataEntryType.GAVE
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = KhataGiveRed)
                    ) {
                        Text("YOU GAVE ₹", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }

                    Button(
                        onClick = {
                            prefillSettleAmount = null
                            pendingAddType = KhataEntryType.GOT
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = KhataGetGreen)
                    ) {
                        Text("YOU GOT ₹", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }

    pendingAddType?.let { entryType ->
        AddOrEditKhataEntryDialog(
            customerName = customer.name,
            initialType = entryType,
            initialAmount = prefillSettleAmount,
            existingEntry = null,
            onDismiss = {
                pendingAddType = null
                prefillSettleAmount = null
            },
            onSave = { amount, type, note, timestamp, billUri ->
                onAddEntry(customer.id, amount, type, note, timestamp, billUri)
                pendingAddType = null
                prefillSettleAmount = null
            },
            onDelete = null
        )
    }

    editingEntry?.let { entry ->
        AddOrEditKhataEntryDialog(
            customerName = customer.name,
            initialType = entry.type,
            initialAmount = entry.amount,
            existingEntry = entry,
            onDismiss = { editingEntry = null },
            onSave = { amount, type, note, timestamp, billUri ->
                onUpdateEntry(
                    entry.copy(
                        amount = amount,
                        type = type,
                        note = note,
                        timestamp = timestamp,
                        billUri = billUri
                    )
                )
                editingEntry = null
            },
            onDelete = {
                onDeleteEntry(entry.id)
                editingEntry = null
            }
        )
    }

    if (showEditCustomerDialog) {
        AddOrEditCustomerDialog(
            existing = customer,
            onDismiss = { showEditCustomerDialog = false },
            onSave = { name, phone, partyType, notes ->
                onUpdateCustomer(
                    customer.copy(
                        name = name,
                        phoneNumber = phone,
                        partyType = partyType,
                        notes = notes
                    )
                )
                showEditCustomerDialog = false
            }
        )
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = Color.White,
            title = { Text("Delete ${customer.name}?", fontWeight = FontWeight.Bold, color = KhataTextDark) },
            text = {
                Text(
                    "This will remove ${customer.name} and all ${entries.size} ledger entries permanently.",
                    color = KhataTextGray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteCustomer(customer.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KhataGiveRed)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun KhataLedgerEntryCard(
    row: KhataLedgerRow,
    billFile: File?,
    currencyFmt: NumberFormat,
    dateTimeFmt: SimpleDateFormat,
    onBillClick: () -> Unit,
    onClick: () -> Unit
) {
    val entry = row.entry
    val balText = when {
        row.runningBalanceAfter > 0.01 -> "Bal. ${currencyFmt.format(row.runningBalanceAfter)} (Get)"
        row.runningBalanceAfter < -0.01 -> "Bal. ${currencyFmt.format(-row.runningBalanceAfter)} (Give)"
        else -> "Bal. ₹0 (Settled)"
    }

    val entryBorderColor = if (entry.type == KhataEntryType.GAVE) {
        KhataGiveRed.copy(alpha = 0.22f)
    } else {
        KhataGetGreen.copy(alpha = 0.22f)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, entryBorderColor),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1.7f).padding(end = 6.dp)) {
                Text(
                    text = dateTimeFmt.format(Date(entry.timestamp)),
                    color = KhataTextGray,
                    fontSize = 11.sp
                )
                if (entry.note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = entry.note,
                        color = KhataTextDark,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFF1F5F9)
                    ) {
                        Text(
                            text = balText,
                            color = KhataTextGray,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (billFile != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFDBEAFE),
                            modifier = Modifier.clickable(onClick = onBillClick)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AttachFile,
                                    contentDescription = "View Bill",
                                    tint = KhataBlue,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "Bill",
                                    color = KhataBlue,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // YOU GAVE column
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(
                        if (entry.type == KhataEntryType.GAVE) KhataGiveBg else Color.Transparent,
                        RoundedCornerShape(8.dp)
                    )
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = if (entry.type == KhataEntryType.GAVE) currencyFmt.format(entry.amount) else "",
                    color = KhataGiveRed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            // YOU GOT column
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(
                        if (entry.type == KhataEntryType.GOT) KhataGetBg else Color.Transparent,
                        RoundedCornerShape(8.dp)
                    )
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = if (entry.type == KhataEntryType.GOT) currencyFmt.format(entry.amount) else "",
                    color = KhataGetGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun AddOrEditCustomerDialog(
    existing: KhataCustomerEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, KhataPartyType, String) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phoneNumber ?: "") }
    var partyType by remember { mutableStateOf(existing?.partyType ?: KhataPartyType.CUSTOMER) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                text = if (existing == null) "Add Customer / Party" else "Edit Party",
                fontWeight = FontWeight.Bold,
                color = KhataTextDark
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Party Name *") },
                    placeholder = { Text("e.g. Ramesh / Kirana Store") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KhataPartyType.entries.forEach { pt ->
                        FilterChip(
                            selected = partyType == pt,
                            onClick = { partyType = pt },
                            label = { Text(pt.label) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KhataBlue,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        Toast.makeText(context, "Please enter a party name", Toast.LENGTH_SHORT).show()
                    } else {
                        onSave(name.trim(), phone.trim(), partyType, notes.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = KhataBlue)
            ) {
                Text(if (existing == null) "Add Party" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
private fun AddOrEditKhataEntryDialog(
    customerName: String,
    initialType: KhataEntryType,
    initialAmount: Double?,
    existingEntry: KhataEntryEntity?,
    onDismiss: () -> Unit,
    onSave: (Double, KhataEntryType, String, Long, String?) -> Unit,
    onDelete: (() -> Unit)?
) {
    val context = LocalContext.current
    var entryType by remember { mutableStateOf(existingEntry?.type ?: initialType) }
    var amountText by remember {
        mutableStateOf(
            when {
                existingEntry != null -> existingEntry.amount.toBigDecimal().stripTrailingZeros().toPlainString()
                initialAmount != null -> initialAmount.toBigDecimal().stripTrailingZeros().toPlainString()
                else -> ""
            }
        )
    }
    var note by remember { mutableStateOf(existingEntry?.note ?: "") }
    var timestamp by remember { mutableLongStateOf(existingEntry?.timestamp ?: System.currentTimeMillis()) }
    var billUri by remember { mutableStateOf(existingEntry?.billUri) }
    var pendingCameraTempFile by remember { mutableStateOf<File?>(null) }
    var inlinePreviewBill by remember { mutableStateOf<File?>(null) }

    val billPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedPath = KhataBillAttachmentHelper.copyUriToInternalBill(context, uri)
            if (savedPath != null) {
                billUri = savedPath
            } else {
                Toast.makeText(context, "Could not attach selected bill", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val tempFile = pendingCameraTempFile
        pendingCameraTempFile = null
        if (success && tempFile != null) {
            val savedPath = KhataBillAttachmentHelper.copyTempFileToInternalBill(context, tempFile)
            if (savedPath != null) {
                billUri = savedPath
            } else {
                Toast.makeText(context, "Could not save captured bill photo", Toast.LENGTH_SHORT).show()
            }
        } else if (tempFile != null) {
            runCatching { tempFile.delete() }
        }
    }

    val attachedBillFile = remember(billUri) { KhataBillAttachmentHelper.resolveBillFile(billUri) }
    val dateTimeFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    val accentColor = if (entryType == KhataEntryType.GAVE) KhataGiveRed else KhataGetGreen

    if (inlinePreviewBill != null) {
        val previewFile = inlinePreviewBill!!
        Dialog(
            onDismissRequest = { inlinePreviewBill = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            if (KhataBillAttachmentHelper.isPdfBill(previewFile)) {
                KhataPdfPreviewScreen(
                    title = "$customerName • Attached Bill",
                    pdfResult = ExportedPdfResult(
                        cacheFile = previewFile,
                        fileName = previewFile.name,
                        savedToDownloads = false,
                        downloadsLocationNote = ""
                    ),
                    onDismiss = { inlinePreviewBill = null },
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                )
            } else {
                KhataBillImagePreviewScreen(
                    title = "$customerName • Attached Bill",
                    billFile = previewFile,
                    onDismiss = { inlinePreviewBill = null },
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                )
            }
        }
        return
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
                Text(
                    text = if (existingEntry == null) {
                        "${entryType.label} • $customerName"
                    } else {
                        "Edit Entry • $customerName"
                    },
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    fontSize = 17.sp,
                    modifier = Modifier.weight(1f)
                )
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Entry", tint = KhataGiveRed)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KhataEntryType.entries.forEach { t ->
                        val col = if (t == KhataEntryType.GAVE) KhataGiveRed else KhataGetGreen
                        FilterChip(
                            selected = entryType == t,
                            onClick = { entryType = t },
                            label = { Text(t.label, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = col,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Enter Details / Item Note") },
                    placeholder = { Text("e.g. Milk, Cash payment, Invoice #12") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Editable Date & Time
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
                            DatePickerDialog(
                                context,
                                { _, year, month, day ->
                                    cal.set(year, month, day)
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            cal.set(Calendar.HOUR_OF_DAY, hour)
                                            cal.set(Calendar.MINUTE, minute)
                                            timestamp = cal.timeInMillis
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
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = KhataBlue, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Date & Time", fontSize = 11.sp, color = KhataTextGray)
                                Text(dateTimeFmt.format(Date(timestamp)), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = KhataTextDark)
                            }
                        }
                        Text("Edit", color = KhataBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Attach Bill (Photo or PDF)
                if (attachedBillFile == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                AppPreferences.markExternalActivityLaunch()
                                billPickerLauncher.launch(arrayOf("image/*", "application/pdf"))
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, KhataBlue.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AttachFile,
                                contentDescription = null,
                                tint = KhataBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Attach Bill (Photo/PDF)",
                                color = KhataBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val tempFile = File(context.cacheDir, "cam_bill_${System.currentTimeMillis()}.jpg")
                                pendingCameraTempFile = tempFile
                                val camUri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    tempFile
                                )
                                AppPreferences.markExternalActivityLaunch()
                                try {
                                    cameraLauncher.launch(camUri)
                                } catch (_: Exception) {
                                    pendingCameraTempFile = null
                                    Toast.makeText(context, "Camera not available", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, KhataBlue.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Take Bill Photo",
                                tint = KhataBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFEFF6FF),
                        border = BorderStroke(1.dp, KhataBlue.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { inlinePreviewBill = attachedBillFile }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (KhataBillAttachmentHelper.isPdfBill(attachedBillFile)) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFFEE2E2)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        tint = KhataGiveRed,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else {
                                AsyncImage(
                                    model = attachedBillFile,
                                    contentDescription = "Attached Bill Preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Bill Attached",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = KhataBlueDark
                                )
                                Text(
                                    text = "${attachedBillFile.name} • Tap to view",
                                    fontSize = 11.sp,
                                    color = KhataTextGray,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = {
                                    AppPreferences.markExternalActivityLaunch()
                                    billPickerLauncher.launch(arrayOf("image/*", "application/pdf"))
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Change Bill",
                                    tint = KhataBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { billUri = null },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove Bill",
                                    tint = KhataGiveRed,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.trim().toDoubleOrNull()
                    if (amt == null || amt <= 0.0) {
                        Toast.makeText(context, "Enter a valid amount", Toast.LENGTH_SHORT).show()
                    } else {
                        onSave(amt, entryType, note.trim(), timestamp, billUri)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
            ) {
                Text("SAVE")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
private fun KhataOverallReportDialog(
    state: KhatabookUiState,
    currencyFmt: NumberFormat,
    onDismiss: () -> Unit,
    onOpenPdfPreview: (String, ExportedPdfResult) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    var isExportingPdf by remember { mutableStateOf(false) }

    val totalBillsCount = remember(state.allEntries) {
        state.allEntries.count { KhataBillAttachmentHelper.resolveBillFile(it.billUri) != null }
    }

    val reportText = remember(state, totalBillsCount) {
        buildString {
            appendLine("Cashflow Summary Report (${dateFmt.format(Date())})")
            appendLine("You will get: ${currencyFmt.format(state.totalYouWillGet)}")
            appendLine("You will give: ${currencyFmt.format(state.totalYouWillGive)}")
            if (totalBillsCount > 0) {
                appendLine("Attached bills: $totalBillsCount")
            }
            appendLine()
            state.customers.forEach { s ->
                val status = when {
                    s.netBalance > 0.01 -> "You'll get ${currencyFmt.format(s.netBalance)}"
                    s.netBalance < -0.01 -> "You'll give ${currencyFmt.format(-s.netBalance)}"
                    else -> "Settled"
                }
                val partyBills = state.entriesByCustomer[s.customer.id]
                    .orEmpty()
                    .count { KhataBillAttachmentHelper.resolveBillFile(it.billUri) != null }
                val billSuffix = if (partyBills > 0) " [$partyBills bill(s)]" else ""
                appendLine("• ${s.customer.name} (${s.customer.partyType.label}): $status$billSuffix")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text("Cashflow Report", fontWeight = FontWeight.Bold, color = KhataTextDark) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "You'll Get: ${currencyFmt.format(state.totalYouWillGet)}  •  You'll Give: ${currencyFmt.format(state.totalYouWillGive)}" +
                        if (totalBillsCount > 0) "  •  $totalBillsCount bill(s)" else "",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = KhataBlue
                )
                HorizontalDivider()
                if (state.customers.isEmpty()) {
                    Text("No accounts recorded yet.", color = KhataTextGray, fontSize = 13.sp)
                } else {
                    state.customers.forEach { s ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = s.customer.name,
                                fontWeight = FontWeight.Medium,
                                color = KhataTextDark,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = when {
                                    s.netBalance > 0.01 -> "+${currencyFmt.format(s.netBalance)}"
                                    s.netBalance < -0.01 -> "-${currencyFmt.format(-s.netBalance)}"
                                    else -> "₹0"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = when {
                                    s.netBalance > 0.01 -> KhataGetGreen
                                    s.netBalance < -0.01 -> KhataGiveRed
                                    else -> KhataTextGray
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = !isExportingPdf,
                    onClick = {
                        isExportingPdf = true
                        scope.launch {
                            try {
                                val ownerName = resolveOwnerDisplayName(context)
                                val result = KhatabookPdfExporter.exportAllPartiesReportPdf(
                                    context = context,
                                    state = state,
                                    ownerName = ownerName,
                                    saveCopyToDownloads = false
                                )
                                onOpenPdfPreview("All Parties • Cashflow PDF", result)
                            } catch (e: Exception) {
                                Toast.makeText(context, "PDF preview failed: ${e.message}", Toast.LENGTH_SHORT).show()
                            } finally {
                                isExportingPdf = false
                            }
                        }
                    }
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp), tint = KhataBlue)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PDF", color = KhataBlue)
                }

                Button(
                    onClick = {
                        AppPreferences.markExternalActivityLaunch()
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Handy Book Cashflow Report")
                            putExtra(Intent.EXTRA_TEXT, reportText)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Cashflow Report"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KhataBlue)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        shape = RoundedCornerShape(20.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhataPdfPreviewScreen(
    title: String,
    pdfResult: ExportedPdfResult,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var renderedPages by remember(pdfResult.cacheFile.absolutePath) {
        mutableStateOf<List<Bitmap>>(emptyList())
    }
    var isLoadingPages by remember(pdfResult.cacheFile.absolutePath) { mutableStateOf(true) }
    var renderError by remember(pdfResult.cacheFile.absolutePath) { mutableStateOf<String?>(null) }
    var isSavingLocal by remember { mutableStateOf(false) }
    var savedLocation by remember(pdfResult.cacheFile.absolutePath) { mutableStateOf<String?>(null) }

    LaunchedEffect(pdfResult.cacheFile.absolutePath) {
        isLoadingPages = true
        renderError = null
        try {
            val bitmaps = withContext(Dispatchers.IO) {
                val out = mutableListOf<Bitmap>()
                val pfd = ParcelFileDescriptor.open(pdfResult.cacheFile, ParcelFileDescriptor.MODE_READ_ONLY)
                pfd.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        val targetWidth = 1080
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { page ->
                                val targetHeight = ((targetWidth.toFloat() / page.width.toFloat()) * page.height).toInt()
                                    .coerceAtLeast(1)
                                val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                                Canvas(bmp).drawColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                out += bmp
                            }
                        }
                    }
                }
                out
            }
            renderedPages = bitmaps
        } catch (e: Exception) {
            renderError = e.message ?: "Unable to render PDF preview"
        } finally {
            isLoadingPages = false
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFFE2E8F0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append(pdfResult.fileName)
                                if (renderedPages.isNotEmpty()) {
                                    append(" • ${renderedPages.size} page${if (renderedPages.size == 1) "" else "s"}")
                                }
                            },
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Preview", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = KhataBlueDark)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isLoadingPages -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = KhataBlue)
                            Text("Rendering PDF preview...", color = KhataTextGray, fontSize = 13.sp)
                        }
                    }
                    renderError != null -> {
                        Text(
                            text = renderError ?: "Error loading preview",
                            color = KhataGiveRed,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(24.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(renderedPages) { index, bitmap ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White,
                                        shadowElevation = 6.dp,
                                        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                                    ) {
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = "PDF Page ${index + 1}",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White.copy(alpha = 0.9f)
                                    ) {
                                        Text(
                                            text = "Page ${index + 1} of ${renderedPages.size}",
                                            color = KhataTextGray,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                color = Color.White,
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    savedLocation?.let { loc ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = KhataGetBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = KhataGetGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Saved locally to $loc",
                                    color = KhataGetGreen,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = !isSavingLocal,
                            onClick = {
                                isSavingLocal = true
                                scope.launch {
                                    val (ok, loc) = KhatabookPdfExporter.saveCachedPdfToDownloads(
                                        context = context,
                                        fileName = pdfResult.fileName,
                                        cacheFile = pdfResult.cacheFile
                                    )
                                    isSavingLocal = false
                                    if (ok) {
                                        savedLocation = loc
                                        Toast.makeText(context, "Saved PDF to $loc", Toast.LENGTH_LONG).show()
                                    } else {
                                        Toast.makeText(context, "Could not save PDF to Downloads", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (savedLocation != null) KhataGetGreen else KhataBlue
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (savedLocation != null) Icons.Default.Check else Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (savedLocation != null) "Saved" else "Save Locally",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    pdfResult.cacheFile
                                )
                                AppPreferences.markExternalActivityLaunch()
                                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, "application/pdf")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                try {
                                    context.startActivity(Intent.createChooser(viewIntent, "Open PDF"))
                                } catch (_: Exception) {
                                    Toast.makeText(context, "No PDF viewer app found", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .weight(0.95f)
                                .heightIn(min = 44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, KhataBlue),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = KhataBlue,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Open",
                                color = KhataBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    pdfResult.cacheFile
                                )
                                AppPreferences.markExternalActivityLaunch()
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, title)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share PDF"))
                            },
                            modifier = Modifier
                                .weight(0.95f)
                                .heightIn(min = 44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, KhataBlue),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = KhataBlue,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Share",
                                color = KhataBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhataBillImagePreviewScreen(
    title: String,
    billFile: File,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSavingLocal by remember { mutableStateOf(false) }
    var savedLocation by remember(billFile.absolutePath) { mutableStateOf<String?>(null) }

    val imageMimeType = remember(billFile.extension) {
        when (billFile.extension.lowercase()) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF0F172A),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = billFile.name,
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Bill Preview", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = KhataBlueDark)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black,
                    shadowElevation = 6.dp
                ) {
                    AsyncImage(
                        model = billFile,
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Surface(
                color = Color.White,
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    savedLocation?.let { loc ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = KhataGetBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = KhataGetGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Saved locally to $loc",
                                    color = KhataGetGreen,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = !isSavingLocal,
                            onClick = {
                                isSavingLocal = true
                                scope.launch {
                                    val savedCount = KhataBillAttachmentHelper.saveBillFilesToDownloads(
                                        context = context,
                                        billFiles = listOf(billFile)
                                    )
                                    isSavingLocal = false
                                    if (savedCount > 0) {
                                        val loc = "Downloads/HandyBook_Bills/${billFile.name}"
                                        savedLocation = loc
                                        Toast.makeText(context, "Saved bill to $loc", Toast.LENGTH_LONG).show()
                                    } else {
                                        Toast.makeText(context, "Could not save bill to Downloads", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (savedLocation != null) KhataGetGreen else KhataBlue
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (savedLocation != null) Icons.Default.Check else Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (savedLocation != null) "Saved" else "Save Locally",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    billFile
                                )
                                AppPreferences.markExternalActivityLaunch()
                                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, imageMimeType)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                try {
                                    context.startActivity(Intent.createChooser(viewIntent, "Open Bill"))
                                } catch (_: Exception) {
                                    Toast.makeText(context, "No viewer app found", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .weight(0.95f)
                                .heightIn(min = 44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, KhataBlue),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = KhataBlue,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Open",
                                color = KhataBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    billFile
                                )
                                AppPreferences.markExternalActivityLaunch()
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = imageMimeType
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, title)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Bill"))
                            },
                            modifier = Modifier
                                .weight(0.95f)
                                .heightIn(min = 44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, KhataBlue),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = KhataBlue,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Share",
                                color = KhataBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun resolveOwnerDisplayName(context: Context): String {
    val homeName = context.getSharedPreferences("home_ui_prefs", Context.MODE_PRIVATE)
        .getString("display_name", "")
        ?.trim()
        .orEmpty()
    if (homeName.isNotBlank()) return homeName
    return GoogleSheetsSyncManager.getSavedName(context).trim()
}

private fun shareKhataReminder(
    context: Context,
    summary: KhataCustomerSummary,
    currencyFmt: NumberFormat
) {
    val todayStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
    val amtStr = currencyFmt.format(abs(summary.netBalance))
    val msg = "Hi ${summary.customer.name}, gentle reminder that $amtStr is pending in Cashflow as of $todayStr. Thank you!"
    AppPreferences.markExternalActivityLaunch()
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, msg)
    }
    context.startActivity(Intent.createChooser(intent, "Send Payment Reminder"))
}

private fun sharePartyStatement(
    context: Context,
    summary: KhataCustomerSummary,
    entries: List<KhataEntryEntity>,
    currencyFmt: NumberFormat,
    dateFmt: SimpleDateFormat
) {
    val text = buildString {
        appendLine("Cashflow Statement - ${summary.customer.name}")
        val status = when {
            summary.netBalance > 0.01 -> "You will get ${currencyFmt.format(summary.netBalance)}"
            summary.netBalance < -0.01 -> "You will give ${currencyFmt.format(-summary.netBalance)}"
            else -> "Settled (₹0)"
        }
        appendLine("Balance: $status")
        appendLine()
        entries.sortedBy { it.timestamp }.forEach { e ->
            val notePart = if (e.note.isNotBlank()) " (${e.note})" else ""
            appendLine("${dateFmt.format(Date(e.timestamp))} • ${e.type.label}: ${currencyFmt.format(e.amount)}$notePart")
        }
    }
    AppPreferences.markExternalActivityLaunch()
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Cashflow Statement - ${summary.customer.name}")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Statement"))
}
