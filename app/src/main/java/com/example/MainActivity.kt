package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ExpenseViewModel
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.content.Intent

class MainActivity : ComponentActivity() {
    private var triggerAddExpense by mutableStateOf(false)
    private var presetAmount by mutableStateOf("")
    private var currentTab by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val viewModel: ExpenseViewModel = viewModel()

                LaunchedEffect(triggerAddExpense) {
                    if (triggerAddExpense) {
                        currentTab = 1
                    }
                }

                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("app_scaffold"),
                    bottomBar = {
                        NavigationBar(
                            modifier = Modifier.testTag("bottom_nav_bar")
                        ) {
                            NavigationBarItem(
                                selected = currentTab == 0,
                                onClick = { currentTab = 0 },
                                icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                                label = { Text("Dashboard") },
                                modifier = Modifier.testTag("nav_dashboard")
                            )
                            NavigationBarItem(
                                selected = currentTab == 1,
                                onClick = { currentTab = 1 },
                                icon = { Icon(Icons.Default.ReceiptLong, contentDescription = "Ledger") },
                                label = { Text("Expenses") },
                                modifier = Modifier.testTag("nav_expenses")
                            )
                            NavigationBarItem(
                                selected = currentTab == 2,
                                onClick = { currentTab = 2 },
                                icon = { Icon(Icons.Default.Analytics, contentDescription = "Reports") },
                                label = { Text("Visuals") },
                                modifier = Modifier.testTag("nav_reports")
                            )
                            NavigationBarItem(
                                selected = currentTab == 3,
                                onClick = { currentTab = 3 },
                                icon = { Icon(Icons.Default.Category, contentDescription = "Categories") },
                                label = { Text("Sectors") },
                                modifier = Modifier.testTag("nav_categories")
                            )
                            NavigationBarItem(
                                selected = currentTab == 4,
                                onClick = { currentTab = 4 },
                                icon = { Icon(Icons.Default.Storage, contentDescription = "Settings") },
                                label = { Text("Tools") },
                                modifier = Modifier.testTag("nav_tools")
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (currentTab) {
                            0 -> DashboardScreen(
                                viewModel = viewModel,
                                onNavigateToExpenses = { currentTab = 1 }
                            )
                            1 -> ExpensesScreen(
                                viewModel = viewModel,
                                initiallyShowAddDialog = triggerAddExpense,
                                initialAmountPreset = presetAmount,
                                onDialogDismissed = {
                                    triggerAddExpense = false
                                    presetAmount = ""
                                }
                            )
                            2 -> ReportsScreen(
                                viewModel = viewModel
                            )
                            3 -> CategoriesScreen(
                                viewModel = viewModel
                            )
                            4 -> BackupSettingsScreen(
                                viewModel = viewModel
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val act = intent.action
        val extraAction = intent.getStringExtra("action")
        if (act == "com.example.RECORD_EXPENSE" || extraAction == "record_expense") {
            triggerAddExpense = true
            presetAmount = intent.getStringExtra("amount") ?: ""
        }

        val navigateTo = intent.getStringExtra("navigate_to")
        if (navigateTo != null) {
            when (navigateTo) {
                "dashboard" -> currentTab = 0
                "expenses" -> currentTab = 1
                "reports" -> currentTab = 2
                "categories" -> currentTab = 3
                "tools" -> currentTab = 4
            }
        }
    }
}
