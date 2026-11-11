package com.expensetracker.autofetch.ui.screens.splitwise

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.expensetracker.autofetch.model.GroupEntity
import com.expensetracker.autofetch.model.MemberEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSplitExpenseSheet(
    groups: List<GroupEntity>,
    members: List<MemberEntity>,
    preselectedGroupId: Long? = null,
    onDismiss: () -> Unit,
    onSaveExpense: (
        groupId: Long?,
        title: String,
        amount: Double,
        paidByMemberId: Long,
        splitType: String,
        splitDetails: List<Pair<Long, Double>>,
        receiptUri: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }

    var selectedGroup by remember {
        mutableStateOf(groups.find { it.id == preselectedGroupId } ?: groups.firstOrNull())
    }
    var groupExpanded by remember { mutableStateOf(false) }

    var selectedPaidBy by remember { mutableStateOf(members.firstOrNull()) }
    var paidByExpanded by remember { mutableStateOf(false) }

    var splitModeIndex by remember { mutableStateOf(0) }
    val splitTypeStr = when (splitModeIndex) {
        1 -> "EXACT"
        2 -> "PERCENTAGE"
        else -> "EQUALLY"
    }

    val participantIds = remember { mutableStateMapOf<Long, Boolean>() }
    remember(members) {
        for (m in members) {
            participantIds[m.id] = true
        }
    }

    val customSplitValues = remember { mutableStateMapOf<Long, String>() }

    var receiptUriString by remember { mutableStateOf<String?>(null) }
    var showFullReceipt by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedUri = saveReceiptImageToInternalStorage(context, uri)
            receiptUriString = savedUri
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Add Split Expense",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Expense Title *") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                item {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount (₹) *") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }

                item {
                    ExposedDropdownMenuBox(
                        expanded = groupExpanded,
                        onExpandedChange = { groupExpanded = !groupExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedGroup?.name ?: "No Group (Direct Friends)",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Group") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = groupExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = groupExpanded,
                            onDismissRequest = { groupExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("No Group (Direct Friends)") },
                                onClick = {
                                    selectedGroup = null
                                    groupExpanded = false
                                }
                            )
                            groups.forEach { group ->
                                DropdownMenuItem(
                                    text = { Text(group.name) },
                                    onClick = {
                                        selectedGroup = group
                                        groupExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    ExposedDropdownMenuBox(
                        expanded = paidByExpanded,
                        onExpandedChange = { paidByExpanded = !paidByExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedPaidBy?.name ?: "Select Payer",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Paid By *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = paidByExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = paidByExpanded,
                            onDismissRequest = { paidByExpanded = false }
                        ) {
                            members.forEach { member ->
                                DropdownMenuItem(
                                    text = { Text(member.name) },
                                    onClick = {
                                        selectedPaidBy = member
                                        paidByExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Split Mode:", style = MaterialTheme.typography.labelMedium)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val modes = listOf("Equally", "Exact", "Percentage")
                            modes.forEachIndexed { index, label ->
                                SegmentedButton(
                                    selected = splitModeIndex == index,
                                    onClick = { splitModeIndex = index },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size)
                                ) {
                                    Text(label)
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Split among participants:", style = MaterialTheme.typography.titleSmall)
                }

                items(members) { member ->
                    val isChecked = participantIds[member.id] ?: true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    participantIds[member.id] = checked
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = member.name)
                        }

                        if (isChecked && splitModeIndex > 0) {
                            OutlinedTextField(
                                value = customSplitValues[member.id] ?: "",
                                onValueChange = { customSplitValues[member.id] = it },
                                label = { Text(if (splitModeIndex == 1) "Amount" else "%") },
                                modifier = Modifier.width(100.dp),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Button(
                            onClick = {
                                photoPickerLauncher.launch(
                                    androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Icon(imageVector = Icons.Default.AttachFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (receiptUriString == null) "Attach Bill / Receipt" else "Change Receipt")
                        }

                        if (receiptUriString != null) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { showFullReceipt = true }
                            ) {
                                AsyncImage(
                                    model = Uri.parse(receiptUriString),
                                    contentDescription = "Receipt Thumbnail",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val totalAmount = amountText.toDoubleOrNull() ?: 0.0
                    if (title.isNotBlank() && totalAmount > 0 && selectedPaidBy != null) {
                        val activeMembers = members.filter { participantIds[it.id] == true }
                        if (activeMembers.isNotEmpty()) {
                            val splitDetails = mutableListOf<Pair<Long, Double>>()
                            when (splitModeIndex) {
                                0 -> {
                                    val share = totalAmount / activeMembers.size
                                    for (m in activeMembers) {
                                        splitDetails.add(m.id to share)
                                    }
                                }
                                1 -> {
                                    for (m in activeMembers) {
                                        val amt = customSplitValues[m.id]?.toDoubleOrNull() ?: 0.0
                                        splitDetails.add(m.id to amt)
                                    }
                                }
                                2 -> {
                                    for (m in activeMembers) {
                                        val pct = customSplitValues[m.id]?.toDoubleOrNull() ?: 0.0
                                        splitDetails.add(m.id to pct)
                                    }
                                }
                            }
                            onSaveExpense(
                                selectedGroup?.id,
                                title.trim(),
                                totalAmount,
                                selectedPaidBy!!.id,
                                splitTypeStr,
                                splitDetails,
                                receiptUriString
                            )
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = title.isNotBlank() && (amountText.toDoubleOrNull() ?: 0.0) > 0 && selectedPaidBy != null
            ) {
                Text("Save Expense")
            }
        }
    }

    if (showFullReceipt && receiptUriString != null) {
        ReceiptViewerDialog(
            imageUriString = receiptUriString!!,
            onDismiss = { showFullReceipt = false }
        )
    }
}
