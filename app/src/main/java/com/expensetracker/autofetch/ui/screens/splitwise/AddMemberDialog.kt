package com.expensetracker.autofetch.ui.screens.splitwise

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.expensetracker.autofetch.model.MemberEntity

@Composable
fun AddMemberDialog(
    initialMember: MemberEntity? = null,
    onDismiss: () -> Unit,
    onAddMember: (name: String, email: String, phone: String) -> Unit
) {
    val isEditing = initialMember != null
    val isPrimarySelf = initialMember?.name?.equals("You", ignoreCase = true) == true
    var name by remember(initialMember) { mutableStateOf(initialMember?.name ?: "") }
    var email by remember(initialMember) { mutableStateOf(initialMember?.email ?: "") }
    var phone by remember(initialMember) { mutableStateOf(initialMember?.phoneNumber ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Edit Friend / Member" else "Add Friend / Member") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (!isPrimarySelf) name = it },
                    label = { Text("Name *") },
                    enabled = !isPrimarySelf,
                    supportingText = if (isPrimarySelf) {
                        { Text("Primary profile name is fixed as You") }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onAddMember(name.trim(), email.trim(), phone.trim())
                        onDismiss()
                    }
                },
                enabled = name.isNotBlank()
            ) {
                Text(if (isEditing) "Save" else "Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
