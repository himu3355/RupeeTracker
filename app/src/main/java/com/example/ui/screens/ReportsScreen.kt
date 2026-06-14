package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.ExpenseViewModel
import com.example.ui.IndianDenominations
import com.example.ui.components.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ReportsScreen(
    viewModel: ExpenseViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    
    val expenses by viewModel.filteredExpenses.collectAsStateWithLifecycle()
    val allExpensesForStack by viewModel.expenses.collectAsStateWithLifecycle()
    val categoryTotals by viewModel.categoryTotals.collectAsStateWithLifecycle()
    val tagTotals by viewModel.tagTotals.collectAsStateWithLifecycle()
    val denominationUsage by viewModel.denominationUsage.collectAsStateWithLifecycle()

    val dailyCurrentMonthExpenses by viewModel.dailyCurrentMonthExpenses.collectAsStateWithLifecycle()
    val monthlyCurrentYearExpenses by viewModel.monthlyCurrentYearExpenses.collectAsStateWithLifecycle()

    val momGrowth by viewModel.monthOverMonthGrowth.collectAsStateWithLifecycle()
    val yoyGrowth by viewModel.yearOverYearGrowth.collectAsStateWithLifecycle()

    val startDate by viewModel.startDate.collectAsStateWithLifecycle()
    val endDate by viewModel.endDate.collectAsStateWithLifecycle()

    var showExportResultDialog by remember { mutableStateOf(false) }
    var exportFormatSelected by remember { mutableStateOf("CSV") }
    var generatedExportText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("reports_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Range & Summary Header Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📊 Custom Financial Auditing",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        
                        // Range Indicator Reset option
                        if (startDate != null || endDate != null) {
                            TextButton(onClick = { viewModel.updateFilters(start = null, end = null) }) {
                                Text("Reset Range", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Viewing details from: " + getRangeLabel(startDate, endDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Custom Date filtering triggers
                        Button(
                            onClick = {
                                // 7-day filter mock trigger
                                val cal = Calendar.getInstance()
                                val end = cal.timeInMillis
                                cal.add(Calendar.DAY_OF_YEAR, -7)
                                viewModel.updateFilters(start = cal.timeInMillis, end = end)
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (startDate != null && endDate != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.primary
                            ),
                            contentPadding = PaddingValues(4.dp)
                        ) {
                            Text("Last 7 Days", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                        }

                        Button(
                            onClick = {
                                // 30-day filter trigger
                                val cal = Calendar.getInstance()
                                val end = cal.timeInMillis
                                cal.add(Calendar.DAY_OF_YEAR, -30) // -30 days
                                viewModel.updateFilters(start = cal.timeInMillis, end = end)
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (startDate != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else MaterialTheme.colorScheme.primary
                            ),
                            contentPadding = PaddingValues(4.dp)
                        ) {
                            Text("Last 30 Days", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        // Export Actions Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Export Ledger Accounts",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Save as CSV/Excel ready spreadsheets",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                exportFormatSelected = "CSV"
                                generatedExportText = viewModel.generateExportDataString("CSV")
                                showExportResultDialog = true
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Text("CSV", fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                exportFormatSelected = "EXCEL"
                                generatedExportText = viewModel.generateExportDataString("EXCEL")
                                showExportResultDialog = true
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Text("Excel", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // MoM & YoY growth comparison cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ComparisonCard(
                    title = "Month-over-Month (MoM)",
                    percentage = momGrowth,
                    modifier = Modifier.weight(1f)
                )

                ComparisonCard(
                    title = "Year-over-Year (YoY)",
                    percentage = yoyGrowth,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // LINE CHART: Trend over time
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Cash Spending Trend Wave",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    val trendList = dailyCurrentMonthExpenses.toList()
                        .sortedBy { it.first }
                        .map { (day, sum) -> Pair("Day $day", sum) }

                    if (trendList.isEmpty()) {
                        Box(modifier = Modifier.height(150.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("Insufficient data this month", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        InteractiveLineChart(data = trendList)
                    }
                }
            }
        }

        // BAR CHART: This Year months
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Monthly Spending Flow (Current Year)",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    val monthsListStr = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                    val yearData = monthsListStr.mapIndexed { idx, label ->
                        label to (monthlyCurrentYearExpenses[idx] ?: 0.0)
                    }.toMap()

                    InteractiveBarChart(data = yearData)
                }
            }
        }

        // STACKED BAR CHART: Category stacked by month
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Sector Distributions over Months",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    val cats = categoryTotals.keys.toList()
                    CategoryStackedBarChart(expenses = allExpensesForStack, categories = cats)
                }
            }
        }

        // TAG WISE REPORT
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Metric Spend by Tags (Selected Range)",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    if (tagTotals.isEmpty()) {
                        Text(
                            text = "No recorded tag items inside selected filters",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        tagTotals.toList().sortedByDescending { it.second }.forEach { (name, total) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Tag,
                                        contentDescription = "Tag",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                }
                                Text(text = "₹${String.format("%.2f", total)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                            Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        }
                    }
                }
            }
        }

        // CASH DENOMINATION ANALYSIS REPORT
        item {
            Text(
                text = "🪙 Cash Denomination Usage Analysis",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        val maxDenomQty = denominationUsage.values.maxOfOrNull { it.first } ?: 1
        val usedDenoms = IndianDenominations.map { d ->
            val info = denominationUsage[d.id] ?: Pair(0, 0.0)
            d to info
        }.sortedByDescending { it.second.first } // order by frequency

        items(usedDenoms) { (denom, info) ->
            DenominationUsageCard(
                denom = denom,
                count = info.first,
                totalSpent = info.second,
                maxCount = maxDenomQty
            )
        }
    }

    // Export Result PopUp Dialog
    if (showExportResultDialog) {
        val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
        
        AlertDialog(
            onDismissRequest = { showExportResultDialog = false },
            title = { Text("$exportFormatSelected Export Ready", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Review standard export details. Tap 'Copy' to paste into spreadsheets, or 'Share' to send directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Box(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = generatedExportText,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 15,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(generatedExportText))
                        showExportResultDialog = false
                    },
                    modifier = Modifier.testTag("copy_export_button")
                ) {
                    Text("Copy")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            val sendIntent: Intent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, generatedExportText)
                                type = "text/plain"
                            }
                            val shareIntent = Intent.createChooser(sendIntent, "Share Rupee Tracker Ledger")
                            context.startActivity(shareIntent)
                        }
                    ) {
                        Text("Share")
                    }
                    TextButton(onClick = { showExportResultDialog = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}

fun getRangeLabel(start: Long?, end: Long?): String {
    if (start == null && end == null) return "All Historic Entries"
    val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    val sLabel = if (start != null) sdf.format(Date(start)) else "Beginning"
    val eLabel = if (end != null) sdf.format(Date(end)) else "Today"
    return "$sLabel to $eLabel"
}

@Composable
fun ComparisonCard(
    title: String,
    percentage: Double,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))

            val isIncrease = percentage > 0.0
            val color = if (isIncrease) Color(0xFFF87171) else Color(0xFF34D399) // Red for increase expense, green for savings!
            val trendText = if (isIncrease) "Increase ▲" else "Reduction  ▼"

            Text(
                text = String.format("%.1f%%", Math.abs(percentage)),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = color
            )
            Text(
                text = trendText,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
        }
    }
}
