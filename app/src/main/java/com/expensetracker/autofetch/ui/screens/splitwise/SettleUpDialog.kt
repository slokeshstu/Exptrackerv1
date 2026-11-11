package com.expensetracker.autofetch.ui.screens.splitwise

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expensetracker.autofetch.model.MemberEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettleUpDialog(
    members: List<MemberEntity>,
    groupId: Long?,
    onDismiss: () -> Unit,
    onSettleUp: (payerId: Long, payeeId: Long, amount: Double) -> Unit
) {
    var payerExpanded by remember { mutableStateOf(false) }
    var selectedPayer by remember { mutableStateOf(members.firstOrNull()) }

    var payeeExpanded by remember { mutableStateOf(false) }
    var selectedPayee by remember { mutableStateOf(members.getOrNull(1) ?: members.firstOrNull()) }

    var amountText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settle Up / Record Payment") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Payer dropdown
                ExposedDropdownMenuBox(
                    expanded = payerExpanded,
                    onExpandedChange = { payerExpanded = !payerExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedPayer?.name ?: "Select Payer",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Paid By (Payer)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = payerExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = payerExpanded,
                        onDismissRequest = { payerExpanded = false }
                    ) {
                        members.forEach { member ->
                            DropdownMenuItem(
                                text = { Text(member.name) },
                                onClick = {
                                    selectedPayer = member
                                    payerExpanded = false
                                }
                            )
                        }
                    }
                }

                // Payee dropdown
                ExposedDropdownMenuBox(
                    expanded = payeeExpanded,
                    onExpandedChange = { payeeExpanded = !payeeExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedPayee?.name ?: "Select Payee",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Paid To (Payee)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = payeeExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = payeeExpanded,
                        onDismissRequest = { payeeExpanded = false }
                    ) {
                        members.forEach { member ->
                            DropdownMenuItem(
                                text = { Text(member.name) },
                                onClick = {
                                    selectedPayee = member
                                    payeeExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹) *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (selectedPayer != null && selectedPayee != null && amt > 0 && selectedPayer?.id != selectedPayee?.id) {
                        onSettleUp(selectedPayer!!.id, selectedPayee!!.id, amt)
                        onDismiss()
                    }
                },
                enabled = selectedPayer != null && selectedPayee != null && (amountText.toDoubleOrNull() ?: 0.0) > 0
            ) {
                Text("Save Settlement")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
