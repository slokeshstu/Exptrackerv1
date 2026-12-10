package com.expensetracker.autofetch.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.expensetracker.autofetch.model.ExpenseSplitEntity
import com.expensetracker.autofetch.model.GroupEntity
import com.expensetracker.autofetch.model.GroupMemberCrossRef
import com.expensetracker.autofetch.model.IllnessEpisode
import com.expensetracker.autofetch.model.IllnessStageLog
import com.expensetracker.autofetch.model.KhataCustomerEntity
import com.expensetracker.autofetch.model.KhataEntryEntity
import com.expensetracker.autofetch.model.KhataEntryType
import com.expensetracker.autofetch.model.KhataPartyType
import com.expensetracker.autofetch.model.MedForm
import com.expensetracker.autofetch.model.MedicationEntry
import com.expensetracker.autofetch.model.MemberEntity
import com.expensetracker.autofetch.model.NoteEntity
import com.expensetracker.autofetch.model.PatientProfile
import com.expensetracker.autofetch.model.SettlementEntity
import com.expensetracker.autofetch.model.SeverityStage
import com.expensetracker.autofetch.model.SplitExpenseEntity
import com.expensetracker.autofetch.model.TaskEntity
import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.TransactionSource
import com.expensetracker.autofetch.model.TransactionType

class Converters {
    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter
    fun fromTransactionSource(value: TransactionSource): String = value.name

    @TypeConverter
    fun toTransactionSource(value: String): TransactionSource = TransactionSource.valueOf(value)

    @TypeConverter
    fun fromSeverityStage(value: SeverityStage): String = value.name

    @TypeConverter
    fun toSeverityStage(value: String): SeverityStage = SeverityStage.valueOf(value)

    @TypeConverter
    fun fromMedForm(value: MedForm): String = value.name

    @TypeConverter
    fun toMedForm(value: String): MedForm = MedForm.valueOf(value)

    @TypeConverter
    fun fromKhataPartyType(value: KhataPartyType): String = value.name

    @TypeConverter
    fun toKhataPartyType(value: String): KhataPartyType = KhataPartyType.valueOf(value)

    @TypeConverter
    fun fromKhataEntryType(value: KhataEntryType): String = value.name

    @TypeConverter
    fun toKhataEntryType(value: String): KhataEntryType = KhataEntryType.valueOf(value)
}

