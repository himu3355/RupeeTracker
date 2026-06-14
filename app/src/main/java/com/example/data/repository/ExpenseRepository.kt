package com.example.data.repository

import com.example.data.local.ExpenseDao
import com.example.data.local.CategoryDao
import com.example.data.local.RecurringExpenseDao
import com.example.data.model.Category
import com.example.data.model.Expense
import com.example.data.model.RecurringExpense
import kotlinx.coroutines.flow.Flow
import com.example.data.local.IncomeDao
import com.example.data.model.Income
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.onEach

class ExpenseRepository(
    private val expenseDao: ExpenseDao,
    private val categoryDao: CategoryDao,
    private val recurringExpenseDao: RecurringExpenseDao,
    private val incomeDao: IncomeDao
) {
    val allExpenses: Flow<List<Expense>> = expenseDao.getAllExpenses()
    val allCategories: Flow<List<Category>> = categoryDao.getAllCategories()
    val allRecurringExpenses: Flow<List<RecurringExpense>> = recurringExpenseDao.getAllRecurringExpenses()
    val allIncomes: Flow<List<Income>> = incomeDao.getAllIncomes()

    suspend fun getIncomeById(id: Long): Income? {
        return incomeDao.getIncomeById(id)
    }

    suspend fun insertIncome(income: Income): Long {
        return incomeDao.insertIncome(income)
    }

    suspend fun updateIncome(income: Income) {
        incomeDao.updateIncome(income)
    }

    suspend fun deleteIncome(income: Income) {
        incomeDao.deleteIncome(income)
    }

    suspend fun deleteIncomeById(id: Long) {
        incomeDao.deleteIncomeById(id)
    }

    suspend fun deleteAllIncomes() {
        incomeDao.deleteAllIncomes()
    }

    suspend fun getExpenseById(id: Long): Expense? {
        return expenseDao.getExpenseById(id)
    }

    suspend fun insertExpense(expense: Expense): Long {
        return expenseDao.insertExpense(expense)
    }

    suspend fun updateExpense(expense: Expense) {
        expenseDao.updateExpense(expense)
    }

    suspend fun deleteExpense(expense: Expense) {
        expenseDao.deleteExpense(expense)
    }

    suspend fun deleteExpenseById(id: Long) {
        expenseDao.deleteExpenseById(id)
    }

    suspend fun deleteAllExpenses() {
        expenseDao.deleteAllExpenses()
    }

    suspend fun insertCategory(category: Category): Long {
        return categoryDao.insertCategory(category)
    }

    suspend fun deleteCategory(category: Category) {
        categoryDao.deleteCategory(category)
    }

    suspend fun updateCategoryBudget(categoryId: Long, budget: Double) {
        categoryDao.updateCategoryBudget(categoryId, budget)
    }

    suspend fun insertRecurringExpense(recurringExpense: RecurringExpense): Long {
        return recurringExpenseDao.insertRecurringExpense(recurringExpense)
    }

    suspend fun updateRecurringExpense(recurringExpense: RecurringExpense) {
        recurringExpenseDao.updateRecurringExpense(recurringExpense)
    }

    suspend fun deleteRecurringExpenseById(id: Long) {
        recurringExpenseDao.deleteRecurringExpenseById(id)
    }

    // Pre-populate default Indian expense categories
    suspend fun populateDefaultCategoriesIfEmpty() {
        // Collect first item of categories list to check if empty
        val existing = allCategories.firstOrNull() ?: emptyList()
        if (existing.isEmpty()) {
            val defaults = listOf(
                Category(name = "Food & Chai", iconName = "restaurant", isCustom = false),
                Category(name = "Auto/Metro Fare", iconName = "directions_tram", isCustom = false),
                Category(name = "Groceries", iconName = "shopping_basket", isCustom = false),
                Category(name = "Rent & Maid", iconName = "home", isCustom = false),
                Category(name = "Utility Bills", iconName = "bolt", isCustom = false),
                Category(name = "Shopping", iconName = "shopping_bag", isCustom = false),
                Category(name = "Entertainment", iconName = "movie", isCustom = false),
                Category(name = "Medical & Health", iconName = "medical_services", isCustom = false),
                Category(name = "Education", iconName = "school", isCustom = false),
                Category(name = "Other Fees", iconName = "payments", isCustom = false)
            )
            categoryDao.insertAll(defaults)
        }
    }
}
