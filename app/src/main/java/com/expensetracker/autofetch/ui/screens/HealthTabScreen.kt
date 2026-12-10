package com.expensetracker.autofetch.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.expensetracker.autofetch.model.EpisodeWithDetails
import com.expensetracker.autofetch.model.IllnessEpisode
import com.expensetracker.autofetch.model.IllnessStageLog
import com.expensetracker.autofetch.model.MedicationEntry
import com.expensetracker.autofetch.model.PatientProfile
import com.expensetracker.autofetch.model.SeverityStage
import com.expensetracker.autofetch.model.calculateAgeLabel
import com.expensetracker.autofetch.ui.viewmodel.HealthViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val avatarColors = listOf(
    Color(0xFF4F46E5),
    Color(0xFF0EA5E9),
    Color(0xFF10B981),
    Color(0xFFF59E0B),
    Color(0xFFEC4899),
    Color(0xFF8B5CF6)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthTabScreen(
    viewModel: HealthViewModel,
    profileRefreshKey: Int = 0,
    onOpenMenu: () -> Unit = {}
) {
    val patients by viewModel.allPatients.collectAsState()
    val allEpisodes by viewModel.allEpisodes.collectAsState()
    val selectedPatientId by viewModel.selectedPatientId.collectAsState()
    val hospitalSuggestions by viewModel.hospitalSuggestions.collectAsState()
    val doctorSuggestions by viewModel.doctorSuggestions.collectAsState()
    val medicineSuggestions by viewModel.medicineSuggestions.collectAsState()

    val selectedPatient = remember(patients, selectedPatientId) {
        patients.firstOrNull { it.patientId == selectedPatientId }
    }

    var showAddPatientDialog by remember { mutableStateOf(false) }
    var editingPatient by remember { mutableStateOf<PatientProfile?>(null) }
    var deletingPatient by remember { mutableStateOf<PatientProfile?>(null) }

    if (selectedPatient == null) {
        PatientProfilesHub(
            patients = patients,
            allEpisodes = allEpisodes,
            profileRefreshKey = profileRefreshKey,
            onOpenMenu = onOpenMenu,
            onSelectPatient = { viewModel.selectPatient(it.patientId) },
            onAddPatient = { showAddPatientDialog = true },
            onEditPatient = { editingPatient = it },
            onDeletePatient = { deletingPatient = it }
        )
    } else {
        BackHandler {
            viewModel.selectPatient(null)
        }
        val patientEpisodes = remember(allEpisodes, selectedPatient.patientId) {
            allEpisodes.filter { it.episode.patientId == selectedPatient.patientId }
        }
        PatientHealthDetailScreen(
            patient = selectedPatient,
            episodes = patientEpisodes,
            hospitalSuggestions = hospitalSuggestions,
            doctorSuggestions = doctorSuggestions,
            medicineSuggestions = medicineSuggestions,
            onBack = { viewModel.selectPatient(null) },
            onAddEpisode = { title, symptoms, startDate, hospitalVisited, hospital, doctor, heightCm, weightKg, stage, remarks ->
                viewModel.addNewEpisode(
                    patientId = selectedPatient.patientId,
                    title = title,
                    symptoms = symptoms,
                    startDate = startDate,
                    hospitalVisited = hospitalVisited,
                    hospitalName = hospital,
                    doctorName = doctor,
                    heightCm = heightCm,
                    weightKg = weightKg,
                    initialStage = stage,
                    stageRemarks = remarks
                )
            },
            onUpdateEpisode = { original, updated ->
                viewModel.updateEpisodeDetails(original, updated)
            },
            onAddMedication = { viewModel.addMedication(it) },
            onUpdateMedication = { viewModel.updateMedication(it) },
            onDeleteMedication = { viewModel.deleteMedication(it) },
            onTransitionStage = { ep, stage, transitionTime, remarks ->
                viewModel.transitionStage(ep, stage, transitionTime, remarks)
            },
            onUpdateStage = { stageLog -> viewModel.updateStage(stageLog) },
            onDeleteStage = { stageLog -> viewModel.deleteStage(stageLog) },
            onMarkRecovered = { ep, recoveredTime -> viewModel.markEpisodeRecovered(ep, recoveredTime) },
            onDeleteEpisode = { viewModel.deleteEpisode(it) }
        )
    }

    if (showAddPatientDialog) {
        AddOrEditPatientDialog(
            onDismiss = { showAddPatientDialog = false },
            onSave = { name, relation, dobTimestamp ->
                viewModel.addPatient(name, relation, dobTimestamp)
                showAddPatientDialog = false
            }
        )
    }

    editingPatient?.let { patient ->
        AddOrEditPatientDialog(
            initialPatient = patient,
            onDismiss = { editingPatient = null },
            onSave = { name, relation, dobTimestamp ->
                viewModel.updatePatient(
                    patient.copy(
                        name = name,
                        relation = relation,
                        dobTimestamp = dobTimestamp
                    )
                )
                editingPatient = null
            }
        )
    }

    deletingPatient?.let { patient ->
        ConfirmDeleteDialog(
            title = "Delete Patient Profile?",
            message = "This will permanently remove ${patient.name} and all their logged illness episodes and medications.",
            onDismiss = { deletingPatient = null },
            onConfirm = {
                viewModel.deletePatient(patient)
                deletingPatient = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PatientProfilesHub(
    patients: List<PatientProfile>,
    allEpisodes: List<EpisodeWithDetails>,
    profileRefreshKey: Int,
    onOpenMenu: () -> Unit,
    onSelectPatient: (PatientProfile) -> Unit,
    onAddPatient: () -> Unit,
    onEditPatient: (PatientProfile) -> Unit,
    onDeletePatient: (PatientProfile) -> Unit
) {
    val totalActiveCount = remember(allEpisodes) {
        allEpisodes.count { it.episode.endDate == null }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(top = 0.dp),
                navigationIcon = {
                    IconButton(onClick = onOpenMenu) {
                        ProfileMenuAvatar(
                            profileRefreshKey = profileRefreshKey,
                            size = 34.dp
                        )
                    }
                },
                title = {
                    Text(
                        "Kids & Family Health",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddPatient,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                icon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                text = { Text("Add Profile", fontWeight = FontWeight.SemiBold) }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF4F46E5), Color(0xFF0EA5E9))
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Family Health Profiles",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (patients.isEmpty()) {
                                        "Create a profile for each child or family member to track illnesses & medicines."
                                    } else {
                                        "${patients.size} ${if (patients.size == 1) "profile" else "profiles"} • " +
                                            if (totalActiveCount > 0) "$totalActiveCount active episode(s)" else "Everyone healthy"
                                    },
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = 13.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.HealthAndSafety,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (patients.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MedicalServices,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "No Patient Profiles Yet",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Add a patient profile first (e.g., child or family member), then log fever stages, doctor visits, and pediatric meds inside their profile.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = onAddPatient) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add Patient Profile")
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(patients, key = { _, p -> p.patientId }) { index, patient ->
                    val patientEps = allEpisodes.filter { it.episode.patientId == patient.patientId }
                    val activeCount = patientEps.count { it.episode.endDate == null }
                    val totalCount = patientEps.size
                    val avatarColor = avatarColors[index % avatarColors.size]
                    val initials = patient.name
                        .split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .joinToString("") { it.first().uppercase() }
                        .ifEmpty { "P" }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPatient(patient) },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        border = if (activeCount > 0) {
                            BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.35f))
                        } else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(avatarColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = avatarColor
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = patient.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val ageLabel = calculateAgeLabel(patient.dobTimestamp, patient.ageText)
                                val meta = buildString {
                                    append(patient.relation)
                                    if (ageLabel.isNotBlank()) {
                                        append(" • ")
                                        append(ageLabel)
                                    }
                                    append(" • ")
                                    append("$totalCount ${if (totalCount == 1) "record" else "records"}")
                                }
                                Text(
                                    text = meta,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (activeCount > 0) {
                                        Color(0xFFFEE2E2)
                                    } else {
                                        Color(0xFFD1FAE5)
                                    }
                                ) {
                                    Text(
                                        text = if (activeCount > 0) "$activeCount Active Illness" else "Healthy",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (activeCount > 0) Color(0xFFB91C1C) else Color(0xFF047857)
                                    )
                                }
                            }

                            IconButton(
                                onClick = { onEditPatient(patient) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Profile",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeletePatient(patient) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete Profile",
                                    tint = Color(0xFFEF4444).copy(alpha = 0.75f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open Profile",
                                tint = MaterialTheme.colorScheme.primary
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
private fun PatientHealthDetailScreen(
    patient: PatientProfile,
    episodes: List<EpisodeWithDetails>,
    hospitalSuggestions: List<String>,
    doctorSuggestions: List<String>,
    medicineSuggestions: List<String>,
    onBack: () -> Unit,
    onAddEpisode: (String, String, Long, Boolean, String?, String?, Double?, Double?, SeverityStage, String?) -> Unit,
    onUpdateEpisode: (EpisodeWithDetails, IllnessEpisode) -> Unit,
    onAddMedication: (MedicationEntry) -> Unit,
    onUpdateMedication: (MedicationEntry) -> Unit,
    onDeleteMedication: (MedicationEntry) -> Unit,
    onTransitionStage: (EpisodeWithDetails, SeverityStage, Long, String?) -> Unit,
    onUpdateStage: (IllnessStageLog) -> Unit,
    onDeleteStage: (IllnessStageLog) -> Unit,
    onMarkRecovered: (EpisodeWithDetails, Long) -> Unit,
    onDeleteEpisode: (IllnessEpisode) -> Unit
) {
    var showAddEpisodeDialog by remember { mutableStateOf(false) }
    var editingEpisode by remember { mutableStateOf<EpisodeWithDetails?>(null) }
    var recoveringEpisode by remember { mutableStateOf<EpisodeWithDetails?>(null) }
    var editingStagePair by remember { mutableStateOf<Pair<EpisodeWithDetails, IllnessStageLog>?>(null) }
    var deletingStage by remember { mutableStateOf<IllnessStageLog?>(null) }
    var selectedEpisodeForMed by remember { mutableStateOf<EpisodeWithDetails?>(null) }
    var editingMedication by remember { mutableStateOf<MedicationEntry?>(null) }
    var deletingMedication by remember { mutableStateOf<MedicationEntry?>(null) }
    var selectedEpisodeForStage by remember { mutableStateOf<EpisodeWithDetails?>(null) }
    var deletingEpisode by remember { mutableStateOf<IllnessEpisode?>(null) }
    var statusFilter by remember { mutableStateOf("All") } // "All", "Active", "Recovered"

    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    val shortDateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val activeCount = remember(episodes) { episodes.count { it.episode.endDate == null } }
    val recoveredCount = remember(episodes) { episodes.count { it.episode.endDate != null } }
    val ageLabel = remember(patient) { calculateAgeLabel(patient.dobTimestamp, patient.ageText) }
    val latestHeight = remember(episodes) { episodes.firstOrNull { it.episode.heightCm != null }?.episode?.heightCm }
    val latestWeight = remember(episodes) { episodes.firstOrNull { it.episode.weightKg != null }?.episode?.weightKg }

    val filteredEpisodes = remember(episodes, statusFilter) {
        when (statusFilter) {
            "Active" -> episodes.filter { it.episode.endDate == null }
            "Recovered" -> episodes.filter { it.episode.endDate != null }
            else -> episodes
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(top = 0.dp),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Profiles"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = patient.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        val subtitle = buildString {
                            append(patient.relation)
                            if (ageLabel.isNotBlank()) {
                                append(" • ")
                                append(ageLabel)
                            }
                            if (latestWeight != null || latestHeight != null) {
                                append(" • ")
                                val vitals = listOfNotNull(
                                    latestHeight?.let { "${formatVital(it)} cm" },
                                    latestWeight?.let { "${formatVital(it)} kg" }
                                ).joinToString(" / ")
                                append(vitals)
                            }
                        }
                        Text(
                            text = subtitle,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddEpisodeDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Log Illness", fontWeight = FontWeight.SemiBold) }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Summary & Filter bar
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SummaryCountBadge(
                                    label = "Active",
                                    count = activeCount,
                                    bgColor = Color(0xFFFEE2E2),
                                    textColor = Color(0xFFB91C1C)
                                )
                                SummaryCountBadge(
                                    label = "Recovered",
                                    count = recoveredCount,
                                    bgColor = Color(0xFFD1FAE5),
                                    textColor = Color(0xFF047857)
                                )
                            }
                            Text(
                                text = "${episodes.size} total",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("All", "Active", "Recovered").forEach { filter ->
                                FilterChip(
                                    selected = statusFilter == filter,
                                    onClick = { statusFilter = filter },
                                    label = { Text(filter, fontSize = 12.sp) }
                                )
                            }
                        }
                    }
                }
            }

            if (filteredEpisodes.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.MedicalServices,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (episodes.isEmpty()) {
                                    "No illness records for ${patient.name}"
                                } else {
                                    "No $statusFilter episodes"
                                },
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap \"Log Illness\" to record symptoms, hospital/doctor visits, severity stages, and pediatric medicines.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredEpisodes, key = { it.episode.episodeId }) { item ->
                    EpisodeDetailCard(
                        item = item,
                        dateFormat = dateFormat,
                        shortDateFormat = shortDateFormat,
                        onAddMed = { selectedEpisodeForMed = item },
                        onChangeStage = { selectedEpisodeForStage = item },
                        onEditStage = { stageLog -> editingStagePair = item to stageLog },
                        onDeleteStage = { stageLog -> deletingStage = stageLog },
                        onEditEpisode = { editingEpisode = item },
                        onMarkRecovered = { recoveringEpisode = item },
                        onDeleteEpisode = { deletingEpisode = item.episode },
                        onEditMedication = { med -> editingMedication = med },
                        onDeleteMedication = { med -> deletingMedication = med }
                    )
                }
            }
        }
    }

    if (showAddEpisodeDialog) {
        AddEpisodeDialog(
            patientName = patient.name,
            hospitalSuggestions = hospitalSuggestions,
            doctorSuggestions = doctorSuggestions,
            onDismiss = { showAddEpisodeDialog = false },
            onSave = { title, symptoms, startDate, hospitalVisited, hospital, doctor, heightCm, weightKg, stage, remarks ->
                onAddEpisode(title, symptoms, startDate, hospitalVisited, hospital, doctor, heightCm, weightKg, stage, remarks)
                showAddEpisodeDialog = false
            }
        )
    }

    editingEpisode?.let { episodeDetails ->
        EditEpisodeDialog(
            episodeDetails = episodeDetails,
            hospitalSuggestions = hospitalSuggestions,
            doctorSuggestions = doctorSuggestions,
            onDismiss = { editingEpisode = null },
            onSave = { updatedEpisode ->
                onUpdateEpisode(episodeDetails, updatedEpisode)
                editingEpisode = null
            }
        )
    }

    recoveringEpisode?.let { episodeDetails ->
        MarkRecoveredDialog(
            episodeDetails = episodeDetails,
            onDismiss = { recoveringEpisode = null },
            onConfirm = { recoveredDate ->
                onMarkRecovered(episodeDetails, recoveredDate)
                recoveringEpisode = null
            }
        )
    }

    selectedEpisodeForMed?.let { episodeDetails ->
        AddMedicationDialog(
            episodeId = episodeDetails.episode.episodeId,
            medicineSuggestions = medicineSuggestions,
            onDismiss = { selectedEpisodeForMed = null },
            onSave = { med ->
                onAddMedication(med)
                selectedEpisodeForMed = null
            }
        )
    }

    editingMedication?.let { med ->
        AddMedicationDialog(
            episodeId = med.episodeId,
            medicineSuggestions = medicineSuggestions,
            initialMedication = med,
            onDismiss = { editingMedication = null },
            onSave = { updatedMed ->
                onUpdateMedication(updatedMed)
                editingMedication = null
            }
        )
    }

    deletingMedication?.let { med ->
        ConfirmDeleteDialog(
            title = "Delete Medication?",
            message = "Remove \"${med.medicineName}\" from this illness record?",
            onDismiss = { deletingMedication = null },
            onConfirm = {
                onDeleteMedication(med)
                deletingMedication = null
            }
        )
    }

    selectedEpisodeForStage?.let { episodeDetails ->
        ChangeStageDialog(
            onDismiss = { selectedEpisodeForStage = null },
            onConfirm = { newStage, transitionTime, remarks ->
                onTransitionStage(episodeDetails, newStage, transitionTime, remarks)
                selectedEpisodeForStage = null
            }
        )
    }

    editingStagePair?.let { (episodeDetails, stageLog) ->
        EditStageDialog(
            stageLog = stageLog,
            canDelete = episodeDetails.stages.size > 1,
            onDismiss = { editingStagePair = null },
            onSave = { updatedStage ->
                onUpdateStage(updatedStage)
                editingStagePair = null
            },
            onDelete = { toDelete ->
                onDeleteStage(toDelete)
                editingStagePair = null
            }
        )
    }

    deletingStage?.let { stageLog ->
        ConfirmDeleteDialog(
            title = "Delete Severity Stage?",
            message = "Delete this ${stageLog.stage.label} stage entry?",
            onDismiss = { deletingStage = null },
            onConfirm = {
                onDeleteStage(stageLog)
                deletingStage = null
            }
        )
    }

    deletingEpisode?.let { ep ->
        ConfirmDeleteDialog(
            title = "Delete Illness Record?",
            message = "Delete \"${ep.title}\" along with its severity stages and medications?",
            onDismiss = { deletingEpisode = null },
            onConfirm = {
                onDeleteEpisode(ep)
                deletingEpisode = null
            }
        )
    }
}

@Composable
private fun SummaryCountBadge(
    label: String,
    count: Int,
    bgColor: Color,
    textColor: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor
    ) {
        Text(
            text = "$count $label",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor
        )
    }
}

@Composable
private fun EpisodeDetailCard(
    item: EpisodeWithDetails,
    dateFormat: SimpleDateFormat,
    shortDateFormat: SimpleDateFormat,
    onAddMed: () -> Unit,
    onChangeStage: () -> Unit,
    onEditStage: (IllnessStageLog) -> Unit,
    onDeleteStage: (IllnessStageLog) -> Unit,
    onEditEpisode: () -> Unit,
    onMarkRecovered: () -> Unit,
    onDeleteEpisode: () -> Unit,
    onEditMedication: (MedicationEntry) -> Unit,
    onDeleteMedication: (MedicationEntry) -> Unit
) {
    val isOngoing = item.episode.endDate == null
    val sortedStages = remember(item.stages) {
        item.stages.sortedBy { it.fromTimestamp }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = if (isOngoing) {
            BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.35f))
        } else {
            BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.25f))
        }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.episode.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val dateRangeText = if (item.episode.endDate != null) {
                        "Started ${shortDateFormat.format(Date(item.episode.startDate))} • Recovered ${shortDateFormat.format(Date(item.episode.endDate))}"
                    } else {
                        "Started ${dateFormat.format(Date(item.episode.startDate))}"
                    }
                    Text(
                        text = dateRangeText,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isOngoing) Color(0xFFFEE2E2) else Color(0xFFD1FAE5)
                ) {
                    Text(
                        text = if (isOngoing) "Active" else "Recovered",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isOngoing) Color(0xFFB91C1C) else Color(0xFF047857)
                    )
                }

                IconButton(
                    onClick = onEditEpisode,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Episode",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onDeleteEpisode,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Episode",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (item.episode.symptoms.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Symptoms: ${item.episode.symptoms}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (item.episode.hospitalVisited) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalHospital,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = buildString {
                                    append(item.episode.hospitalName ?: "Clinic / Hospital")
                                    if (!item.episode.doctorName.isNullOrBlank()) {
                                        append(" • Dr. ${item.episode.doctorName}")
                                    }
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (item.episode.heightCm != null || item.episode.weightKg != null) {
                                val vitalsText = listOfNotNull(
                                    item.episode.heightCm?.let { "Height: ${formatVital(it)} cm" },
                                    item.episode.weightKg?.let { "Weight: ${formatVital(it)} kg" }
                                ).joinToString(" • ")
                                Text(
                                    text = vitalsText,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            )

            // Stages Timeline
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Severity Stages",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tap a stage to edit dates",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            sortedStages.forEachIndexed { idx, stage ->
                StageTimelineItem(
                    stage = stage,
                    showConnector = idx < sortedStages.lastIndex,
                    onEdit = { onEditStage(stage) },
                    onDelete = if (sortedStages.size > 1) {
                        { onDeleteStage(stage) }
                    } else {
                        null
                    }
                ) { dateFormat.format(Date(it)) }
            }

            // Medications List
            if (item.medications.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Medications (${item.medications.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                item.medications.forEach { med ->
                    MedicationCard(
                        med = med,
                        onEdit = { onEditMedication(med) },
                        onDelete = { onDeleteMedication(med) }
                    )
                }
            }

            // Quick Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAddMed,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Medication, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+ Med", fontSize = 12.sp)
                }
                if (isOngoing) {
                    OutlinedButton(
                        onClick = onChangeStage,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Stage", fontSize = 12.sp)
                    }
                    Button(
                        onClick = onMarkRecovered,
                        modifier = Modifier.weight(1.1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Recovered", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun StageTimelineItem(
    stage: IllnessStageLog,
    showConnector: Boolean = false,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    formatTime: (Long) -> String
) {
    val stageColor = when (stage.stage) {
        SeverityStage.MILD -> Color(0xFF16A34A)
        SeverityStage.MEDIUM -> Color(0xFFD97706)
        SeverityStage.STRONG -> Color(0xFFDC2626)
    }
    val endText = stage.toTimestamp?.let { formatTime(it) } ?: "Ongoing"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .let { mod -> if (onEdit != null) mod.clickable(onClick = onEdit) else mod }
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(stageColor)
            )
            if (showConnector) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(18.dp)
                        .background(stageColor.copy(alpha = 0.25f))
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = stageColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = stage.stage.label,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = stageColor
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${formatTime(stage.fromTimestamp)} → $endText",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (onEdit != null) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Stage",
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete Stage",
                                tint = Color(0xFFEF4444).copy(alpha = 0.75f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
            if (!stage.remarks.isNullOrBlank()) {
                Text(
                    text = stage.remarks,
                    modifier = Modifier.padding(top = 2.dp),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MedicationCard(
    med: MedicationEntry,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = med.medicineName,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${med.dosageAmount} • ${med.frequency} • ${med.timingInstruction} • ${med.durationDays}d",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = med.form.label,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            if (onEdit != null) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Medication",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Medication",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

private fun formatVital(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}

