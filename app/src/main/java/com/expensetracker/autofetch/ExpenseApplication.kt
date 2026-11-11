package com.expensetracker.autofetch

import android.app.Application
import com.expensetracker.autofetch.data.local.AppDatabase
import com.expensetracker.autofetch.data.repository.SplitwiseRepository
import com.expensetracker.autofetch.data.repository.TaskRepository
import com.expensetracker.autofetch.data.repository.TransactionRepository

class ExpenseApplication : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var repository: TransactionRepository
        private set

    lateinit var taskRepository: TaskRepository
        private set

    lateinit var splitwiseRepository: SplitwiseRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        database = AppDatabase.getDatabase(this)
        repository = TransactionRepository(database.transactionDao())
        taskRepository = TaskRepository(database.taskDao(), this)
        splitwiseRepository = SplitwiseRepository(database.splitwiseDao())
    }

    companion object {
        lateinit var instance: ExpenseApplication
            private set
    }
}
