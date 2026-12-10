package com.expensetracker.autofetch.ui.screens.splitwise

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expensetracker.autofetch.domain.DebtCalculator
import com.expensetracker.autofetch.model.GroupEntity
import com.expensetracker.autofetch.ui.viewmodel.SplitwiseViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailScreen(
    group: GroupEntity,
    viewModel: SplitwiseViewModel,
    onBack: () -> Unit,
    onAddExpenseInGroup: (groupId: Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val groupExpenses = uiState.expenses.filter { it.groupId == group.id }
    val groupSettlements = uiState.settlements.filter { it.groupId == group.id }
    val assignedGroupMembers = uiState.groupMembersMap[group.id].orEmpty()
    val groupMembers = assignedGroupMembers.ifEmpty { uiState.members }
    val allMembers = uiState.members

    val simplifiedDebts = remember(groupMembers, groupExpenses, uiState.splitsMap, groupSettlements, group.id) {
        DebtCalculator.getSimplifiedDebts(groupMembers, groupExpenses, uiState.splitsMap, groupSettlements, group.id)
    }

    var showSettleUpDialog by remember { mutableStateOf(false) }
    var showManageMembersDialog by remember { mutableStateOf(false) }
    var viewingReceiptUri by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(group.name, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showManageMembersDialog = true }) {
                        Icon(imageVector = Icons.Default.Group, contentDescription = "Manage Group Members")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { showSettleUpDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Settle Up")
                }
                Button(
                    onClick = { onAddExpenseInGroup(group.id) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("+ Add Expense")
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (group.description.isNotBlank()) {
                item {
                    Text(
                        text = group.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showManageMembersDialog = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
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
                                text = "Members (${assignedGroupMembers.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (assignedGroupMembers.isNotEmpty()) {
                                    assignedGroupMembers.joinToString(", ") { it.name }
                                } else {
                                    "No members assigned yet — tap to select"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showManageMembersDialog = true }) {
                            Text("Manage")
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Balances & Simplified Debts",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (simplifiedDebts.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Text(
                            text = "Everyone is settled up!",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                items(simplifiedDebts) { debt ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${debt.fromMemberName} owes ${debt.toMemberName}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = formatInr(debt.amount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Expenses & Activity",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (groupExpenses.isEmpty() && groupSettlements.isEmpty()) {
                item {
                    Text(
                        text = "No expenses recorded in this group yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(groupExpenses) { expense ->
                val payer = allMembers.find { it.id == expense.paidByMemberId }?.name ?: "Unknown"
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = expense.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Paid by $payer",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (!expense.receiptImageUri.isNullOrBlank()) {
                                IconButton(onClick = { viewingReceiptUri = expense.receiptImageUri }) {
                                    Icon(
                                        imageVector = Icons.Default.Receipt,
                                        contentDescription = "View Receipt",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Text(
                                text = formatInr(expense.amount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            items(groupSettlements) { settlement ->
                val payer = allMembers.find { it.id == settlement.payerMemberId }?.name ?: "Unknown"
                val payee = allMembers.find { it.id == settlement.payeeMemberId }?.name ?: "Unknown"
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Settlement Payment",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$payer paid $payee",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = formatInr(settlement.amount),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }

    if (showSettleUpDialog) {
        SettleUpDialog(
            members = groupMembers,
            groupId = group.id,
            onDismiss = { showSettleUpDialog = false },
            onSettleUp = { payerId, payeeId, amount ->
                viewModel.addSettlement(group.id, payerId, payeeId, amount)
            }
        )
    }

    if (showManageMembersDialog) {
        val selectedMemberIds = remember(group.id, assignedGroupMembers) {
            mutableStateListOf<Long>().apply {
                addAll(assignedGroupMembers.map { it.id })
            }
        }
        AlertDialog(
            onDismissRequest = { showManageMembersDialog = false },
            title = { Text("Manage ${group.name} Members") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(allMembers, key = { it.id }) { member ->
                        val isSelected = selectedMemberIds.contains(member.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isSelected) selectedMemberIds.remove(member.id)
                                    else selectedMemberIds.add(member.id)
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = member.name)
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (!selectedMemberIds.contains(member.id)) selectedMemberIds.add(member.id)
                                    } else {
                                        selectedMemberIds.remove(member.id)
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateGroupMembers(group.id, selectedMemberIds.toList())
                        showManageMembersDialog = false
                    },
                    enabled = selectedMemberIds.isNotEmpty()
                ) {
                    Text("Save (${selectedMemberIds.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManageMembersDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (viewingReceiptUri != null) {
        ReceiptViewerDialog(
            imageUriString = viewingReceiptUri!!,
            onDismiss = { viewingReceiptUri = null }
        )
    }
}
