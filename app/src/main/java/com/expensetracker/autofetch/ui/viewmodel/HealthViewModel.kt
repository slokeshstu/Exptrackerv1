package com.expensetracker.autofetch.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.expensetracker.autofetch.data.local.MedicalDao
import com.expensetracker.autofetch.model.EpisodeWithDetails
import com.expensetracker.autofetch.model.HealthSuggestions
import com.expensetracker.autofetch.model.IllnessEpisode
import com.expensetracker.autofetch.model.IllnessStageLog
import com.expensetracker.autofetch.model.MedicationEntry
import com.expensetracker.autofetch.model.PatientProfile
import com.expensetracker.autofetch.model.SeverityStage
import com.expensetracker.autofetch.model.calculateAgeLabel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HealthViewModel(private val dao: MedicalDao) : ViewModel() {

    val allPatients: StateFlow<List<PatientProfile>> = dao.getAllPatients()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allEpisodes: StateFlow<List<EpisodeWithDetails>> = dao.getAllEpisodesWithDetails()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedPatientId = MutableStateFlow<Long?>(null)
    val selectedPatientId: StateFlow<Long?> = _selectedPatientId.asStateFlow()

    val hospitalSuggestions: StateFlow<List<String>> = allEpisodes.map { episodes ->
        val history = episodes
            .mapNotNull { it.episode.hospitalName?.trim()?.takeIf { name -> name.isNotBlank() } }
        mergeUniqueIgnoreCase(history, HealthSuggestions.famousPediatricHospitals)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        HealthSuggestions.famousPediatricHospitals
    )

    val doctorSuggestions: StateFlow<List<String>> = allEpisodes.map { episodes ->
        val history = episodes
            .mapNotNull { it.episode.doctorName?.trim()?.takeIf { name -> name.isNotBlank() } }
        mergeUniqueIgnoreCase(history, emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val medicineSuggestions: StateFlow<List<String>> = allEpisodes.map { episodes ->
        val history = episodes
            .flatMap { it.medications }
            .map { it.medicineName.trim() }
            .filter { it.isNotBlank() }
        mergeUniqueIgnoreCase(history, HealthSuggestions.commonPediatricMedicines)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        HealthSuggestions.commonPediatricMedicines
    )

    init {
        viewModelScope.launch {
            // Preserve any episodes created before multi-patient support (v7 -> v8)
            val orphans = dao.countOrphanEpisodes()
            if (orphans > 0) {
                val existingPatients = dao.getAllPatients().first()
                val targetId = if (existingPatients.isNotEmpty()) {
                    existingPatients.first().patientId
                } else {
                    dao.insertPatient(
                        PatientProfile(
                            name = "Default Profile",
                            relation = "Child",
                            ageText = ""
                        )
                    )
                }
                dao.assignOrphanEpisodesToPatient(targetId)
            }
        }
    }

    fun selectPatient(patientId: Long?) {
        _selectedPatientId.value = patientId
    }

    fun addPatient(
        name: String,
        relation: String,
        dobTimestamp: Long?,
        openAfterAdd: Boolean = true
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val newId = dao.insertPatient(
                PatientProfile(
                    name = cleanName,
                    relation = relation.ifBlank { "Child" },
                    ageText = calculateAgeLabel(dobTimestamp),
                    dobTimestamp = dobTimestamp
                )
            )
            if (dao.countOrphanEpisodes() > 0) {
                dao.assignOrphanEpisodesToPatient(newId)
            }
            if (openAfterAdd) {
                _selectedPatientId.value = newId
            }
        }
    }

    fun updatePatient(patient: PatientProfile) {
        if (patient.name.isBlank()) return
        viewModelScope.launch {
            dao.updatePatient(
                patient.copy(
                    name = patient.name.trim(),
                    ageText = calculateAgeLabel(patient.dobTimestamp, patient.ageText)
                )
            )
        }
    }

    fun deletePatient(patient: PatientProfile) {
        viewModelScope.launch {
            if (_selectedPatientId.value == patient.patientId) {
                _selectedPatientId.value = null
            }
            dao.deleteEpisodesForPatient(patient.patientId)
            dao.deletePatient(patient)
        }
    }

    fun addNewEpisode(
        patientId: Long,
        title: String,
        symptoms: String,
        startDate: Long,
        hospitalVisited: Boolean,
        hospitalName: String?,
        doctorName: String?,
        heightCm: Double?,
        weightKg: Double?,
        initialStage: SeverityStage,
        stageRemarks: String?
    ) {
        viewModelScope.launch {
            val newId = dao.insertEpisode(
                IllnessEpisode(
                    patientId = patientId,
                    title = title,
                    symptoms = symptoms,
                    startDate = startDate,
                    hospitalVisited = hospitalVisited,
                    hospitalName = hospitalName,
                    doctorName = doctorName,
                    heightCm = heightCm,
                    weightKg = weightKg
                )
            )
            dao.insertStage(
                IllnessStageLog(
                    episodeId = newId,
                    stage = initialStage,
                    fromTimestamp = startDate,
                    remarks = stageRemarks
                )
            )
        }
    }

    fun updateEpisodeDetails(
        original: EpisodeWithDetails,
        updatedEpisode: IllnessEpisode
    ) {
        viewModelScope.launch {
            dao.updateEpisode(updatedEpisode)

            val oldStart = original.episode.startDate
            val newStart = updatedEpisode.startDate
            if (oldStart != newStart) {
                val earliestStage = original.stages.minByOrNull { it.fromTimestamp }
                if (earliestStage != null &&
                    earliestStage.fromTimestamp == oldStart &&
                    (earliestStage.toTimestamp == null || newStart <= earliestStage.toTimestamp)
                ) {
                    dao.updateStage(earliestStage.copy(fromTimestamp = newStart))
                }
            }

            val oldEnd = original.episode.endDate
            val newEnd = updatedEpisode.endDate
            if (oldEnd == null && newEnd != null) {
                original.stages.find { it.toTimestamp == null }?.let { activeStage ->
                    dao.updateStage(activeStage.copy(toTimestamp = newEnd))
                }
            } else if (oldEnd != null && newEnd == null) {
                val latestStage = original.stages.maxByOrNull { it.fromTimestamp }
                if (latestStage != null && latestStage.toTimestamp == oldEnd) {
                    dao.updateStage(latestStage.copy(toTimestamp = null))
                }
            } else if (oldEnd != null && newEnd != null && oldEnd != newEnd) {
                val latestStage = original.stages.maxByOrNull { it.fromTimestamp }
                if (latestStage != null && latestStage.toTimestamp == oldEnd && newEnd >= latestStage.fromTimestamp) {
                    dao.updateStage(latestStage.copy(toTimestamp = newEnd))
                }
            }
        }
    }

    fun transitionStage(
        episodeDetails: EpisodeWithDetails,
        newStage: SeverityStage,
        transitionTimestamp: Long,
        remarks: String?
    ) {
        viewModelScope.launch {
            episodeDetails.stages.find { it.toTimestamp == null }?.let { activeStage ->
                dao.updateStage(activeStage.copy(toTimestamp = transitionTimestamp))
            }
            dao.insertStage(
                IllnessStageLog(
                    episodeId = episodeDetails.episode.episodeId,
                    stage = newStage,
                    fromTimestamp = transitionTimestamp,
                    remarks = remarks
                )
            )
        }
    }

    fun updateStage(stage: IllnessStageLog) {
        viewModelScope.launch { dao.updateStage(stage) }
    }

    fun deleteStage(stage: IllnessStageLog) {
        viewModelScope.launch { dao.deleteStage(stage) }
    }

    fun addMedication(med: MedicationEntry) {
        viewModelScope.launch { dao.insertMedication(med) }
    }

    fun updateMedication(med: MedicationEntry) {
        viewModelScope.launch { dao.updateMedication(med) }
    }

    fun deleteMedication(med: MedicationEntry) {
        viewModelScope.launch { dao.deleteMedication(med) }
    }

    fun markEpisodeRecovered(episodeDetails: EpisodeWithDetails, recoveredTimestamp: Long) {
        viewModelScope.launch {
            episodeDetails.stages.find { it.toTimestamp == null }?.let { activeStage ->
                dao.updateStage(activeStage.copy(toTimestamp = recoveredTimestamp))
            }
            dao.updateEpisode(episodeDetails.episode.copy(endDate = recoveredTimestamp))
        }
    }

    fun deleteEpisode(episode: IllnessEpisode) {
        viewModelScope.launch { dao.deleteEpisode(episode) }
    }

    private fun mergeUniqueIgnoreCase(primary: List<String>, secondary: List<String>): List<String> {
        val seen = HashSet<String>()
        val result = ArrayList<String>()
        for (item in primary + secondary) {
            val clean = item.trim()
            if (clean.isNotEmpty() && seen.add(clean.lowercase())) {
                result.add(clean)
            }
        }
        return result
    }
}

class HealthViewModelFactory(
    private val dao: MedicalDao
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(HealthViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return HealthViewModel(dao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
