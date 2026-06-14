package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Category
import com.example.data.model.Expense
import com.example.ui.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpensesScreen(
    viewModel: ExpenseViewModel,
    modifier: Modifier = Modifier,
    initiallyShowAddDialog: Boolean = false,
    initialAmountPreset: String = "",
    onDialogDismissed: () -> Unit = {}
) {
    val expenses by viewModel.filteredExpenses.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val availableTags by viewModel.availableTags.collectAsStateWithLifecycle()

    var ledgerMode by remember { mutableStateOf("expenses") } // "expenses" or "incomes"
    val incomes by viewModel.filteredIncomes.collectAsStateWithLifecycle()
    var selectedIncomeForEdit by remember { mutableStateOf<com.example.data.model.Income?>(null) }
    
    val customIncomeCategories by viewModel.customIncomeCategories.collectAsStateWithLifecycle()
    val fullIncomeCategories = remember(customIncomeCategories) {
        viewModel.defaultIncomeCategories + customIncomeCategories
    }

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedTag by viewModel.selectedTag.collectAsStateWithLifecycle()

    var showAddEditDialog by remember(initiallyShowAddDialog) { mutableStateOf(initiallyShowAddDialog) }
    var selectedExpenseForEdit by remember { mutableStateOf<Expense?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }

    LaunchedEffect(showAddEditDialog) {
        if (!showAddEditDialog) {
            onDialogDismissed()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("expenses_screen"),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    selectedExpenseForEdit = null
                    selectedIncomeForEdit = null
                    showAddEditDialog = true
                },
                modifier = Modifier.testTag("add_expense_fab"),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = if (ledgerMode == "incomes") "Add Income" else "Add Expense")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search and Filter Bar Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.updateFilters(query = it) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_input"),
                    placeholder = { Text("Search transactions..", fontSize = 14.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", modifier = Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateFilters(query = "") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    )
                )

                FilledTonalIconButton(
                    onClick = { showFilterSheet = true },
                    modifier = Modifier.testTag("filter_button")
                ) {
                    Icon(Icons.Default.FilterList, contentDescription = "Advanced Filters")
                }
            }

            // Premium soft red/green Ledger Mode switch tab row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilterChip(
                    selected = ledgerMode == "expenses",
                    onClick = {
                        ledgerMode = "expenses"
                        viewModel.updateFilters(category = null)
                    },
                    label = { Text("🔴 Expenses Ledger", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.weight(1f).testTag("expenses_ledger_tab")
                )
                FilterChip(
                    selected = ledgerMode == "incomes",
                    onClick = {
                        ledgerMode = "incomes"
                        viewModel.updateFilters(category = null)
                    },
                    label = { Text("🟢 Incomes Ledger", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.weight(1f).testTag("incomes_ledger_tab")
                )
            }

            // Quick Category Filters Row
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { viewModel.updateFilters(category = null) },
                        label = { Text("All") },
                        shape = RoundedCornerShape(20.dp)
                    )
                }
                if (ledgerMode == "incomes") {
                    items(fullIncomeCategories) { catName ->
                        FilterChip(
                            selected = selectedCategory == catName,
                            onClick = { viewModel.updateFilters(category = catName) },
                            label = { Text(catName) },
                            shape = RoundedCornerShape(20.dp)
                        )
                    }
                } else {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.name,
                            onClick = { viewModel.updateFilters(category = cat.name) },
                            label = { Text(cat.name) },
                            shape = RoundedCornerShape(20.dp)
                        )
                    }
                }
            }

            // Active Filters Indicators
            if (selectedCategory != null || selectedTag != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Active Filters:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    
                    if (selectedCategory != null) {
                        InputChip(
                            selected = true,
                            onClick = { viewModel.updateFilters(category = null) },
                            label = { Text(selectedCategory!!) },
                            trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp)) }
                        )
                    }

                    if (selectedTag != null) {
                        InputChip(
                            selected = true,
                            onClick = { viewModel.updateFilters(tag = null) },
                            label = { Text("#$selectedTag") },
                            trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp)) }
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.clearFilters() }) {
                        Text("Reset", fontSize = 12.sp)
                    }
                }
            }

            // Transaction Lists (switchable by ledgerMode)
            if (ledgerMode == "incomes") {
                if (incomes.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.TrendingUp,
                                contentDescription = "Empty Incomes",
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No recorded incomes found",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Tap (+) in the bottom right to record an income source",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(incomes, key = { it.id }) { item ->
                            IncomeLedgerItem(
                                income = item,
                                viewModel = viewModel,
                                onEdit = {
                                    selectedIncomeForEdit = item
                                    selectedExpenseForEdit = null
                                    showAddEditDialog = true
                                },
                                onDelete = {
                                    viewModel.deleteIncome(item.id)
                                }
                            )
                        }
                    }
                }
            } else {
                if (expenses.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = "Empty Expenses",
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No recorded transactions found",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Tap (+) in the bottom right to record an expense",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(expenses, key = { it.id }) { item ->
                            ExpenseLedgerItem(
                                expense = item,
                                viewModel = viewModel,
                                onEdit = {
                                    selectedExpenseForEdit = item
                                    selectedIncomeForEdit = null
                                    showAddEditDialog = true
                                },
                                onDelete = {
                                    viewModel.deleteExpense(item.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Advanced Filters Bottom Dialog Sheet
    if (showFilterSheet) {
        AlertDialog(
            onDismissRequest = { showFilterSheet = false },
            title = { Text("Filter Transactions") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Filter by Custom Tag", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    if (availableTags.isEmpty()) {
                        Text("No custom tags added yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableTags.forEach { tag ->
                                val isSelected = selectedTag == tag
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { 
                                        viewModel.updateFilters(tag = if (isSelected) null else tag)
                                    },
                                    label = { Text("#$tag") }
                                )
                            }
                        }
                    }

                    Divider()

                    Text("Filter by Amount Range", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = viewModel.minAmount.value?.toString() ?: "",
                            onValueChange = {
                                viewModel.updateFilters(min = it.toDoubleOrNull())
                            },
                            label = { Text("Min Amount") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = viewModel.maxAmount.value?.toString() ?: "",
                            onValueChange = {
                                viewModel.updateFilters(max = it.toDoubleOrNull())
                            },
                            label = { Text("Max Amount") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showFilterSheet = false }) {
                    Text("Apply Filters")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.clearFilters()
                        showFilterSheet = false
                    }
                ) {
                    Text("Clear All")
                }
            }
        )
    }

    // Add / Edit Transaction Popup Dialog
    if (showAddEditDialog) {
        val expenseForEdit = selectedExpenseForEdit
        val incomeForEdit = selectedIncomeForEdit
        val isEdit = expenseForEdit != null || incomeForEdit != null
        
        var transactionType by remember {
            mutableStateOf(
                if (incomeForEdit != null) "income"
                else if (expenseForEdit != null) "expense"
                else if (ledgerMode == "incomes") "income"
                else "expense"
            )
        }

        var title by remember { 
            mutableStateOf(
                if (incomeForEdit != null) incomeForEdit.source
                else expenseForEdit?.title ?: ""
            ) 
        }
        var amountStr by remember {
            mutableStateOf(
                if (incomeForEdit != null) {
                    incomeForEdit.amount.toString()
                } else if (expenseForEdit != null) {
                    expenseForEdit.amount.toString()
                } else if (initialAmountPreset.isNotEmpty() && initialAmountPreset != "0") {
                    initialAmountPreset
                } else {
                    ""
                }
            )
        }
        var category by remember { 
            mutableStateOf(
                if (incomeForEdit != null) incomeForEdit.category
                else expenseForEdit?.category ?: (if (transactionType == "income") (fullIncomeCategories.firstOrNull() ?: "Other") else (categories.firstOrNull()?.name ?: "Other"))
            ) 
        }
        
        // Custom tags selection list
        var selectedTagsSet by remember(expenseForEdit, incomeForEdit) {
            val tagsStr = incomeForEdit?.tags ?: expenseForEdit?.tags ?: ""
            val list = tagsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            mutableStateOf(list.toSet())
        }
        var newTagInput by remember { mutableStateOf("") }
        
        // Denomination Map
        // Initializer
        val initialDenominations = remember(expenseForEdit) {
            val map = viewModel.jsonToMap(expenseForEdit?.denominationsJson)
            androidx.compose.runtime.mutableStateMapOf<String, Int>().apply {
                putAll(map)
            }
        }

        // Auto sum denominations value
        val quickSumValue = remember {
            derivedStateOf {
                initialDenominations.entries.sumOf { entry ->
                    val denomId = entry.key
                    val qty = entry.value
                    val value = IndianDenominations.find { it.id == denomId }?.value ?: 0.0
                    value * qty
                }
            }
        }

        // Apply quick sum value automatically to Amount input when it updates
        var lastQuickSum by remember { mutableStateOf(quickSumValue.value) }
        LaunchedEffect(quickSumValue.value) {
            if (quickSumValue.value != lastQuickSum) {
                if (quickSumValue.value > 0.0) {
                    amountStr = quickSumValue.value.toString()
                } else {
                    amountStr = "0.0"
                }
                lastQuickSum = quickSumValue.value
            }
        }

        AlertDialog(
            onDismissRequest = { showAddEditDialog = false },
            title = {
                Column {
                    Text(
                        text = if (isEdit) "✏️ Edit Transaction" else if (transactionType == "income") "💰 Add Income Source" else "📝 Record New Expense",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Fill in the fields below to update your ledger.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    // Type selector when creating a new transaction
                    if (!isEdit) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Transaction Type",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = transactionType == "expense",
                                        onClick = { 
                                            transactionType = "expense"
                                            category = categories.firstOrNull()?.name ?: "Other"
                                        },
                                        label = { Text("🔴 Expense") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilterChip(
                                        selected = transactionType == "income",
                                        onClick = { 
                                            transactionType = "income"
                                            category = fullIncomeCategories.firstOrNull() ?: "Other"
                                        },
                                        label = { Text("🟢 Income") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // SECTION 1: BASIC DETAILS
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                            ),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = if (transactionType == "income") "Income Details" else "General Information",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                
                                OutlinedTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    label = { Text(if (transactionType == "income") "Income Source (e.g., Salary, Freelance)" else "Expense Title (e.g., Dinner, Chai)") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("title_input"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                    )
                                )
                                
                                OutlinedTextField(
                                    value = amountStr,
                                    onValueChange = { amountStr = it },
                                    label = { Text("Amount (INR ₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("amount_input"),
                                    singleLine = true,
                                    leadingIcon = {
                                        Text(
                                            text = "₹",
                                            fontWeight = FontWeight.Black,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                    )
                                )
                            }
                        }
                    }

                    // SECTION 2: INDIAN CURRENCY QUICK-ADD
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                            ),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "💰 Cash Calculator",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (quickSumValue.value > 0.0) {
                                        TextButton(
                                            onClick = { initialDenominations.clear() },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Clear All",
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Clear All",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.error,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "Hold cash on hand? Click denominations to build counts. Tap buttons or steppers to increase/decrease.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )

                                // Coins
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Text(
                                        text = "COINS",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(start = 8.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                    )
                                }
                                
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(vertical = 4.dp)
                                ) {
                                    items(IndianDenominations.filter { it.type == DenominationType.COIN }) { denom ->
                                        val qty = initialDenominations[denom.id] ?: 0
                                        DenominationSelectorItem(
                                            label = denom.label,
                                            qty = qty,
                                            isCoin = true,
                                            denomId = denom.id,
                                            onIncrement = {
                                                initialDenominations[denom.id] = qty + 1
                                            },
                                            onDecrement = {
                                                if (qty > 0) {
                                                    initialDenominations[denom.id] = qty - 1
                                                }
                                            }
                                        )
                                    }
                                }

                                // Notes
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    Text(
                                        text = "BANK NOTES",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(start = 8.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                    )
                                }

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(vertical = 4.dp)
                                ) {
                                    items(IndianDenominations.filter { it.type == DenominationType.NOTE }) { denom ->
                                        val qty = initialDenominations[denom.id] ?: 0
                                        DenominationSelectorItem(
                                            label = denom.label,
                                            qty = qty,
                                            isCoin = false,
                                            denomId = denom.id,
                                            onIncrement = {
                                                initialDenominations[denom.id] = qty + 1
                                            },
                                            onDecrement = {
                                                if (qty > 0) {
                                                    initialDenominations[denom.id] = qty - 1
                                                }
                                            }
                                        )
                                    }
                                }

                                if (quickSumValue.value > 0.0) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Calculate,
                                                    contentDescription = "Calculated",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Auto-Calculated Total:",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                            Text(
                                                text = "₹${quickSumValue.value.toInt()}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // SECTION 3: CATEGORIES & TAGS
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                            ),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Categorization & Tags",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Text(
                                    text = "Select Category:",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (transactionType == "income") {
                                        items(fullIncomeCategories) { catName ->
                                            val isSelected = category == catName
                                            val iconVec = when (catName.lowercase()) {
                                                "salary" -> Icons.Default.Work
                                                "freelance" -> Icons.Default.Computer
                                                "business" -> Icons.Default.Storefront
                                                "loan" -> Icons.Default.Handshake
                                                "gift" -> Icons.Default.CardGiftcard
                                                "bonus" -> Icons.Default.MilitaryTech
                                                "interest" -> Icons.Default.Percent
                                                "refund" -> Icons.Default.Undo
                                                else -> Icons.Default.TrendingUp
                                            }
                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { category = catName },
                                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                border = if (isSelected) null else androidx.compose.foundation.BorderStroke(
                                                    width = 1.dp,
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = iconVec,
                                                        contentDescription = catName,
                                                        modifier = Modifier.size(16.dp),
                                                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = catName,
                                                        fontSize = 12.sp,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        items(categories) { cat ->
                                            val isSelected = category == cat.name
                                            val iconVec = getCategoryIcon(cat.iconName)
                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { category = cat.name },
                                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                border = if (isSelected) null else androidx.compose.foundation.BorderStroke(
                                                    width = 1.dp,
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = iconVec,
                                                        contentDescription = cat.name,
                                                        modifier = Modifier.size(16.dp),
                                                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = cat.name,
                                                        fontSize = 12.sp,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (transactionType == "income") {
                                    var customIncomeCatInput by remember { mutableStateOf("") }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = customIncomeCatInput,
                                            onValueChange = { customIncomeCatInput = it },
                                            label = { Text("Create Custom Category", fontSize = 11.sp) },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        Button(
                                            onClick = {
                                                val clean = customIncomeCatInput.trim()
                                                if (clean.isNotEmpty()) {
                                                    viewModel.addCustomIncomeCategory(clean)
                                                    category = clean
                                                    customIncomeCatInput = ""
                                                }
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Add", fontSize = 11.sp)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Select Tags (Tap to toggle):",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (selectedTagsSet.isNotEmpty()) {
                                        TextButton(
                                            onClick = { selectedTagsSet = emptySet() },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Text("Clear Tags", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                val defaultPopularTags = listOf("chai", "taxi", "groceries", "dinner", "auto", "metro", "medicine", "gift", "rent", "clothes", "entertainment", "bills")
                                val popularTagsList = (availableTags + defaultPopularTags).distinct()

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    popularTagsList.forEach { tag ->
                                        val isSelected = selectedTagsSet.contains(tag)
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                selectedTagsSet = if (isSelected) {
                                                    selectedTagsSet - tag
                                                } else {
                                                    selectedTagsSet + tag
                                                }
                                            },
                                            label = { Text("#$tag") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = newTagInput,
                                        onValueChange = { newTagInput = it },
                                        label = { Text("Create Custom Tag") },
                                        placeholder = { Text("e.g. travel, dinner") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tags_input"),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                        )
                                    )

                                    Button(
                                        onClick = {
                                            val clean = newTagInput.trim().lowercase().replace("#", "")
                                            if (clean.isNotEmpty()) {
                                                selectedTagsSet = selectedTagsSet + clean
                                                newTagInput = ""
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(56.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add Tag",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountStr.toDoubleOrNull() ?: 0.0
                        if (title.isNotEmpty() && amt > 0.0) {
                            val tagList = selectedTagsSet.toList()
                            val denomMap = initialDenominations.toMap()

                            if (transactionType == "income") {
                                if (isEdit) {
                                    incomeForEdit?.let { idx ->
                                        viewModel.updateIncome(
                                            id = idx.id,
                                            source = title,
                                            amount = amt,
                                            date = idx.date,
                                            category = category,
                                            notes = idx.notes,
                                            tags = tagList
                                        )
                                    }
                                } else {
                                    viewModel.addIncome(
                                        source = title,
                                        amount = amt,
                                        date = System.currentTimeMillis(),
                                        category = category,
                                        notes = "",
                                        tags = tagList
                                    )
                                }
                            } else {
                                if (isEdit) {
                                    viewModel.updateExpense(
                                        expenseForEdit!!.id,
                                        title,
                                        amt,
                                        expenseForEdit.date,
                                        category,
                                        tagList,
                                        denomMap
                                    )
                                } else {
                                    viewModel.addExpense(
                                        title,
                                        amt,
                                        System.currentTimeMillis(),
                                        category,
                                        tagList,
                                        denomMap
                                    )
                                }
                            }
                            showAddEditDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_expense_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (isEdit) "Update Entry" else if (transactionType == "income") "Save Income" else "Save Expense")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddEditDialog = false },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
fun DenominationSelectorItem(
    label: String,
    qty: Int,
    isCoin: Boolean,
    denomId: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeBgColor = if (isCoin) {
        RupeeCoinGold
    } else {
        getNoteBgColor(denomId, isActive = true)
    }
    
    val bgColor = if (qty > 0) activeBgColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val contentColor = if (qty > 0) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant
    
    Surface(
        modifier = modifier
            .width(100.dp)
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp)),
        color = bgColor,
        tonalElevation = if (qty > 0) 4.dp else 0.dp,
        border = if (qty > 0) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
    ) {
        if (qty == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onIncrement() }
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = label,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor
                    )
                    Text(
                        text = if (isCoin) "Coin" else "Note",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.sp,
                        color = contentColor.copy(alpha = 0.6f)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier
                        .size(24.dp)
                        .background(Color.White.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Decrease",
                        tint = Color.Black,
                        modifier = Modifier.size(12.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = label,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 11.sp,
                        color = Color.Black
                    )
                    Text(
                        text = "x$qty",
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = Color.Black
                    )
                }

                IconButton(
                    onClick = onIncrement,
                    modifier = Modifier
                        .size(24.dp)
                        .background(Color.White.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Increase",
                        tint = Color.Black,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

fun getCategoryIcon(iconName: String): androidx.compose.ui.graphics.vector.ImageVector {
    return when (iconName) {
        "restaurant" -> Icons.Default.Restaurant
        "directions_tram" -> Icons.Default.DirectionsTransit
        "shopping_basket" -> Icons.Default.ShoppingBasket
        "home" -> Icons.Default.Home
        "bolt" -> Icons.Default.Bolt
        "shopping_bag" -> Icons.Default.ShoppingBag
        "movie" -> Icons.Default.Movie
        "medical_services" -> Icons.Default.MedicalServices
        "school" -> Icons.Default.School
        "payments" -> Icons.Default.Payment
        "card_giftcard" -> Icons.Default.CardGiftcard
        "flight" -> Icons.Default.Flight
        "sports_esports" -> Icons.Default.SportsEsports
        "build" -> Icons.Default.Build
        else -> Icons.Default.Payment
    }
}

@Composable
fun getNoteBgColor(denomId: String, isActive: Boolean): Color {
    if (!isActive) return MaterialTheme.colorScheme.surfaceVariant
    return when (denomId) {
        "N_500" -> RupeeNote500
        "N_100" -> RupeeNote100
        "N_50" -> RupeeNote50
        "N_10" -> RupeeNote10
        else -> Color(0xFFFCD34D) // Amber for 20 etc.
    }
}

@Composable
fun ExpenseLedgerItem(
    expense: Expense,
    viewModel: ExpenseViewModel,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Category Icon Block
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                val icon = when (expense.category.lowercase()) {
                    "food & chai", "chai" -> Icons.Default.Restaurant
                    "auto/metro fare", "transport" -> Icons.Default.DirectionsTransit
                    "groceries" -> Icons.Default.ShoppingBasket
                    "rent & maid" -> Icons.Default.Home
                    "utility bills" -> Icons.Default.Bolt
                    "shopping" -> Icons.Default.ShoppingBag
                    "entertainment" -> Icons.Default.Movie
                    "medical & health" -> Icons.Default.MedicalServices
                    else -> Icons.Default.Payment
                }
                Icon(
                    imageVector = icon,
                    contentDescription = expense.category,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = expense.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                
                Text(
                    text = "${expense.category} • ${SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(expense.date))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Render tags list
                if (expense.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        expense.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "#$tag",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                // Render denominations used preview if any
                val deMap = viewModel.jsonToMap(expense.denominationsJson).filterValues { it > 0 }
                if (deMap.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("💵 cash:", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                        deMap.forEach { (id, qty) ->
                            val label = IndianDenominations.find { it.id == id }?.label ?: id
                            Text("[$label x$qty]", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // Price tag & Control actions
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "₹${String.format("%.1f", expense.amount)}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(24.dp).testTag("edit_expense_btn")) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(24.dp).testTag("delete_expense_btn")) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun IncomeLedgerItem(
    income: com.example.data.model.Income,
    viewModel: ExpenseViewModel,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Category Icon Block for Income (themed in green container)
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE8F5E9)), // Subtle green
                contentAlignment = Alignment.Center
            ) {
                val icon = when (income.category.lowercase()) {
                    "salary" -> Icons.Default.Work
                    "freelance" -> Icons.Default.Computer
                    "business" -> Icons.Default.Storefront
                    "loan" -> Icons.Default.Handshake
                    "gift" -> Icons.Default.CardGiftcard
                    "bonus" -> Icons.Default.MilitaryTech
                    "interest" -> Icons.Default.Percent
                    "refund" -> Icons.Default.Undo
                    else -> Icons.Default.TrendingUp
                }
                Icon(
                    imageVector = icon,
                    contentDescription = income.category,
                    tint = Color(0xFF2E7D32), // Deep green
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = income.source,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                
                Text(
                    text = "${income.category} • ${SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(income.date))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Render tags list
                if (income.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        income.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "#$tag",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Price tag & Control actions
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "+ ₹${String.format("%.1f", income.amount)}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = Color(0xFF2E7D32) // Styled green for positive flow
                )
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(24.dp).testTag("edit_income_btn")) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(24.dp).testTag("delete_income_btn")) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
