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
import com.expensetracker.autofetch.model.MemberEntity
import com.expensetracker.autofetch.model.SettlementEntity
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
        SettlementEntity::class
    ],
    version = 5,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun taskDao(): TaskDao
    abstract fun splitwiseDao(): SplitwiseDao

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

            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "expense_database.db"
                )
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
