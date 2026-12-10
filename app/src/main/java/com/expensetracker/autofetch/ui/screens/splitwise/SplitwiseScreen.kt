package com.expensetracker.autofetch.ui.screens.splitwise

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expensetracker.autofetch.model.GroupEntity
import com.expensetracker.autofetch.model.MemberEntity
import com.expensetracker.autofetch.ui.screens.ProfileMenuAvatar
import com.expensetracker.autofetch.ui.viewmodel.SplitwiseViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitwiseScreen(
    viewModel: SplitwiseViewModel,
    profileRefreshKey: Int = 0,
    onOpenMenu: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedGroupForDetail by remember { mutableStateOf<GroupEntity?>(null) }

    var showAddExpenseSheet by remember { mutableStateOf(false) }
    var preselectedGroupIdForExpense by remember { mutableStateOf<Long?>(null) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<MemberEntity?>(null) }
    var deletingMember by remember { mutableStateOf<MemberEntity?>(null) }
    var viewingReceiptUri by remember { mutableStateOf<String?>(null) }

    val activeGroup = selectedGroupForDetail?.let { sel ->
        uiState.groups.find { it.id == sel.id } ?: sel
    }

    if (activeGroup != null) {
        GroupDetailScreen(
            group = activeGroup,
            viewModel = viewModel,
            onBack = { selectedGroupForDetail = null },
            onAddExpenseInGroup = { groupId ->
                preselectedGroupIdForExpense = groupId
                showAddExpenseSheet = true
            }
        )
    } else {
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
                    title = { Text("Splitwise & Groups", fontWeight = FontWeight.Bold) },
                    actions = {
                        IconButton(onClick = { showAddMemberDialog = true }) {
                            Icon(imageVector = Icons.Default.PersonAdd, contentDescription = "Add Friend")
                        }
                        IconButton(onClick = { showCreateGroupDialog = true }) {
                            Icon(imageVector = Icons.Default.Group, contentDescription = "Create Group")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            },
            floatingActionButton = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    FloatingActionButton(
                        onClick = { showCreateGroupDialog = true },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Icon(imageVector = Icons.Default.Group, contentDescription = "Create Group")
                    }
                    FloatingActionButton(
                        onClick = {
                            preselectedGroupIdForExpense = null
                            showAddExpenseSheet = true
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Expense")
                    }
                }
            }
        ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Summary Cards Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "You are owed",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = formatInr(uiState.totalOwed),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "You owe",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = formatInr(uiState.totalOwing),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Tabs Row
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 0.dp
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Groups (${uiState.groups.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Friends (${uiState.members.size})") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Recent Activity") }
                )
            }

            // Tab Content
            when (selectedTab) {
                0 -> {
                    if (uiState.groups.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("No groups yet", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Create a group to split bills with multiple friends.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(uiState.groups, key = { it.id }) { group ->
                                val groupMembers = uiState.groupMembersMap[group.id].orEmpty()
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedGroupForDetail = group },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = group.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (group.description.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = group.description,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (groupMembers.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "${groupMembers.size} members: ${groupMembers.joinToString(", ") { it.name }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    val sortedMembers = remember(uiState.members) {
                        uiState.members.sortedWith(
                            compareBy<MemberEntity> { !it.name.equals("You", ignoreCase = true) }
                                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                        )
                    }
                    if (sortedMembers.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No friends/members added yet.", style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(sortedMembers, key = { it.id }) { member ->
                                val isPrimarySelf = member.name.equals("You", ignoreCase = true)
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { editingMember = member },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isPrimarySelf) "${member.name} (Primary)" else member.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (member.email.isNotBlank() || member.phoneNumber.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = listOf(member.email, member.phoneNumber).filter { it.isNotBlank() }.joinToString(" • "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { editingMember = member }) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "Edit Friend",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (!isPrimarySelf) {
                                                IconButton(onClick = { deletingMember = member }) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "Delete Friend",
                                                        tint = MaterialTheme.colorScheme.error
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
                2 -> {
                    val allActivities = (uiState.expenses.map { Triple(it.date, it.title, it.receiptImageUri) } +
                            uiState.settlements.map { Triple(it.date, "Settlement Payment", null) })
                        .sortedByDescending { it.first }

                    if (allActivities.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No recent activity.", style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(allActivities) { activity ->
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
                                        Text(
                                            text = activity.second,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (activity.third != null) {
                                            IconButton(onClick = { viewingReceiptUri = activity.third }) {
                                                Icon(
                                                    imageVector = Icons.Default.Receipt,
                                                    contentDescription = "View Receipt",
                                                    tint = MaterialTheme.colorScheme.primary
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
        }
        }
    }

    if (showAddExpenseSheet) {
        AddSplitExpenseSheet(
            groups = uiState.groups,
            members = uiState.members,
            groupMembersMap = uiState.groupMembersMap,
            preselectedGroupId = preselectedGroupIdForExpense,
            onDismiss = {
                showAddExpenseSheet = false
                preselectedGroupIdForExpense = null
            },
            onSaveExpense = { groupId, title, amount, paidByMemberId, splitType, splitDetails, receiptUri ->
                viewModel.addExpense(groupId, title, amount, paidByMemberId, splitType, splitDetails, receiptUri)
            }
        )
    }

    if (showCreateGroupDialog) {
        CreateGroupDialog(
            members = uiState.members,
            onDismiss = { showCreateGroupDialog = false },
            onCreateGroup = { name, desc, memberIds ->
                viewModel.createGroup(name, desc, memberIds)
            }
        )
    }

    if (showAddMemberDialog) {
        AddMemberDialog(
            onDismiss = { showAddMemberDialog = false },
            onAddMember = { name, email, phone ->
                viewModel.addMember(name, email, phone)
            }
        )
    }

    editingMember?.let { memberToEdit ->
        AddMemberDialog(
            initialMember = memberToEdit,
            onDismiss = { editingMember = null },
            onAddMember = { name, email, phone ->
                viewModel.updateMember(
                    memberToEdit.copy(
                        name = name,
                        email = email,
                        phoneNumber = phone
                    )
                )
            }
        )
    }

    deletingMember?.let { memberToDelete ->
        val involvedExpenseIds = remember(memberToDelete.id, uiState.expenses, uiState.splitsMap) {
            val paidIds = uiState.expenses.filter { it.paidByMemberId == memberToDelete.id }.map { it.id }.toSet()
            val splitIds = uiState.splitsMap.filterValues { splits ->
                splits.any { it.memberId == memberToDelete.id }
            }.keys
            paidIds + splitIds
        }
        val involvedSettlementCount = remember(memberToDelete.id, uiState.settlements) {
            uiState.settlements.count {
                it.payerMemberId == memberToDelete.id || it.payeeMemberId == memberToDelete.id
            }
        }
        val groupCount = remember(memberToDelete.id, uiState.groupMembersMap) {
            uiState.groupMembersMap.count { (_, members) ->
                members.any { it.id == memberToDelete.id }
            }
        }
        val warningDetails = buildList {
            if (groupCount > 0) add("removed from $groupCount group(s)")
            if (involvedExpenseIds.isNotEmpty()) add("${involvedExpenseIds.size} expense(s)/split(s) adjusted or removed")
            if (involvedSettlementCount > 0) add("$involvedSettlementCount settlement(s) removed")
        }
        AlertDialog(
            onDismissRequest = { deletingMember = null },
            title = { Text("Delete ${memberToDelete.name}?") },
            text = {
                Text(
                    if (warningDetails.isEmpty()) {
                        "Are you sure you want to delete ${memberToDelete.name} from your Splitwise friends list?"
                    } else {
                        "Deleting ${memberToDelete.name} will have them ${warningDetails.joinToString(", ")}. This cannot be undone."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteMember(memberToDelete.id)
                        deletingMember = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingMember = null }) {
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
