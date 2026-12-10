package com.expensetracker.autofetch.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.util.Calendar

enum class SeverityStage(val label: String) {
    MILD("Mild"),
    MEDIUM("Medium"),
    STRONG("Strong")
}

enum class MedForm(val label: String, val defaultUnit: String) {
    SYRUP("Syrup", "ml"),
    DROPS("Drops", "drops"),
    RESPULE("Respule", "respule"),
    TABLET("Tablet", "tab"),
    CREAM("Cream", "apply"),
    OTHER("Other", "dose")
}

@Entity(tableName = "patient_profiles")
data class PatientProfile(
    @PrimaryKey(autoGenerate = true)
    val patientId: Long = 0,
    val name: String,
    val relation: String = "Child",
    val ageText: String = "",
    val dobTimestamp: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "illness_episodes",
    indices = [Index(value = ["patientId"])]
)
data class IllnessEpisode(
    @PrimaryKey(autoGenerate = true)
    val episodeId: Long = 0,
    val patientId: Long = 0,
    val title: String,
    val symptoms: String,
    val startDate: Long,
    val endDate: Long? = null,
    val hospitalVisited: Boolean = false,
    val hospitalName: String? = null,
    val doctorName: String? = null,
    val heightCm: Double? = null,
    val weightKg: Double? = null
)

