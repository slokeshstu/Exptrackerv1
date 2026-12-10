package com.expensetracker.autofetch.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.expensetracker.autofetch.model.EpisodeWithDetails
import com.expensetracker.autofetch.model.IllnessEpisode
import com.expensetracker.autofetch.model.IllnessStageLog
import com.expensetracker.autofetch.model.MedicationEntry
import com.expensetracker.autofetch.model.PatientProfile
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicalDao {

    @Query("SELECT * FROM patient_profiles ORDER BY createdAt ASC")
    fun getAllPatients(): Flow<List<PatientProfile>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPatient(patient: PatientProfile): Long

    @Update
    suspend fun updatePatient(patient: PatientProfile)

    @Delete
    suspend fun deletePatient(patient: PatientProfile)

    @Query("DELETE FROM illness_episodes WHERE patientId = :patientId")
    suspend fun deleteEpisodesForPatient(patientId: Long)

    @Query("UPDATE illness_episodes SET patientId = :patientId WHERE patientId = 0")
    suspend fun assignOrphanEpisodesToPatient(patientId: Long)

    @Query("SELECT COUNT(*) FROM illness_episodes WHERE patientId = 0")
    suspend fun countOrphanEpisodes(): Int

    @Transaction
    @Query("SELECT * FROM illness_episodes ORDER BY startDate DESC")
    fun getAllEpisodesWithDetails(): Flow<List<EpisodeWithDetails>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpisode(episode: IllnessEpisode): Long

    @Update
    suspend fun updateEpisode(episode: IllnessEpisode)

    @Delete
    suspend fun deleteEpisode(episode: IllnessEpisode)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStage(stage: IllnessStageLog): Long

    @Update
    suspend fun updateStage(stage: IllnessStageLog)

    @Delete
    suspend fun deleteStage(stage: IllnessStageLog)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedication(med: MedicationEntry): Long

    @Update
    suspend fun updateMedication(med: MedicationEntry)

    @Delete
    suspend fun deleteMedication(med: MedicationEntry)
}
