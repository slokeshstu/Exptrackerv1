package com.expensetracker.autofetch.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.expensetracker.autofetch.model.EpisodeWithDetails
import com.expensetracker.autofetch.model.IllnessEpisode
import com.expensetracker.autofetch.model.IllnessStageLog
import com.expensetracker.autofetch.model.MedForm
import com.expensetracker.autofetch.model.MedicationEntry
import com.expensetracker.autofetch.model.PatientProfile
import com.expensetracker.autofetch.model.SeverityStage
import com.expensetracker.autofetch.model.calculateAgeLabel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val healthFieldShape = RoundedCornerShape(14.dp)

@Composable
fun DateTimePickerField(
    label: String,
    timestamp: Long,
    onTimestampChange: (Long) -> Unit,
    onValidityChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val displayFormat = remember {
        SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).apply { isLenient = false }
    }
    val fallback24Format = remember {
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).apply { isLenient = false }
    }
    val usDisplayFormat = remember {
        SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.US).apply { isLenient = false }
    }

    var text by remember(timestamp) { mutableStateOf(displayFormat.format(Date(timestamp))) }
    var isError by remember(timestamp) { mutableStateOf(false) }

    fun parseInput(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val normalized = trimmed.uppercase(Locale.US)
        return try {
            displayFormat.parse(trimmed)?.time
        } catch (_: Exception) {
            try {
                usDisplayFormat.parse(normalized)?.time
            } catch (_: Exception) {
                try {
                    fallback24Format.parse(trimmed)?.time
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    fun openDateTimePicker() {
        val cal = Calendar.getInstance().apply {
            timeInMillis = parseInput(text) ?: timestamp
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                TimePickerDialog(
                    context,
                    { _, hourOfDay, minute ->
                        val picked = Calendar.getInstance().apply {
                            set(year, month, dayOfMonth, hourOfDay, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        val millis = picked.timeInMillis
                        text = displayFormat.format(Date(millis))
                        isError = false
                        onValidityChange(true)
                        onTimestampChange(millis)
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

    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            text = input
            val parsed = parseInput(input)
            if (parsed != null) {
                isError = false
                onValidityChange(true)
                onTimestampChange(parsed)
            } else {
                isError = true
                onValidityChange(false)
            }
        },
        label = { Text(label) },
        placeholder = { Text("DD/MM/YYYY hh:mm AM/PM", fontSize = 12.sp) },
        isError = isError,
        supportingText = if (isError) {
            { Text("Tap calendar or enter DD/MM/YYYY hh:mm AM/PM", fontSize = 11.sp) }
        } else null,
        trailingIcon = {
            IconButton(onClick = { openDateTimePicker() }) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = "Pick Date & Time",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        singleLine = true,
        shape = healthFieldShape,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun AutofillTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    suggestions: List<String>,
    leadingIcon: ImageVector? = null,
    onSuggestionSelected: ((String) -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    var showAll by remember { mutableStateOf(false) }

    val filteredSuggestions = remember(value, suggestions, showAll) {
        if (showAll || value.isBlank()) {
            suggestions.take(40)
        } else {
            val query = value.trim()
            val startsWith = suggestions.filter { it.startsWith(query, ignoreCase = true) }
            val contains = suggestions.filter {
                !it.startsWith(query, ignoreCase = true) && it.contains(query, ignoreCase = true)
            }
            (startsWith + contains).take(25)
        }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                onValueChange(it)
                showAll = false
                expanded = it.isNotBlank()
            },
            label = { Text(label) },
            placeholder = if (placeholder.isNotEmpty()) {
                { Text(placeholder, fontSize = 13.sp) }
            } else null,
            leadingIcon = leadingIcon?.let { icon ->
                { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) }
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (value.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                onValueChange("")
                                showAll = true
                                expanded = suggestions.isNotEmpty()
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                    if (suggestions.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                showAll = !expanded || !showAll
                                expanded = !expanded
                            }
                        ) {
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Suggestions")
                        }
                    }
                }
            },
            singleLine = true,
            shape = healthFieldShape,
            modifier = Modifier.fillMaxWidth()
        )

        if (filteredSuggestions.isNotEmpty()) {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = {
                    expanded = false
                    showAll = false
                },
                properties = PopupProperties(focusable = false),
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .heightIn(max = 260.dp)
            ) {
                filteredSuggestions.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(item, fontSize = 13.sp) },
                        onClick = {
                            onValueChange(item)
                            onSuggestionSelected?.invoke(item)
                            expanded = false
                            showAll = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddOrEditPatientDialog(
    initialPatient: PatientProfile? = null,
    onDismiss: () -> Unit,
    onSave: (String, String, Long?) -> Unit
) {
    val context = LocalContext.current
    val dobFormat = remember {
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply { isLenient = false }
    }

    var name by remember { mutableStateOf(initialPatient?.name ?: "") }
    var relation by remember { mutableStateOf(initialPatient?.relation ?: "Child") }
    var dobText by remember {
        mutableStateOf(
            initialPatient?.dobTimestamp?.let { dobFormat.format(Date(it)) } ?: ""
        )
    }
    var dobTimestamp by remember { mutableStateOf(initialPatient?.dobTimestamp) }
    val relationOptions = listOf("Child", "Self", "Spouse", "Parent", "Other")

    val computedAge = remember(dobTimestamp, initialPatient) {
        calculateAgeLabel(dobTimestamp, initialPatient?.ageText ?: "")
    }

    fun openDobPicker() {
        val cal = Calendar.getInstance().apply {
            if (dobTimestamp != null) {
                timeInMillis = dobTimestamp!!
            }
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val picked = Calendar.getInstance().apply {
                    set(year, month, dayOfMonth, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                dobTimestamp = picked.timeInMillis
                dobText = dobFormat.format(picked.time)
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).apply {
            datePicker.maxDate = System.currentTimeMillis()
        }.show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initialPatient == null) "Add Patient Profile" else "Edit Patient Profile",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Patient Name *") },
                    placeholder = { Text("e.g. Aarav") },
                    singleLine = true,
                    shape = healthFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Relation:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    relationOptions.forEach { option ->
                        FilterChip(
                            selected = relation == option,
                            onClick = { relation = option },
                            label = { Text(option) }
                        )
                    }
                }

                OutlinedTextField(
                    value = dobText,
                    onValueChange = { input ->
                        dobText = input
                        dobTimestamp = try {
                            if (input.trim().length == 10) {
                                dobFormat.parse(input.trim())?.time?.takeIf { it <= System.currentTimeMillis() }
                            } else null
                        } catch (_: Exception) {
                            null
                        }
                    },
                    label = { Text("Date of Birth (dd/mm/yyyy)") },
                    placeholder = { Text("Tap calendar or type DD/MM/YYYY") },
                    trailingIcon = {
                        IconButton(onClick = { openDobPicker() }) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = "Pick Date of Birth",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    singleLine = true,
                    shape = healthFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )

                if (computedAge.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Calculated Age: $computedAge",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onSave(name.trim(), relation, dobTimestamp) }
            ) { Text(if (initialPatient == null) "Create Profile" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        shape = RoundedCornerShape(24.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEpisodeDialog(
    patientName: String,
    hospitalSuggestions: List<String>,
    doctorSuggestions: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, Boolean, String?, String?, Double?, Double?, SeverityStage, String?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var symptoms by remember { mutableStateOf("") }
    var startDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isStartDateValid by remember { mutableStateOf(true) }
    var hospitalVisited by remember { mutableStateOf(false) }
    var hospitalName by remember { mutableStateOf("") }
    var doctorName by remember { mutableStateOf("") }
    var heightText by remember { mutableStateOf("") }
    var weightText by remember { mutableStateOf("") }
    var selectedStage by remember { mutableStateOf(SeverityStage.MILD) }
    var stageRemarks by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Log Illness Episode", fontWeight = FontWeight.Bold)
                Text(
                    "For $patientName",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Issue / Diagnosis *") },
                    placeholder = { Text("e.g. Viral Fever, Cold & Cough") },
                    singleLine = true,
                    shape = healthFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = symptoms,
                    onValueChange = { symptoms = it },
                    label = { Text("Symptoms") },
                    placeholder = { Text("e.g. 101°F fever, mild cough") },
                    shape = healthFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )

                DateTimePickerField(
                    label = "Start Date & Time *",
                    timestamp = startDate,
                    onTimestampChange = { startDate = it },
                    onValidityChange = { isStartDateValid = it }
                )

                Text("Initial Severity Stage:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SeverityStage.entries.forEach { stage ->
                        val chipColor = when (stage) {
                            SeverityStage.MILD -> Color(0xFF16A34A)
                            SeverityStage.MEDIUM -> Color(0xFFD97706)
                            SeverityStage.STRONG -> Color(0xFFDC2626)
                        }
                        FilterChip(
                            selected = selectedStage == stage,
                            onClick = { selectedStage = stage },
                            label = { Text(stage.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = chipColor.copy(alpha = 0.16f),
                                selectedLabelColor = chipColor
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = stageRemarks,
                    onValueChange = { stageRemarks = it },
                    label = { Text("Stage Notes (Optional)") },
                    placeholder = { Text("e.g. Started evening, active & playful") },
                    singleLine = true,
                    shape = healthFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hospitalVisited, onCheckedChange = { hospitalVisited = it })
                    Text("Visited Hospital / Clinic?", fontSize = 14.sp)
                }

                if (hospitalVisited) {
                    AutofillTextField(
                        value = hospitalName,
                        onValueChange = { hospitalName = it },
                        label = "Hospital / Clinic",
                        placeholder = "Select or type hospital name",
                        suggestions = hospitalSuggestions,
                        leadingIcon = Icons.Default.LocalHospital
                    )
                    AutofillTextField(
                        value = doctorName,
                        onValueChange = { doctorName = it },
                        label = "Doctor Name",
                        placeholder = "Select or type doctor name",
                        suggestions = doctorSuggestions,
                        leadingIcon = Icons.Default.Person
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it },
                            label = { Text("Height (cm)") },
                            placeholder = { Text("e.g. 92.5") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = healthFieldShape,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = { Text("Weight (kg)") },
                            placeholder = { Text("e.g. 13.4") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = healthFieldShape,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && isStartDateValid,
                onClick = {
                    val parsedHeight = if (hospitalVisited) heightText.trim().toDoubleOrNull() else null
                    val parsedWeight = if (hospitalVisited) weightText.trim().toDoubleOrNull() else null
                    onSave(
                        title.trim(),
                        symptoms.trim(),
                        startDate,
                        hospitalVisited,
                        hospitalName.trim().ifBlank { null },
                        doctorName.trim().ifBlank { null },
                        parsedHeight,
                        parsedWeight,
                        selectedStage,
                        stageRemarks.trim().ifBlank { null }
                    )
                }
            ) { Text("Save Episode") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun EditEpisodeDialog(
    episodeDetails: EpisodeWithDetails,
    hospitalSuggestions: List<String>,
    doctorSuggestions: List<String>,
    onDismiss: () -> Unit,
    onSave: (IllnessEpisode) -> Unit
) {
    val episode = episodeDetails.episode
    var title by remember { mutableStateOf(episode.title) }
    var symptoms by remember { mutableStateOf(episode.symptoms) }
    var startDate by remember { mutableLongStateOf(episode.startDate) }
    var isStartDateValid by remember { mutableStateOf(true) }
    var isRecovered by remember { mutableStateOf(episode.endDate != null) }
    var recoveredDate by remember { mutableLongStateOf(episode.endDate ?: System.currentTimeMillis()) }
    var isRecoveredDateValid by remember { mutableStateOf(true) }
    var hospitalVisited by remember { mutableStateOf(episode.hospitalVisited) }
    var hospitalName by remember { mutableStateOf(episode.hospitalName ?: "") }
    var doctorName by remember { mutableStateOf(episode.doctorName ?: "") }
    var heightText by remember { mutableStateOf(episode.heightCm?.toString() ?: "") }
    var weightText by remember { mutableStateOf(episode.weightKg?.toString() ?: "") }

    val hasInvalidRange = isRecovered && recoveredDate < startDate

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Illness Episode", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Issue / Diagnosis *") },
                    singleLine = true,
                    shape = healthFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = symptoms,
                    onValueChange = { symptoms = it },
                    label = { Text("Symptoms") },
                    shape = healthFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )

                DateTimePickerField(
                    label = "Start Date & Time *",
                    timestamp = startDate,
                    onTimestampChange = { startDate = it },
                    onValidityChange = { isStartDateValid = it }
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isRecovered,
                        onCheckedChange = { checked ->
                            isRecovered = checked
                            if (checked && episode.endDate == null) {
                                recoveredDate = System.currentTimeMillis()
                                isRecoveredDateValid = true
                            }
                        }
                    )
                    Text("Recovered?", fontSize = 14.sp)
                }

                if (isRecovered) {
                    DateTimePickerField(
                        label = "Recovered Date & Time *",
                        timestamp = recoveredDate,
                        onTimestampChange = { recoveredDate = it },
                        onValidityChange = { isRecoveredDateValid = it }
                    )
                    if (hasInvalidRange) {
                        Text(
                            text = "Recovered date cannot be earlier than Start Date.",
                            color = Color(0xFFDC2626),
                            fontSize = 12.sp
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hospitalVisited, onCheckedChange = { hospitalVisited = it })
                    Text("Visited Hospital / Clinic?", fontSize = 14.sp)
                }

                if (hospitalVisited) {
                    AutofillTextField(
                        value = hospitalName,
                        onValueChange = { hospitalName = it },
                        label = "Hospital / Clinic",
                        placeholder = "Select or type hospital name",
                        suggestions = hospitalSuggestions,
                        leadingIcon = Icons.Default.LocalHospital
                    )
                    AutofillTextField(
                        value = doctorName,
                        onValueChange = { doctorName = it },
                        label = "Doctor Name",
                        placeholder = "Select or type doctor name",
                        suggestions = doctorSuggestions,
                        leadingIcon = Icons.Default.Person
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it },
                            label = { Text("Height (cm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = healthFieldShape,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = { Text("Weight (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = healthFieldShape,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && isStartDateValid && (!isRecovered || (isRecoveredDateValid && !hasInvalidRange)),
                onClick = {
                    val parsedHeight = if (hospitalVisited) heightText.trim().toDoubleOrNull() else null
                    val parsedWeight = if (hospitalVisited) weightText.trim().toDoubleOrNull() else null
                    onSave(
                        episode.copy(
                            title = title.trim(),
                            symptoms = symptoms.trim(),
                            startDate = startDate,
                            endDate = if (isRecovered) recoveredDate else null,
                            hospitalVisited = hospitalVisited,
                            hospitalName = if (hospitalVisited) hospitalName.trim().ifBlank { null } else null,
                            doctorName = if (hospitalVisited) doctorName.trim().ifBlank { null } else null,
                            heightCm = parsedHeight,
                            weightKg = parsedWeight
                        )
                    )
                }
            ) { Text("Save Changes") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun MarkRecoveredDialog(
    episodeDetails: EpisodeWithDetails,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val episode = episodeDetails.episode
    var recoveredDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isDateValid by remember { mutableStateOf(true) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val isBeforeStart = recoveredDate < episode.startDate

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Mark as Recovered", fontWeight = FontWeight.Bold)
                Text(
                    episode.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Started: ${dateFormat.format(Date(episode.startDate))}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                DateTimePickerField(
                    label = "Recovered Date & Time *",
                    timestamp = recoveredDate,
                    onTimestampChange = { recoveredDate = it },
                    onValidityChange = { isDateValid = it }
                )
                if (isBeforeStart) {
                    Text(
                        text = "Note: Selected time is earlier than Start Date. You can also adjust Start Date via Edit Episode.",
                        fontSize = 12.sp,
                        color = Color(0xFFD97706)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = isDateValid,
                onClick = { onConfirm(recoveredDate) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
            ) { Text("Save Recovery") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        shape = RoundedCornerShape(24.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddMedicationDialog(
    episodeId: Long,
    medicineSuggestions: List<String>,
    initialMedication: MedicationEntry? = null,
    onDismiss: () -> Unit,
    onSave: (MedicationEntry) -> Unit
) {
    val isEditing = initialMedication != null
    var medName by remember(initialMedication) { mutableStateOf(initialMedication?.medicineName ?: "") }
    var selectedForm by remember(initialMedication) { mutableStateOf(initialMedication?.form ?: MedForm.SYRUP) }
    var dosage by remember(initialMedication) { mutableStateOf(initialMedication?.dosageAmount ?: "5 ml") }
    var frequency by remember(initialMedication) { mutableStateOf(initialMedication?.frequency ?: "1-0-1") }
    var timing by remember(initialMedication) { mutableStateOf(initialMedication?.timingInstruction ?: "After food") }
    var durationDays by remember(initialMedication) { mutableStateOf((initialMedication?.durationDays ?: 5).toString()) }
    var startDate by remember(initialMedication) {
        mutableLongStateOf(initialMedication?.startDate ?: System.currentTimeMillis())
    }
    var isStartDateValid by remember { mutableStateOf(true) }

    val quickFrequencies = listOf("1-0-1", "1-1-1", "0-0-1", "1-0-0", "SOS")
    val quickTimings = listOf("After food", "Before food", "Anytime / SOS", "At bedtime")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isEditing) "Edit Pediatric Medicine" else "Add Pediatric Medicine",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MedForm.entries.forEach { form ->
                        FilterChip(
                            selected = selectedForm == form,
                            onClick = {
                                selectedForm = form
                                if (!isEditing || dosage.isBlank()) {
                                    dosage = if (form == MedForm.SYRUP) "5 ml" else "1 ${form.defaultUnit}"
                                }
                            },
                            label = { Text(form.label) }
                        )
                    }
                }

                AutofillTextField(
                    value = medName,
                    onValueChange = { medName = it },
                    label = "Medicine Name *",
                    placeholder = "Type or pick (e.g. Calpol, Ascoril)",
                    suggestions = medicineSuggestions,
                    leadingIcon = Icons.Default.Medication,
                    onSuggestionSelected = { picked ->
                        val lower = picked.lowercase()
                        val inferredForm = when {
                            lower.contains("drops") -> MedForm.DROPS
                            lower.contains("respule") -> MedForm.RESPULE
                            lower.contains("tablet") || lower.contains("capsule") -> MedForm.TABLET
                            lower.contains("ointment") || lower.contains("cream") -> MedForm.CREAM
                            lower.contains("syrup") || lower.contains("suspension") -> MedForm.SYRUP
                            lower.contains("spray") || lower.contains("sachet") -> MedForm.OTHER
                            else -> selectedForm
                        }
                        if (inferredForm != selectedForm) {
                            selectedForm = inferredForm
                            if (!isEditing) {
                                dosage = if (inferredForm == MedForm.SYRUP) "5 ml" else "1 ${inferredForm.defaultUnit}"
                            }
                        }
                    }
                )

                DateTimePickerField(
                    label = "Start Date & Time *",
                    timestamp = startDate,
                    onTimestampChange = { startDate = it },
                    onValidityChange = { isStartDateValid = it }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dosage,
                        onValueChange = { dosage = it },
                        label = { Text("Dosage") },
                        singleLine = true,
                        shape = healthFieldShape,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationDays,
                        onValueChange = { durationDays = it },
                        label = { Text("Days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = healthFieldShape,
                        modifier = Modifier.weight(0.7f)
                    )
                }

                OutlinedTextField(
                    value = frequency,
                    onValueChange = { frequency = it },
                    label = { Text("Frequency (e.g. 1-0-1, SOS)") },
                    singleLine = true,
                    shape = healthFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickFrequencies.forEach { freq ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            label = { Text(freq, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = timing,
                    onValueChange = { timing = it },
                    label = { Text("Timing Instruction") },
                    singleLine = true,
                    shape = healthFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickTimings.forEach { t ->
                        FilterChip(
                            selected = timing == t,
                            onClick = { timing = t },
                            label = { Text(t, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = medName.isNotBlank() && isStartDateValid,
                onClick = {
                    val days = durationDays.trim().toIntOrNull()?.coerceAtLeast(1) ?: 3
                    val computedEnd = startDate + (days * 86_400_000L)
                    onSave(
                        MedicationEntry(
                            medId = initialMedication?.medId ?: 0L,
                            episodeId = initialMedication?.episodeId ?: episodeId,
                            medicineName = medName.trim(),
                            form = selectedForm,
                            dosageAmount = dosage.trim(),
                            frequency = frequency.trim(),
                            timingInstruction = timing.trim(),
                            durationDays = days,
                            startDate = startDate,
                            endDate = computedEnd
                        )
                    )
                }
            ) { Text(if (isEditing) "Save Changes" else "Add Medicine") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        shape = RoundedCornerShape(24.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChangeStageDialog(
    onDismiss: () -> Unit,
    onConfirm: (SeverityStage, Long, String?) -> Unit
) {
    var selectedStage by remember { mutableStateOf(SeverityStage.MEDIUM) }
    var transitionDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isDateValid by remember { mutableStateOf(true) }
    var remarks by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Severity Stage", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SeverityStage.entries.forEach { stage ->
                        val chipColor = when (stage) {
                            SeverityStage.MILD -> Color(0xFF16A34A)
                            SeverityStage.MEDIUM -> Color(0xFFD97706)
                            SeverityStage.STRONG -> Color(0xFFDC2626)
                        }
                        FilterChip(
                            selected = selectedStage == stage,
                            onClick = { selectedStage = stage },
                            label = { Text(stage.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = chipColor.copy(alpha = 0.16f),
                                selectedLabelColor = chipColor
                            )
                        )
                    }
                }
                DateTimePickerField(
                    label = "Stage Change Date & Time *",
                    timestamp = transitionDate,
                    onTimestampChange = { transitionDate = it },
                    onValidityChange = { isDateValid = it }
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks (e.g. Fever reduced to 99°F)") },
                    shape = healthFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = isDateValid,
                onClick = { onConfirm(selectedStage, transitionDate, remarks.trim().ifBlank { null }) }
            ) { Text("Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        shape = RoundedCornerShape(24.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditStageDialog(
    stageLog: IllnessStageLog,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (IllnessStageLog) -> Unit,
    onDelete: (IllnessStageLog) -> Unit
) {
    var selectedStage by remember { mutableStateOf(stageLog.stage) }
    var fromDate by remember { mutableLongStateOf(stageLog.fromTimestamp) }
    var isFromValid by remember { mutableStateOf(true) }
    var hasEndDate by remember { mutableStateOf(stageLog.toTimestamp != null) }
    var toDate by remember { mutableLongStateOf(stageLog.toTimestamp ?: System.currentTimeMillis()) }
    var isToValid by remember { mutableStateOf(true) }
    var remarks by remember { mutableStateOf(stageLog.remarks ?: "") }

    val hasInvalidRange = hasEndDate && toDate < fromDate

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Severity Stage", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SeverityStage.entries.forEach { stage ->
                        val chipColor = when (stage) {
                            SeverityStage.MILD -> Color(0xFF16A34A)
                            SeverityStage.MEDIUM -> Color(0xFFD97706)
                            SeverityStage.STRONG -> Color(0xFFDC2626)
                        }
                        FilterChip(
                            selected = selectedStage == stage,
                            onClick = { selectedStage = stage },
                            label = { Text(stage.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = chipColor.copy(alpha = 0.16f),
                                selectedLabelColor = chipColor
                            )
                        )
                    }
                }

                DateTimePickerField(
                    label = "From Date & Time *",
                    timestamp = fromDate,
                    onTimestampChange = { fromDate = it },
                    onValidityChange = { isFromValid = it }
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = hasEndDate,
                        onCheckedChange = { checked ->
                            hasEndDate = checked
                            if (checked && stageLog.toTimestamp == null) {
                                toDate = System.currentTimeMillis()
                                isToValid = true
                            }
                        }
                    )
                    Text("Stage Ended (uncheck for Ongoing)", fontSize = 13.sp)
                }

                if (hasEndDate) {
                    DateTimePickerField(
                        label = "To Date & Time *",
                        timestamp = toDate,
                        onTimestampChange = { toDate = it },
                        onValidityChange = { isToValid = it }
                    )
                    if (hasInvalidRange) {
                        Text(
                            text = "End date cannot be earlier than From date.",
                            color = Color(0xFFDC2626),
                            fontSize = 12.sp
                        )
                    }
                }

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks (Optional)") },
                    shape = healthFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = isFromValid && (!hasEndDate || (isToValid && !hasInvalidRange)),
                onClick = {
                    onSave(
                        stageLog.copy(
                            stage = selectedStage,
                            fromTimestamp = fromDate,
                            toTimestamp = if (hasEndDate) toDate else null,
                            remarks = remarks.trim().ifBlank { null }
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (canDelete) {
                    TextButton(onClick = { onDelete(stageLog) }) {
                        Text("Delete", color = Color(0xFFDC2626))
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message, fontSize = 14.sp) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
            ) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        shape = RoundedCornerShape(24.dp)
    )
}