@Database(
    entities = [
        TransactionEntity::class,
        TaskEntity::class,
        GroupEntity::class,
        MemberEntity::class,
        GroupMemberCrossRef::class,
        SplitExpenseEntity::class,
        ExpenseSplitEntity::class,
        SettlementEntity::class,
        IllnessEpisode::class,
        IllnessStageLog::class,
        MedicationEntry::class,
        PatientProfile::class,
        KhataCustomerEntity::class,
        KhataEntryEntity::class,
        NoteEntity::class
    ],
    version = 12,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun taskDao(): TaskDao
    abstract fun splitwiseDao(): SplitwiseDao
    abstract fun medicalDao(): MedicalDao
    abstract fun khatabookDao(): KhatabookDao
    abstract fun noteDao(): NoteDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE transactions ADD COLUMN description TEXT NOT NULL DEFAULT ''")
                }
            }

            val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `tasks` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `title` TEXT NOT NULL,
                            `description` TEXT NOT NULL DEFAULT '',
                            `dueDateTime` INTEGER NOT NULL,
                            `isCompleted` INTEGER NOT NULL DEFAULT 0,
                            `priority` TEXT NOT NULL DEFAULT 'MEDIUM',
                            `hasReminderFired` INTEGER NOT NULL DEFAULT 0
                        )
                    """)
                }
            }

            val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `split_groups` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `name` TEXT NOT NULL,
                            `description` TEXT NOT NULL DEFAULT '',
                            `createdAt` INTEGER NOT NULL
                        )
                    """)
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `split_members` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `name` TEXT NOT NULL,
                            `email` TEXT NOT NULL DEFAULT '',
                            `phoneNumber` TEXT NOT NULL DEFAULT ''
                        )
                    """)
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `group_member_cross_ref` (
                            `groupId` INTEGER NOT NULL,
                            `memberId` INTEGER NOT NULL,
                            PRIMARY KEY(`groupId`, `memberId`)
                        )
                    """)
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `split_expenses` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `groupId` INTEGER,
                            `title` TEXT NOT NULL,
                            `amount` REAL NOT NULL,
                            `paidByMemberId` INTEGER NOT NULL,
                            `date` INTEGER NOT NULL,
                            `splitType` TEXT NOT NULL DEFAULT 'EQUALLY',
                            `receiptImageUri` TEXT
                        )
                    """)
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `expense_splits` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `expenseId` INTEGER NOT NULL,
                            `memberId` INTEGER NOT NULL,
                            `amountOwed` REAL NOT NULL,
                            `percentage` REAL NOT NULL DEFAULT 0.0
                        )
                    """)
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `split_settlements` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `groupId` INTEGER,
                            `payerMemberId` INTEGER NOT NULL,
                            `payeeMemberId` INTEGER NOT NULL,
                            `amount` REAL NOT NULL,
                            `date` INTEGER NOT NULL
                        )
                    """)
                }
            }

            val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE tasks ADD COLUMN recurrence TEXT NOT NULL DEFAULT 'NONE'")
                }
            }

            val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `illness_episodes` (
                            `episodeId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `title` TEXT NOT NULL,
                            `symptoms` TEXT NOT NULL,
                            `startDate` INTEGER NOT NULL,
                            `endDate` INTEGER,
                            `hospitalVisited` INTEGER NOT NULL,
                            `hospitalName` TEXT,
                            `doctorName` TEXT
                        )
                    """)
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `illness_stage_logs` (
                            `stageId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `episodeId` INTEGER NOT NULL,
                            `stage` TEXT NOT NULL,
                            `fromTimestamp` INTEGER NOT NULL,
                            `toTimestamp` INTEGER,
                            `remarks` TEXT,
                            FOREIGN KEY(`episodeId`) REFERENCES `illness_episodes`(`episodeId`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                    """)
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_illness_stage_logs_episodeId` ON `illness_stage_logs` (`episodeId`)")
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `medication_entries` (
                            `medId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `episodeId` INTEGER NOT NULL,
                            `medicineName` TEXT NOT NULL,
                            `form` TEXT NOT NULL,
                            `dosageAmount` TEXT NOT NULL,
                            `frequency` TEXT NOT NULL,
                            `timingInstruction` TEXT NOT NULL,
                            `durationDays` INTEGER NOT NULL,
                            `startDate` INTEGER NOT NULL,
                            `endDate` INTEGER NOT NULL,
                            FOREIGN KEY(`episodeId`) REFERENCES `illness_episodes`(`episodeId`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                    """)
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_entries_episodeId` ON `medication_entries` (`episodeId`)")
                }
            }

            val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `patient_profiles` (
                            `patientId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `name` TEXT NOT NULL,
                            `relation` TEXT NOT NULL DEFAULT 'Child',
                            `ageText` TEXT NOT NULL DEFAULT '',
                            `createdAt` INTEGER NOT NULL
                        )
                    """)
                    db.execSQL("ALTER TABLE `illness_episodes` ADD COLUMN `patientId` INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_illness_episodes_patientId` ON `illness_episodes` (`patientId`)")
                }
            }

            val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE `patient_profiles` ADD COLUMN `dobTimestamp` INTEGER")
                    db.execSQL("ALTER TABLE `illness_episodes` ADD COLUMN `heightCm` REAL")
                    db.execSQL("ALTER TABLE `illness_episodes` ADD COLUMN `weightKg` REAL")
                }
            }

            val MIGRATION_9_10 = object : androidx.room.migration.Migration(9, 10) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `khata_customers` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `name` TEXT NOT NULL,
                            `phoneNumber` TEXT NOT NULL DEFAULT '',
                            `partyType` TEXT NOT NULL DEFAULT 'CUSTOMER',
                            `notes` TEXT NOT NULL DEFAULT '',
                            `createdAt` INTEGER NOT NULL
                        )
                    """)
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `khata_entries` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `customerId` INTEGER NOT NULL,
                            `amount` REAL NOT NULL,
                            `type` TEXT NOT NULL,
                            `note` TEXT NOT NULL DEFAULT '',
                            `timestamp` INTEGER NOT NULL,
                            `dueDate` INTEGER,
                            `createdAt` INTEGER NOT NULL,
                            FOREIGN KEY(`customerId`) REFERENCES `khata_customers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                    """)
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_khata_entries_customerId` ON `khata_entries` (`customerId`)")
                }
            }

            val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE `khata_entries` ADD COLUMN `billUri` TEXT")
                }
            }

            val MIGRATION_11_12 = object : androidx.room.migration.Migration(11, 12) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS `notes` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `title` TEXT NOT NULL DEFAULT '',
                            `content` TEXT NOT NULL DEFAULT '',
                            `isChecklist` INTEGER NOT NULL DEFAULT 0,
                            `isPinned` INTEGER NOT NULL DEFAULT 0,
                            `labels` TEXT NOT NULL DEFAULT '',
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL
                        )
                    """)
                }
            }

            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "expense_database.db"
                )
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