@Entity(
    tableName = "illness_stage_logs",
    foreignKeys = [
        ForeignKey(
            entity = IllnessEpisode::class,
            parentColumns = ["episodeId"],
            childColumns = ["episodeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["episodeId"])]
)
data class IllnessStageLog(
    @PrimaryKey(autoGenerate = true)
    val stageId: Long = 0,
    val episodeId: Long,
    val stage: SeverityStage,
    val fromTimestamp: Long,
    val toTimestamp: Long? = null,
    val remarks: String? = null
)

@Entity(
    tableName = "medication_entries",
    foreignKeys = [
        ForeignKey(
            entity = IllnessEpisode::class,
            parentColumns = ["episodeId"],
            childColumns = ["episodeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["episodeId"])]
)
data class MedicationEntry(
    @PrimaryKey(autoGenerate = true)
    val medId: Long = 0,
    val episodeId: Long,
    val medicineName: String,
    val form: MedForm,
    val dosageAmount: String,
    val frequency: String,
    val timingInstruction: String,
    val durationDays: Int,
    val startDate: Long,
    val endDate: Long
)

data class EpisodeWithDetails(
    @Embedded val episode: IllnessEpisode,
    @Relation(
        parentColumn = "episodeId",
        entityColumn = "episodeId"
    )
    val stages: List<IllnessStageLog>,
    @Relation(
        parentColumn = "episodeId",
        entityColumn = "episodeId"
    )
    val medications: List<MedicationEntry>
)

fun calculateAgeLabel(dobTimestamp: Long?, fallbackAgeText: String = ""): String {
    if (dobTimestamp == null) return fallbackAgeText.trim()

    val dobCal = Calendar.getInstance().apply { timeInMillis = dobTimestamp }
    val todayCal = Calendar.getInstance()
    if (dobCal.after(todayCal)) return fallbackAgeText.trim()

    var years = todayCal.get(Calendar.YEAR) - dobCal.get(Calendar.YEAR)
    var months = todayCal.get(Calendar.MONTH) - dobCal.get(Calendar.MONTH)
    var days = todayCal.get(Calendar.DAY_OF_MONTH) - dobCal.get(Calendar.DAY_OF_MONTH)

    if (days < 0) {
        months -= 1
        val prevMonthCal = (todayCal.clone() as Calendar).apply {
            add(Calendar.MONTH, -1)
        }
        days += prevMonthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    if (months < 0) {
        years -= 1
        months += 12
    }

    return when {
        years >= 5 -> "$years yrs"
        years >= 1 -> {
            val yLabel = if (years == 1) "1 yr" else "$years yrs"
            if (months > 0) {
                val mLabel = if (months == 1) "1 mo" else "$months mos"
                "$yLabel $mLabel"
            } else {
                yLabel
            }
        }
        months >= 1 -> if (months == 1) "1 month" else "$months months"
        else -> {
            val d = days.coerceAtLeast(0)
            if (d == 1) "1 day" else "$d days"
        }
    }
}

object HealthSuggestions {
    val famousPediatricHospitals = listOf(
        "Rainbow Children's Hospital",
        "Cloudnine Hospital",
        "Manipal Hospital",
        "Apollo Cradle & Children's Hospital",
        "Aster CMI Hospital",
        "Aster Women & Children Hospital",
        "Motherhood Hospital",
        "Ovum Woman & Child Speciality Hospital",
        "Kangaroo Care Women & Children Hospital",
        "Ankura Hospital for Women & Children",
        "Surya Children's Hospital",
        "Narayana Health City",
        "Indira Gandhi Institute of Child Health",
        "St. John's Medical College Hospital",
        "Sakra World Hospital",
        "Fortis Hospital",
        "People Tree Hospitals",
        "Sparsh Hospital",
        "Bangalore Baptist Hospital",
        "KIMS Cuddles",
        "Kinder Women's Hospital"
    )

    // Populated from Medicine Details.csv using familiar Brand + Type + Size + Composition combos
    val commonPediatricMedicines = listOf(
        "Calpol 250 Suspension (60 mL) - Paracetamol",
        "Calpol 120 Suspension (60 mL) - Paracetamol",
        "Calpol Drops (15 mL) - Paracetamol 100mg/mL",
        "Calpol 500 Tablet - Paracetamol 500mg",
        "Crocin DS 240 Suspension (60 mL) - Paracetamol",
        "Crocin 120 Suspension (60 mL) - Paracetamol",
        "Crocin Drops (15 mL) - Paracetamol",
        "Dolo 250 Suspension (60 mL) - Paracetamol",
        "Dolo 120 Suspension (60 mL) - Paracetamol",
        "Ibugesic Suspension (100 mL) - Ibuprofen",
        "Ibugesic Plus Suspension (60/100 mL) - Ibuprofen + Paracetamol",
        "Meftal-P Suspension (60 mL) - Mefenamic acid",
        "Alerid Syrup (60 mL) - Cetirizine",
        "Alerid Drops (15 mL) - Cetirizine",
        "Cetzine Syrup (60 mL) - Cetirizine",
        "Xyzal Syrup (60 mL) - Levocetirizine",
        "Montair LC Kid Syrup (60 mL) - Levocetirizine + Montelukast",
        "Montair LC Kid Tablet - Levocetirizine + Montelukast",
        "Montair 4 Chewable Tablet - Montelukast 4mg",
        "Montair 5 Chewable Tablet - Montelukast 5mg",
        "T-Minic Syrup (60 mL)",
        "T-Minic Drops (15 mL)",
        "Ascoril LS Junior Syrup (60 mL)",
        "Ascoril LS Syrup (100 mL)",
        "Ascoril LS Drops (15 mL)",
        "Levolin Syrup (100 mL) - Levosalbutamol",
        "Asthalin Syrup (100 mL) - Salbutamol",
        "Asthakind Syrup (100 mL)",
        "Bro-Zedex LS Kid Syrup (60 mL)",
        "Bro-Zedex LS Drops (15 mL)",
        "Budecort Respules (2 mL) - Budesonide",
        "Foracort Respules - Budesonide + Formoterol",
        "Nasoclear Nasal Spray (20 mL) - Saline 0.65%",
        "Nasoclear Nasal Drops (10 mL) - Saline 0.65%",
        "Otrivin Paediatric Nasal Drops (10 mL)",
        "Nasivion Paediatric Nasal Drops (10 mL)",
        "Enterogermina Oral Suspension (5 mL vials)",
        "Nutrolin-B Suspension (30/60 mL) - Probiotic",
        "Econorm Sachet - Saccharomyces boulardii",
        "Econorm Capsule - Saccharomyces boulardii",
        "Emeset Syrup (30 mL) - Ondansetron",
        "Bandy Suspension (10 mL) - Albendazole",
        "Bandy Tablet - Albendazole 400mg",
        "Augmentin Duo Dry Syrup (30/60 mL) - Amoxicillin + Clavulanic acid",
        "Augmentin DDS Dry Syrup (30/60 mL) - Amoxicillin + Clavulanic acid",
        "Advent Dry Syrup - Amoxicillin + Clavulanic acid",
        "Cefakind Dry Syrup - Cefixime",
        "Taxim-O Dry Syrup - Cefixime",
        "Zifi Dry Syrup - Cefixime",
        "Moxikind-CV Dry Syrup - Amoxicillin + Clavulanic acid",
        "Azithral Dry Syrup - Azithromycin",
        "Azee Dry Syrup - Azithromycin",
        "Zincovit Drops (15 mL) - Multivitamins",
        "Zincovit Syrup (200 mL) - Multivitamins",
        "D-Rise Drops - Vitamin D3",
        "Uprise-D3 Drops - Vitamin D3",
        "Tonoferon Drops - Iron + Vitamins",
        "Astymin-C Drops - Amino acids + Vitamins",
        "Novamox Capsule - Amoxicillin 250mg",
        "Paracip Drops (15 mL) - Paracetamol",
        "Fepanil Drops (15 mL) - Paracetamol 100mg/mL",
        "Wikoryl Suspension (60 mL)",
        "Dolodart DS Suspension - Paracetamol 250mg/5mL",
        "Dolodart Suspension - Paracetamol 120mg/5mL"
    )
}
