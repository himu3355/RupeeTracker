package com.example.ui

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.Category
import com.example.data.model.Expense
import com.example.data.repository.ExpenseRepository
import com.example.data.api.GeminiClient
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

enum class DenominationType { COIN, NOTE }

data class Denomination(
    val id: String,
    val value: Double,
    val label: String,
    val type: DenominationType
)

val IndianDenominations = listOf(
    Denomination("C_1", 1.0, "₹1", DenominationType.COIN),
    Denomination("C_2", 2.0, "₹2", DenominationType.COIN),
    Denomination("C_5", 5.0, "₹5", DenominationType.COIN),
    Denomination("C_10", 10.0, "₹10", DenominationType.COIN),
    Denomination("C_20", 20.0, "₹20", DenominationType.COIN),
    Denomination("N_10", 10.0, "₹10", DenominationType.NOTE),
    Denomination("N_20", 20.0, "₹20", DenominationType.NOTE),
    Denomination("N_50", 50.0, "₹50", DenominationType.NOTE),
    Denomination("N_100", 100.0, "₹100", DenominationType.NOTE),
    Denomination("N_200", 200.0, "₹200", DenominationType.NOTE),
    Denomination("N_500", 500.0, "₹500", DenominationType.NOTE)
)

class ExpenseViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ExpenseRepository
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, java.lang.Integer::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Int>>(mapType)

    val expenses: StateFlow<List<Expense>>
    val categories: StateFlow<List<Category>>
    val recurringExpenses: StateFlow<List<com.example.data.model.RecurringExpense>>
    val incomes: StateFlow<List<com.example.data.model.Income>>
    val filteredIncomes: StateFlow<List<com.example.data.model.Income>>

    // Filters
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory = _selectedCategory.asStateFlow()

    private val _selectedTag = MutableStateFlow<String?>(null)
    val selectedTag = _selectedTag.asStateFlow()

    private val _minAmount = MutableStateFlow<Double?>(null)
    val minAmount = _minAmount.asStateFlow()

    private val _maxAmount = MutableStateFlow<Double?>(null)
    val maxAmount = _maxAmount.asStateFlow()

    private val _startDate = MutableStateFlow<Long?>(null)
    val startDate = _startDate.asStateFlow()

    private val _endDate = MutableStateFlow<Long?>(null)
    val endDate = _endDate.asStateFlow()

    // Monthly Budget
    private val _monthlyBudget = MutableStateFlow(25000.0) // Default ₹25,000 monthly
    val monthlyBudget = _monthlyBudget.asStateFlow()

    private val _isDynamicBudget = MutableStateFlow(true)
    val isDynamicBudget = _isDynamicBudget.asStateFlow()

    private val _customIncomeCategories = MutableStateFlow<List<String>>(emptyList())
    val customIncomeCategories = _customIncomeCategories.asStateFlow()

    // AI Insights State
    private val _aiInsights = MutableStateFlow("Tap 'Generate AI Analytics' to get smart custom spend reviews...")
    val aiInsights = _aiInsights.asStateFlow()

    private val _isGeneratingInsights = MutableStateFlow(false)
    val isGeneratingInsights = _isGeneratingInsights.asStateFlow()

    // Backup & Restore states
    private val _backups = MutableStateFlow<List<com.example.data.local.BackupInfo>>(emptyList())
    val backups = _backups.asStateFlow()

    private val _backupLogs = MutableStateFlow<List<com.example.data.local.BackupLog>>(emptyList())
    val backupLogs = _backupLogs.asStateFlow()

    private val _retentionDays = MutableStateFlow(15)
    val retentionDays = _retentionDays.asStateFlow()

    private val _isBackupRestoreLoading = MutableStateFlow(false)
    val isBackupRestoreLoading = _isBackupRestoreLoading.asStateFlow()

    private val _backupRestoreProgress = MutableStateFlow<Float?>(null)
    val backupRestoreProgress = _backupRestoreProgress.asStateFlow()

    fun loadBackupsAndLogs() {
        _backups.value = com.example.data.local.BackupManager.listBackups(getApplication())
        _backupLogs.value = com.example.data.local.BackupManager.getLogs(getApplication())
        _retentionDays.value = com.example.data.local.BackupManager.getRetentionDays(getApplication())
    }

    fun createManualBackup(label: String) {
        viewModelScope.launch {
            _isBackupRestoreLoading.value = true
            _backupRestoreProgress.value = 0.2f
            kotlinx.coroutines.delay(250)
            _backupRestoreProgress.value = 0.7f
            _backupRestoreProgress.value = 0.9f
            
            com.example.data.local.BackupManager.backupDatabase(getApplication(), label)
            
            _backupRestoreProgress.value = 1.0f
            kotlinx.coroutines.delay(150)
            
            loadBackupsAndLogs()
            _isBackupRestoreLoading.value = false
            _backupRestoreProgress.value = null
        }
    }

    fun restoreBackup(file: java.io.File, onCompleted: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isBackupRestoreLoading.value = true
            _backupRestoreProgress.value = 0.1f
            kotlinx.coroutines.delay(300)
            _backupRestoreProgress.value = 0.5f
            kotlinx.coroutines.delay(300)
            _backupRestoreProgress.value = 0.8f
            
            val success = com.example.data.local.BackupManager.restoreDatabase(getApplication(), file)
            
            _backupRestoreProgress.value = 1.0f
            kotlinx.coroutines.delay(200)
            
            if (success) {
                clearFilters()
                loadBackupsAndLogs()
                try {
                    com.example.CurrentMonthStatsWidgetProvider.triggerAllWidgetsUpdate(getApplication())
                } catch (e: Exception) {
                    // ignore
                }
            }
            _isBackupRestoreLoading.value = false
            _backupRestoreProgress.value = null
            onCompleted(success)
        }
    }

    fun deleteBackup(file: java.io.File) {
        viewModelScope.launch {
            _isBackupRestoreLoading.value = true
            kotlinx.coroutines.delay(200)
            com.example.data.local.BackupManager.deleteBackup(getApplication(), file)
            loadBackupsAndLogs()
            _isBackupRestoreLoading.value = false
        }
    }

    fun deleteMultipleBackups(files: List<java.io.File>) {
        viewModelScope.launch {
            _isBackupRestoreLoading.value = true
            kotlinx.coroutines.delay(350)
            com.example.data.local.BackupManager.deleteMultipleBackups(getApplication(), files)
            loadBackupsAndLogs()
            _isBackupRestoreLoading.value = false
        }
    }

    fun deleteAllExceptLatestBackups() {
        viewModelScope.launch {
            _isBackupRestoreLoading.value = true
            kotlinx.coroutines.delay(350)
            com.example.data.local.BackupManager.deleteAllExceptLatest(getApplication())
            loadBackupsAndLogs()
            _isBackupRestoreLoading.value = false
        }
    }

    fun deleteAllBackups() {
        viewModelScope.launch {
            _isBackupRestoreLoading.value = true
            kotlinx.coroutines.delay(350)
            com.example.data.local.BackupManager.deleteAllBackups(getApplication())
            loadBackupsAndLogs()
            _isBackupRestoreLoading.value = false
        }
    }

    fun updateRetentionDays(days: Int) {
        com.example.data.local.BackupManager.setRetentionDays(getApplication(), days)
        _retentionDays.value = days
        loadBackupsAndLogs()
    }

    fun clearAllExpensesAndData() {
        viewModelScope.launch {
            _isBackupRestoreLoading.value = true
            com.example.data.local.BackupManager.backupDatabase(getApplication(), "pre_bulk_delete")
            repository.deleteAllExpenses()
            repository.deleteAllIncomes()
            loadBackupsAndLogs()
            _isBackupRestoreLoading.value = false
        }
    }

    init {
        val database = AppDatabase.getDatabase(application)
        repository = ExpenseRepository(database.expenseDao(), database.categoryDao(), database.recurringExpenseDao(), database.incomeDao())
        
        expenses = repository.allExpenses.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )
        categories = repository.allCategories.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )
        recurringExpenses = repository.allRecurringExpenses.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )
        incomes = repository.allIncomes.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )

        filteredIncomes = combine(
            incomes,
            combine(_searchQuery, _selectedCategory, _selectedTag) { q, c, t -> Triple(q, c, t) },
            combine(_minAmount, _maxAmount) { min, max -> Pair(min, max) },
            combine(_startDate, _endDate) { s, e -> Pair(s, e) }
        ) { list, qct, minmax, se ->
            val (query, category, tag) = qct
            val (minAmt, maxAmt) = minmax
            val (start, end) = se
            list.filter { income ->
                val matchesQuery = query.isEmpty() || income.source.contains(query, ignoreCase = true) || income.category.contains(query, ignoreCase = true) || income.tags.contains(query, ignoreCase = true)
                val matchesCategory = category == null || income.category == category
                val matchesTag = tag == null || income.tags.split(",").map { it.trim() }.contains(tag)
                val matchesMin = minAmt == null || income.amount >= minAmt
                val matchesMax = maxAmt == null || income.amount <= maxAmt
                val matchesStart = start == null || income.date >= start
                val matchesEnd = end == null || income.date <= end
                matchesQuery && matchesCategory && matchesTag && matchesMin && matchesMax && matchesStart && matchesEnd
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Load monthly budget from SharedPreferences
        val prefs = application.getSharedPreferences("rupee_tracker_backup_prefs", android.content.Context.MODE_PRIVATE)
        _monthlyBudget.value = prefs.getFloat("monthly_budget", 25000f).toDouble()
        _isDynamicBudget.value = prefs.getBoolean("budget_is_dynamic", true)
        val savedIncomeCats = prefs.getString("custom_income_categories", "") ?: ""
        _customIncomeCategories.value = if (savedIncomeCats.isNotEmpty()) savedIncomeCats.split(",").filter { it.isNotEmpty() } else emptyList()

        viewModelScope.launch {
            repository.populateDefaultCategoriesIfEmpty()
            processDueRecurringExpenses()
            com.example.data.local.BackupManager.checkAndRunAutoBackup(application)
            loadBackupsAndLogs()
        }

        // Collect expenses and update homescreen widgets automatically when transactions are added, edited, or deleted!
        viewModelScope.launch {
            expenses.collect {
                // Trigger RecordExpenseWidgetProvider updates
                val appWidgetManager = AppWidgetManager.getInstance(application)
                val recProvider = ComponentName(application, "com.example.RecordExpenseWidgetProvider")
                val recIds = appWidgetManager.getAppWidgetIds(recProvider)
                if (recIds.isNotEmpty()) {
                    val intent = Intent(application, com.example.RecordExpenseWidgetProvider::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, recIds)
                    }
                    application.sendBroadcast(intent)
                }

                // Trigger CurrentMonthStatsWidgetProvider updates
                com.example.CurrentMonthStatsWidgetProvider.triggerAllWidgetsUpdate(application)
            }
        }

        // Collect incomes and update homescreen widgets automatically when incomes are added, edited, or deleted!
        viewModelScope.launch {
            incomes.collect {
                com.example.CurrentMonthStatsWidgetProvider.triggerAllWidgetsUpdate(application)
            }
        }
    }

    // List of unique tags across all transactions
    val availableTags: StateFlow<List<String>> = expenses.map { list ->
        list.flatMap { exp ->
            exp.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }.distinct().sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtered Expenses
    val filteredExpenses: StateFlow<List<Expense>> = combine(
        expenses,
        combine(_searchQuery, _selectedCategory, _selectedTag) { q, c, t -> Triple(q, c, t) },
        combine(_minAmount, _maxAmount) { min, max -> Pair(min, max) },
        combine(_startDate, _endDate) { s, e -> Pair(s, e) }
    ) { list, qct, minmax, se ->
        val (query, category, tag) = qct
        val (minAmt, maxAmt) = minmax
        val (start, end) = se
        list.filter { expense ->
            val matchesQuery = query.isEmpty() || expense.title.contains(query, ignoreCase = true) || expense.category.contains(query, ignoreCase = true) || expense.tags.contains(query, ignoreCase = true)
            val matchesCategory = category == null || expense.category == category
            val matchesTag = tag == null || expense.tags.split(",").map { it.trim() }.contains(tag)
            val matchesMin = minAmt == null || expense.amount >= minAmt
            val matchesMax = maxAmt == null || expense.amount <= maxAmt
            val matchesStart = start == null || expense.date >= start
            val matchesEnd = end == null || expense.date <= end
            matchesQuery && matchesCategory && matchesTag && matchesMin && matchesMax && matchesStart && matchesEnd
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Save Expense
    fun addExpense(title: String, amount: Double, date: Long, category: String, tags: List<String>, denominations: Map<String, Int>) {
        viewModelScope.launch {
            val tagsStr = tags.joinToString(",")
            val denomJson = mapToJson(denominations)
            val expense = Expense(
                title = title,
                amount = amount,
                date = date,
                category = category,
                tags = tagsStr,
                denominationsJson = denomJson
            )
            repository.insertExpense(expense)
        }
    }

    // Edit Expense
    fun updateExpense(id: Long, title: String, amount: Double, date: Long, category: String, tags: List<String>, denominations: Map<String, Int>) {
        viewModelScope.launch {
            val tagsStr = tags.joinToString(",")
            val denomJson = mapToJson(denominations)
            val expense = Expense(
                id = id,
                title = title,
                amount = amount,
                date = date,
                category = category,
                tags = tagsStr,
                denominationsJson = denomJson
            )
            repository.updateExpense(expense)
        }
    }

    // Delete Expense
    fun deleteExpense(id: Long) {
        viewModelScope.launch {
            repository.deleteExpenseById(id)
        }
    }

    // Add Category
    fun addCategory(name: String, iconName: String) {
        viewModelScope.launch {
            repository.insertCategory(Category(name = name, iconName = iconName))
        }
    }

    // Delete Category
    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            repository.deleteCategory(category)
        }
    }

    // Update Category Budget
    fun updateCategoryBudget(categoryId: Long, budget: Double) {
        viewModelScope.launch {
            repository.updateCategoryBudget(categoryId, budget)
        }
    }

    // Add Recurring Expense
    fun addRecurringExpense(
        title: String,
        amount: Double,
        frequency: String,
        startDate: Long,
        endDate: Long?,
        category: String,
        tags: List<String>,
        denominations: Map<String, Int>
    ) {
        viewModelScope.launch {
            val tagsStr = tags.joinToString(",")
            val denomJson = mapToJson(denominations)
            val recurring = com.example.data.model.RecurringExpense(
                title = title,
                amount = amount,
                category = category,
                tags = tagsStr,
                denominationsJson = denomJson,
                frequency = frequency,
                startDate = startDate,
                endDate = endDate
            )
            repository.insertRecurringExpense(recurring)
            processDueRecurringExpenses()
        }
    }

    // Delete Recurring Expense
    fun deleteRecurringExpense(id: Long) {
        viewModelScope.launch {
            repository.deleteRecurringExpenseById(id)
        }
    }

    // Automatic Processing of Recurring Expenses
    fun processDueRecurringExpenses() {
        viewModelScope.launch {
            val list = repository.allRecurringExpenses.firstOrNull() ?: emptyList()
            val now = System.currentTimeMillis()
            list.forEach { rec ->
                val startCal = Calendar.getInstance()
                startCal.timeInMillis = rec.startDate
                
                val lastApplied = if (rec.lastAppliedDate > 0L) rec.lastAppliedDate else 0L
                val limitDate = rec.endDate ?: Long.MAX_VALUE
                
                val occurrenceCal = Calendar.getInstance().apply { timeInMillis = startCal.timeInMillis }
                var addedCount = 0
                var lastAppliedTarget = rec.lastAppliedDate
                
                if (lastApplied > 0L) {
                    while (occurrenceCal.timeInMillis <= lastApplied) {
                        val prevTime = occurrenceCal.timeInMillis
                        advanceCalendar(occurrenceCal, rec.frequency)
                        if (occurrenceCal.timeInMillis <= prevTime) {
                            break
                        }
                    }
                }
                
                while (occurrenceCal.timeInMillis <= now && occurrenceCal.timeInMillis <= limitDate && addedCount < 100) {
                    val occurrenceTime = occurrenceCal.timeInMillis
                    
                    val tagsList = if (rec.tags.isNotEmpty()) rec.tags.split(",").map { it.trim() } else emptyList()
                    val tagsStr = tagsList.joinToString(",")
                    
                    val expense = Expense(
                        title = rec.title + " (Recurring)",
                        amount = rec.amount,
                        date = occurrenceTime,
                        category = rec.category,
                        tags = tagsStr,
                        denominationsJson = rec.denominationsJson
                    )
                    repository.insertExpense(expense)
                    
                    lastAppliedTarget = occurrenceTime
                    addedCount++
                    
                    val prevTime = occurrenceCal.timeInMillis
                    advanceCalendar(occurrenceCal, rec.frequency)
                    if (occurrenceCal.timeInMillis <= prevTime) {
                        break
                    }
                }
                
                if (addedCount > 0) {
                    val updatedRec = rec.copy(lastAppliedDate = lastAppliedTarget)
                    repository.updateRecurringExpense(updatedRec)
                }
            }
        }
    }

    private fun advanceCalendar(cal: Calendar, frequency: String) {
        when (frequency) {
            "Daily" -> cal.add(Calendar.DAY_OF_YEAR, 1)
            "Weekly" -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            "Monthly" -> cal.add(Calendar.MONTH, 1)
            "Yearly" -> cal.add(Calendar.YEAR, 1)
            else -> cal.add(Calendar.DAY_OF_YEAR, 1)
        }
    }

    // Helper functions for Json conversion
    fun mapToJson(map: Map<String, Int>): String {
        return try {
            mapAdapter.toJson(map)
        } catch (e: Exception) {
            ""
        }
    }

    fun jsonToMap(json: String?): Map<String, Int> {
        if (json.isNullOrEmpty()) return emptyMap()
        return try {
            mapAdapter.fromJson(json) ?: emptyMap()
        } catch (e: Exception) {
            emptyMap()
        }
    }

    // Updates filters
    fun updateFilters(
        query: String = _searchQuery.value,
        category: String? = _selectedCategory.value,
        tag: String? = _selectedTag.value,
        min: Double? = _minAmount.value,
        max: Double? = _maxAmount.value,
        start: Long? = _startDate.value,
        end: Long? = _endDate.value
    ) {
        _searchQuery.value = query
        _selectedCategory.value = category
        _selectedTag.value = tag
        _minAmount.value = min
        _maxAmount.value = max
        _startDate.value = start
        _endDate.value = end
    }

    fun clearFilters() {
        _searchQuery.value = ""
        _selectedCategory.value = null
        _selectedTag.value = null
        _minAmount.value = null
        _maxAmount.value = null
        _startDate.value = null
        _endDate.value = null
    }

    fun updateMonthlyBudget(newLimit: Double) {
        _monthlyBudget.value = newLimit
        val prefs = getApplication<android.app.Application>().getSharedPreferences("rupee_tracker_backup_prefs", android.content.Context.MODE_PRIVATE)
        prefs.edit().putFloat("monthly_budget", newLimit.toFloat()).apply()
        com.example.CurrentMonthStatsWidgetProvider.triggerAllWidgetsUpdate(getApplication())
    }

    // --- Analytics Computations ---
    
    // Total expenses today
    val todayTotal: StateFlow<Double> = expenses.map { list ->
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val todayStart = cal.timeInMillis

        list.filter { it.date >= todayStart }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Total expenses this week
    val weekTotal: StateFlow<Double> = expenses.map { list ->
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val weekStart = cal.timeInMillis

        list.filter { it.date >= weekStart }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Total expenses this month
    val monthTotal: StateFlow<Double> = expenses.map { list ->
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val monthStart = cal.timeInMillis

        list.filter { it.date >= monthStart }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Total expenses this year
    val yearTotal: StateFlow<Double> = expenses.map { list ->
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_YEAR, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val yearStart = cal.timeInMillis

        list.filter { it.date >= yearStart }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Average daily spending (total divided by number of active spending days)
    val averageDailySpending: StateFlow<Double> = expenses.map { list ->
        if (list.isEmpty()) return@map 0.0
        val minDate = list.minOf { it.date }
        val maxDate = list.maxOf { it.date }
        val daysSpan = ((maxDate - minDate) / (1000 * 60 * 60 * 24)).coerceAtLeast(1)
        list.sumOf { it.amount } / daysSpan.toDouble()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Highest spending Category
    val highestCategory: StateFlow<String> = expenses.map { list ->
        if (list.isEmpty()) return@map "None"
        list.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
            .maxByOrNull { it.value }?.key ?: "None"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "None")

    // Category breakdown totals
    val categoryTotals: StateFlow<Map<String, Double>> = expenses.map { list ->
        list.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Tag breakdown totals
    val tagTotals: StateFlow<Map<String, Double>> = expenses.map { list ->
        val totals = mutableMapOf<String, Double>()
        list.forEach { exp ->
            exp.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { tag ->
                totals[tag] = (totals[tag] ?: 0.0) + exp.amount
            }
        }
        totals
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Cash Denomination Usage report
    // returns a Map from Denomination ID to another Map of:
    // "count" -> how many times it was used
    // "valueTotal" -> total money spent using this denomination
    val denominationUsage: StateFlow<Map<String, Pair<Int, Double>>> = expenses.map { list ->
        val usage = mutableMapOf<String, Pair<Int, Double>>()
        // Initialize all Indian denominations so we can display zeros correctly
        IndianDenominations.forEach { d ->
            usage[d.id] = Pair(0, 0.0)
        }

        list.forEach { exp ->
            val mapValue = jsonToMap(exp.denominationsJson)
            mapValue.forEach { (denomId, qty) ->
                if (qty > 0) {
                    val currentPair = usage[denomId] ?: Pair(0, 0.0)
                    val denomValue = IndianDenominations.find { it.id == denomId }?.value ?: 0.0
                    usage[denomId] = Pair(
                        currentPair.first + qty,
                        currentPair.second + (qty * denomValue)
                    )
                }
            }
        }
        usage
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Spending comparison lists (daily for current month)
    val dailyCurrentMonthExpenses: StateFlow<Map<Int, Double>> = expenses.map { list ->
        val cal = Calendar.getInstance()
        val currentMonth = cal.get(Calendar.MONTH)
        val currentYear = cal.get(Calendar.YEAR)
        
        list.filter {
            cal.timeInMillis = it.date
            cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
        }.groupBy {
            cal.timeInMillis = it.date
            cal.get(Calendar.DAY_OF_MONTH)
        }.mapValues { entry -> entry.value.sumOf { it.amount } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Monthly expenses for current year
    val monthlyCurrentYearExpenses: StateFlow<Map<Int, Double>> = expenses.map { list ->
        val cal = Calendar.getInstance()
        val currentYear = cal.get(Calendar.YEAR)

        list.filter {
            cal.timeInMillis = it.date
            cal.get(Calendar.YEAR) == currentYear
        }.groupBy {
            cal.timeInMillis = it.date
            cal.get(Calendar.MONTH) // 0-indexed
        }.mapValues { entry -> entry.value.sumOf { it.amount } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Month-over-Month growth or reduction percent
    val monthOverMonthGrowth: StateFlow<Double> = expenses.map { list ->
        val cal = Calendar.getInstance()
        val currentMonth = cal.get(Calendar.MONTH)
        val currentYear = cal.get(Calendar.YEAR)

        val lastMonth = if (currentMonth == 0) 11 else currentMonth - 1
        val lastMonthYear = if (currentMonth == 0) currentYear - 1 else currentYear

        val thisMonthTotal = list.filter {
            cal.timeInMillis = it.date
            cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
        }.sumOf { it.amount }

        val lastMonthTotal = list.filter {
            cal.timeInMillis = it.date
            cal.get(Calendar.MONTH) == lastMonth && cal.get(Calendar.YEAR) == lastMonthYear
        }.sumOf { it.amount }

        if (lastMonthTotal == 0.0) {
            if (thisMonthTotal > 0.0) 100.0 else 0.0
        } else {
            ((thisMonthTotal - lastMonthTotal) / lastMonthTotal) * 100.0
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Year-over-Year comparison
    val yearOverYearGrowth: StateFlow<Double> = expenses.map { list ->
        val cal = Calendar.getInstance()
        val currentYear = cal.get(Calendar.YEAR)
        val lastYear = currentYear - 1

        val thisYearTotal = list.filter {
            cal.timeInMillis = it.date
            cal.get(Calendar.YEAR) == currentYear
        }.sumOf { it.amount }

        val lastYearTotal = list.filter {
            cal.timeInMillis = it.date
            cal.get(Calendar.YEAR) == lastYear
        }.sumOf { it.amount }

        if (lastYearTotal == 0.0) {
            if (thisYearTotal > 0.0) 100.0 else 0.0
        } else {
            ((thisYearTotal - lastYearTotal) / lastYearTotal) * 100.0
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Anomalies: transactions that are 3x higher than average transaction size
    val transactionSpikes: StateFlow<List<Expense>> = expenses.map { list ->
        if (list.size < 5) return@map emptyList()
        val avgTx = list.sumOf { it.amount } / list.size.toDouble()
        list.filter { it.amount > avgTx * 3.0 }.take(4)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Generate smart finance spending insights using Gemini API
    fun triggerAISpendingInsights() {
        viewModelScope.launch {
            _isGeneratingInsights.value = true
            _aiInsights.value = "Analyzing your transaction behaviors and denomination usages..."
            
            val activeExpenses = expenses.value
            if (activeExpenses.isEmpty()) {
                _aiInsights.value = "We need some recorded expenses to deliver smart AI financial insights! Add some transactions today."
                _isGeneratingInsights.value = false
                return@launch
            }

            // Create context payload
            val mTotal = monthTotal.value
            val hCategory = highestCategory.value
            val avgDaily = averageDailySpending.value
            val spikeCount = transactionSpikes.value.size
            val dUsage = denominationUsage.value
            
            val mostUsedCoin = dUsage.filterKeys { it.startsWith("C_") }
                .maxByOrNull { it.value.first }?.let { entry ->
                    val info = IndianDenominations.find { it.id == entry.key }
                    "${info?.label} (${entry.value.first} times)"
                } ?: "None"

            val mostUsedNote = dUsage.filterKeys { it.startsWith("N_") }
                .maxByOrNull { it.value.first }?.let { entry ->
                    val info = IndianDenominations.find { it.id == entry.key }
                    "${info?.label} (${entry.value.first} times)"
                } ?: "None"

            val transDetails = activeExpenses.take(15).joinToString("\n") {
                "- ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(it.date))}: ${it.title} in ${it.category} spend ₹${it.amount}"
            }

            val contextString = """
                BUDGET SUMMARY:
                - Active Month Spending: ₹$mTotal (Limit: ₹${monthlyBudget.value})
                - Average Daily Spending: ₹$avgDaily
                - Highest Sector: $hCategory
                - Frequently Used Cash Coin: $mostUsedCoin
                - Frequently Used Cash Note: $mostUsedNote
                - Detect Spikes size: $spikeCount
                
                RECENT TRANSACTIONS LOG:
                $transDetails
            """.trimIndent()

            val insightsResult = GeminiClient.generateSmartSpendingInsights(contextString)
            _aiInsights.value = insightsResult
            _isGeneratingInsights.value = false
        }
    }

    // Export expense data to CSV/Excel format text
    fun generateExportDataString(format: String): String {
        val list = filteredExpenses.value
        if (list.isEmpty()) return "No data to export"
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

        return when (format.uppercase()) {
            "CSV" -> {
                val csv = StringBuilder("ID,Date,Title,Amount (INR),Category,Tags,Denominations Used\n")
                list.forEach {
                    val cleanTitle = it.title.replace(",", " ")
                    val cleanTags = it.tags.replace(",", ";")
                    val denomLabelMap = jsonToMap(it.denominationsJson).mapKeys { entry ->
                        IndianDenominations.find { d -> d.id == entry.key }?.label ?: entry.key
                    }.toString().replace(",", ";")

                    csv.append("${it.id},\"${sdf.format(Date(it.date))}\",\"$cleanTitle\",${it.amount},\"${it.category}\",\"$cleanTags\",\"$denomLabelMap\"\n")
                }
                csv.toString()
            }
            "EXCEL" -> {
                val xls = StringBuilder("RupeeTracker Expense Report Export\nDate Generated: ${sdf.format(Date())}\n\n")
                xls.append("ID\tDate\tTitle\tAmount\tCategory\tTags\tDenominations Used\n")
                list.forEach {
                    val cleanTags = it.tags.replace(",", ";")
                    val denomLabelMap = jsonToMap(it.denominationsJson).mapKeys { entry ->
                        IndianDenominations.find { d -> d.id == entry.key }?.label ?: entry.key
                    }.toString().replace(",", ";")
                    xls.append("${it.id}\t${sdf.format(Date(it.date))}\t${it.title}\t${it.amount}\t${it.category}\t$cleanTags\t$denomLabelMap\n")
                }
                xls.toString()
            }
            else -> "Unsupported format"
        }
    }

    val defaultIncomeCategories = listOf(
        "Salary",
        "Freelance",
        "Business",
        "Loan",
        "Gift",
        "Bonus",
        "Interest",
        "Refund",
        "Other"
    )

    // Income dynamic budget computations and stats
    val monthIncomeTotal: StateFlow<Double> = incomes.map { list ->
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val monthStart = cal.timeInMillis

        list.filter { it.date >= monthStart }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val activeMonthlyBudget: StateFlow<Double> = combine(isDynamicBudget, monthlyBudget, monthIncomeTotal) { dynamic: Boolean, manual: Double, monthInc: Double ->
        if (dynamic) {
            if (monthInc > 0.0) monthInc else manual
        } else {
            manual
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 25000.0)

    val remainingBalance: StateFlow<Double> = combine(incomes, expenses) { incs, exps ->
        val totalInc = incs.sumOf { it.amount }
        val totalExp = exps.sumOf { it.amount }
        totalInc - totalExp
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val monthNetSavings: StateFlow<Double> = combine(monthIncomeTotal, monthTotal) { inc, exp ->
        inc - exp
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val monthSavingsPercentage: StateFlow<Double> = combine(monthIncomeTotal, monthNetSavings) { inc, savings ->
        if (inc > 0.0) {
            ((savings / inc) * 100.0).coerceIn(-100.0, 100.0)
        } else {
            0.0
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val highestIncomeSource: StateFlow<String> = incomes.map { list ->
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val monthStart = cal.timeInMillis

        val currentMonthIncomes = list.filter { it.date >= monthStart }
        if (currentMonthIncomes.isEmpty()) return@map "None"
        currentMonthIncomes.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
            .maxByOrNull { it.value }?.key ?: "None"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "None")

    val highestIncomeAmount: StateFlow<Double> = incomes.map { list ->
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val monthStart = cal.timeInMillis

        val currentMonthIncomes = list.filter { it.date >= monthStart }
        if (currentMonthIncomes.isEmpty()) return@map 0.0
        currentMonthIncomes.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
            .maxByOrNull { it.value }?.value ?: 0.0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val monthHighestExpenseCategory: StateFlow<String> = expenses.map { list ->
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val monthStart = cal.timeInMillis

        val currentMonthExpenses = list.filter { it.date >= monthStart }
        if (currentMonthExpenses.isEmpty()) return@map "None"
        currentMonthExpenses.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
            .maxByOrNull { it.value }?.key ?: "None"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "None")

    // Daily income totals for the current month
    val dailyCurrentMonthIncomes: StateFlow<Map<Int, Double>> = incomes.map { list ->
        val cal = Calendar.getInstance()
        val currentMonth = cal.get(Calendar.MONTH)
        val currentYear = cal.get(Calendar.YEAR)
        
        list.filter {
            cal.timeInMillis = it.date
            cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
        }.groupBy {
            cal.timeInMillis = it.date
            cal.get(Calendar.DAY_OF_MONTH)
        }.mapValues { entry -> entry.value.sumOf { it.amount } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Monthly income for the current year
    val monthlyCurrentYearIncomes: StateFlow<Map<Int, Double>> = incomes.map { list ->
        val cal = Calendar.getInstance()
        val currentYear = cal.get(Calendar.YEAR)

        list.filter {
            cal.timeInMillis = it.date
            cal.get(Calendar.YEAR) == currentYear
        }.groupBy {
            cal.timeInMillis = it.date
            cal.get(Calendar.MONTH)
        }.mapValues { entry -> entry.value.sumOf { it.amount } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Income category breakdown totals
    val incomeCategoryTotals: StateFlow<Map<String, Double>> = incomes.map { list ->
        list.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val weeklyCurrentMonthIncomes: StateFlow<List<Double>> = incomes.map { list ->
        val cal = Calendar.getInstance()
        val currentMonth = cal.get(Calendar.MONTH)
        val currentYear = cal.get(Calendar.YEAR)
        
        val currentMonthIncomes = list.filter {
            cal.timeInMillis = it.date
            cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
        }
        
        val week1 = 1..7
        val week2 = 8..14
        val week3 = 15..21
        
        var w1 = 0.0
        var w2 = 0.0
        var w3 = 0.0
        var w4 = 0.0
        
        for (inc in currentMonthIncomes) {
            cal.timeInMillis = inc.date
            val day = cal.get(Calendar.DAY_OF_MONTH)
            when (day) {
                in week1 -> w1 += inc.amount
                in week2 -> w2 += inc.amount
                in week3 -> w3 += inc.amount
                else -> w4 += inc.amount
            }
        }
        listOf(w1, w2, w3, w4)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf(0.0, 0.0, 0.0, 0.0))

    val weeklyCurrentMonthExpenses: StateFlow<List<Double>> = expenses.map { list ->
        val cal = Calendar.getInstance()
        val currentMonth = cal.get(Calendar.MONTH)
        val currentYear = cal.get(Calendar.YEAR)
        
        val currentMonthExpenses = list.filter {
            cal.timeInMillis = it.date
            cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
        }
        
        val week1 = 1..7
        val week2 = 8..14
        val week3 = 15..21
        
        var w1 = 0.0
        var w2 = 0.0
        var w3 = 0.0
        var w4 = 0.0
        
        for (exp in currentMonthExpenses) {
            cal.timeInMillis = exp.date
            val day = cal.get(Calendar.DAY_OF_MONTH)
            when (day) {
                in week1 -> w1 += exp.amount
                in week2 -> w2 += exp.amount
                in week3 -> w3 += exp.amount
                else -> w4 += exp.amount
            }
        }
        listOf(w1, w2, w3, w4)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf(0.0, 0.0, 0.0, 0.0))

    fun addIncome(source: String, amount: Double, date: Long, category: String, notes: String, tags: List<String>) {
        viewModelScope.launch {
            val tagsStr = tags.joinToString(",")
            val income = com.example.data.model.Income(
                source = source,
                amount = amount,
                date = date,
                category = category,
                notes = notes,
                tags = tagsStr
            )
            repository.insertIncome(income)
        }
    }

    fun updateIncome(id: Long, source: String, amount: Double, date: Long, category: String, notes: String, tags: List<String>) {
        viewModelScope.launch {
            val tagsStr = tags.joinToString(",")
            val income = com.example.data.model.Income(
                id = id,
                source = source,
                amount = amount,
                date = date,
                category = category,
                notes = notes,
                tags = tagsStr
            )
            repository.updateIncome(income)
        }
    }

    fun deleteIncome(id: Long) {
        viewModelScope.launch {
            repository.deleteIncomeById(id)
        }
    }

    fun updateBudgetPref(dynamic: Boolean) {
        _isDynamicBudget.value = dynamic
        val prefs = getApplication<android.app.Application>().getSharedPreferences("rupee_tracker_backup_prefs", android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean("budget_is_dynamic", dynamic).apply()
        com.example.CurrentMonthStatsWidgetProvider.triggerAllWidgetsUpdate(getApplication())
    }

    fun addCustomIncomeCategory(name: String) {
        val current = _customIncomeCategories.value.toMutableList()
        if (name.isNotBlank() && !current.contains(name) && !defaultIncomeCategories.contains(name)) {
            current.add(name)
            _customIncomeCategories.value = current
            val prefs = getApplication<android.app.Application>().getSharedPreferences("rupee_tracker_backup_prefs", android.content.Context.MODE_PRIVATE)
            prefs.edit().putString("custom_income_categories", current.joinToString(",")).apply()
        }
    }
}
