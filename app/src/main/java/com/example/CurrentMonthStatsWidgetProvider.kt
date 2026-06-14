package com.example

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.widget.RemoteViews
import com.example.data.local.AppDatabase
import com.example.data.model.Expense
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

class CurrentMonthStatsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateAppWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == ACTION_REFRESH) {
            triggerAllWidgetsUpdate(context)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.example.widget.REFRESH_STATS"

        fun triggerAllWidgetsUpdate(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, CurrentMonthStatsWidgetProvider::class.java)
            val ids = appWidgetManager.getAppWidgetIds(thisWidget)
            val intent = Intent(context, CurrentMonthStatsWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }

        private fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minWidth = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
            val minHeight = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0

            // Determine size-dependent layout
            val layoutId = when {
                minWidth >= 250 && minHeight >= 160 -> R.layout.current_month_stats_widget_large
                minWidth >= 180 -> R.layout.current_month_stats_widget_medium
                else -> R.layout.current_month_stats_widget_small
            }

            val views = RemoteViews(context.packageName, layoutId)

            // Setup common navigation and action intents
            setupActions(context, views)

            // Fetch sqlite data on IO thread and bind
            val db = AppDatabase.getDatabase(context)
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    // Current month dates range
                    val cal = Calendar.getInstance()
                    val currentYear = cal.get(Calendar.YEAR)
                    val currentMonth = cal.get(Calendar.MONTH) // 0-based

                    val startCal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, currentYear)
                        set(Calendar.MONTH, currentMonth)
                        set(Calendar.DAY_OF_MONTH, 1)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val currentMonthStart = startCal.timeInMillis

                    val endCal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, currentYear)
                        set(Calendar.MONTH, currentMonth)
                        set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                    }
                    val currentMonthEnd = endCal.timeInMillis

                    // Past month dates range
                    val pastStartCal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, currentYear)
                        set(Calendar.MONTH, currentMonth - 1)
                        set(Calendar.DAY_OF_MONTH, 1)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    if (currentMonth == 0) {
                        pastStartCal.set(Calendar.YEAR, currentYear - 1)
                        pastStartCal.set(Calendar.MONTH, 11)
                    }
                    val pastMonthStart = pastStartCal.timeInMillis

                    val pastEndCal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, pastStartCal.get(Calendar.YEAR))
                        set(Calendar.MONTH, pastStartCal.get(Calendar.MONTH))
                        set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                    }
                    val pastMonthEnd = pastEndCal.timeInMillis

                    val currentExpenses = db.expenseDao().getExpensesInTimeRange(currentMonthStart, currentMonthEnd)
                    val pastExpenses = db.expenseDao().getExpensesInTimeRange(pastMonthStart, pastMonthEnd)

                    val currentIncomes = db.incomeDao().getIncomesInTimeRange(currentMonthStart, currentMonthEnd)
                    val pastIncomes = db.incomeDao().getIncomesInTimeRange(pastMonthStart, pastMonthEnd)

                    // Stored budget limit
                    val prefs = context.getSharedPreferences("rupee_tracker_backup_prefs", Context.MODE_PRIVATE)
                    val monthlyBudget = prefs.getFloat("monthly_budget", 25000f).toDouble()
                    val isDynamic = prefs.getBoolean("budget_is_dynamic", true)

                    // Compute stats
                    val totalIncome = currentIncomes.sumOf { it.amount }
                    val totalSpend = currentExpenses.sumOf { it.amount }
                    val txnsCount = currentExpenses.size + currentIncomes.size

                    // Budget tracking limit choice
                    val budgetLimit = if (isDynamic) {
                        if (totalIncome > 0.0) totalIncome else monthlyBudget
                    } else {
                        monthlyBudget
                    }

                    // Average daily spending
                    val currentDay = cal.get(Calendar.DAY_OF_MONTH)
                    val avgDaily = totalSpend / currentDay

                    // Month peak
                    val peakExpense = currentExpenses.maxByOrNull { it.amount }
                    val peakAmount = peakExpense?.amount ?: 0.0
                    val peakTitle = peakExpense?.title ?: "None"

                    // Top income category / source
                    val topIncomeSource = currentIncomes.groupBy { it.category }
                        .mapValues { entry -> entry.value.sumOf { it.amount } }
                        .maxByOrNull { it.value }?.key ?: "None"

                    // Multi-category & tags processing
                    val categoryGroups = currentExpenses.groupBy { it.category }
                    val categorySums = categoryGroups.mapValues { entry -> entry.value.sumOf { it.amount } }
                    val topCategoryEntry = categorySums.maxByOrNull { it.value }
                    val topCategoryName = topCategoryEntry?.key ?: "No category"
                    val topCategoryAmount = topCategoryEntry?.value ?: 0.0

                    // Transaction counts for categories/tags frequency
                    val categoryCounts = categoryGroups.mapValues { it.value.size }
                    val topCategoryByFreq = categoryCounts.maxByOrNull { it.value }?.key ?: "None"

                    val tagCounts = currentExpenses.flatMap { it.tags.split(",") }
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && it != "widget" }
                        .groupBy { it }
                        .mapValues { it.value.size }
                    val topTagByFreq = tagCounts.maxByOrNull { it.value }?.key

                    val topVibe = if (topTagByFreq != null && (tagCounts[topTagByFreq] ?: 0) > (categoryCounts[topCategoryByFreq] ?: 0)) {
                        "#$topTagByFreq"
                    } else {
                        topCategoryByFreq
                    }

                    // Monthly increase/decrease comparison
                    val pastTotalSpend = pastExpenses.sumOf { it.amount }
                    val comparePercent = if (pastTotalSpend > 0.0) {
                        ((totalSpend - pastTotalSpend) / pastTotalSpend) * 100.0
                    } else {
                        0.0
                    }

                    // Budget Progress Percentage
                    val budgetProgress = if (budgetLimit > 0.0) {
                        ((totalSpend / budgetLimit) * 100.0).coerceIn(0.0, 100.0).toInt()
                    } else {
                        0
                    }

                    // Split expenses into weeks
                    val weeklySpent = calculateWeeklySpending(currentExpenses, currentMonthStart)

                    // Format top 3 categories percentage string for large widget
                    val topCategoriesText = if (categorySums.isNotEmpty()) {
                        val sortedCats = categorySums.entries.sortedByDescending { it.value }.take(3)
                        val totalSum = categorySums.values.sumOf { it }
                        val summaryText = sortedCats.joinToString(", ") { entry ->
                            val pct = if (totalSum > 0) ((entry.value / totalSum) * 100).toInt() else 0
                            "${entry.key} ($pct%)"
                        }
                        "Sectors: $summaryText"
                    } else {
                        "Sectors: No entries"
                    }

                    // Update UI components on Main thread
                    CoroutineScope(Dispatchers.Main).launch {
                        bindWidgetData(
                            context,
                            appWidgetManager,
                            appWidgetId,
                            layoutId,
                            views,
                            totalIncome,
                            totalSpend,
                            txnsCount,
                            avgDaily,
                            comparePercent,
                            budgetLimit,
                            budgetProgress,
                            topCategoryName,
                            topCategoryAmount,
                            topVibe,
                            peakAmount,
                            peakTitle,
                            topCategoriesText,
                            weeklySpent,
                            topIncomeSource
                        )
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        private fun calculateWeeklySpending(expenses: List<Expense>, monthStart: Long): List<Double> {
            val week1 = monthStart + (7L * 24 * 60 * 60 * 1000)
            val week2 = week1 + (7L * 24 * 60 * 60 * 1000)
            val week3 = week2 + (7L * 24 * 60 * 60 * 1000)

            var w1Sum = 0.0
            var w2Sum = 0.0
            var w3Sum = 0.0
            var w4Sum = 0.0

            for (exp in expenses) {
                val t = exp.date
                when {
                    t < week1 -> w1Sum += exp.amount
                    t < week2 -> w2Sum += exp.amount
                    t < week3 -> w3Sum += exp.amount
                    else -> w4Sum += exp.amount
                }
            }
            return listOf(w1Sum, w2Sum, w3Sum, w4Sum)
        }

        private fun setupActions(context: Context, views: RemoteViews) {
            // Refresh click action
            val refreshIntent = Intent(context, CurrentMonthStatsWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPI = PendingIntent.getBroadcast(
                context,
                201,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_action_refresh, refreshPI)

            // History Action (opens app and navigate to Expenses tab)
            val historyIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("navigate_to", "expenses")
            }
            val historyPI = PendingIntent.getActivity(
                context,
                202,
                historyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_action_history, historyPI)

            // Reports Action (opens app and navigate to Visuals tab)
            val reportsIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("navigate_to", "reports")
            }
            val reportsPI = PendingIntent.getActivity(
                context,
                203,
                reportsIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_action_reports, reportsPI)

            // Budget Action (opens app and navigate to Dashboard/Sectors)
            val budgetIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("navigate_to", "dashboard")
            }
            val budgetPI = PendingIntent.getActivity(
                context,
                204,
                budgetIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_action_budget, budgetPI)
        }

        private fun bindWidgetData(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            layoutId: Int,
            views: RemoteViews,
            totalIncome: Double,
            totalSpend: Double,
            txnsCount: Int,
            avgDaily: Double,
            comparePercent: Double,
            monthlyBudget: Double,
            budgetProgress: Int,
            topCategoryName: String,
            topCategoryAmount: Double,
            topVibe: String,
            peakAmount: Double,
            peakTitle: String,
            topCategoriesText: String,
            weeklySpent: List<Double>,
            topIncomeSource: String
        ) {
            val netSavings = totalIncome - totalSpend
            val savingsPercent = if (totalIncome > 0) ((netSavings / totalIncome) * 100.0) else 0.0
            val remainingBal = netSavings

            // Bind values based on selected layout
            when (layoutId) {
                R.layout.current_month_stats_widget_small -> {
                    views.setTextViewText(R.id.widget_total_spend_small, "Exps: ₹${totalSpend.toInt()}")
                    views.setTextViewText(R.id.widget_txns_count_small, "Bal: ₹${remainingBal.toInt()} (${savingsPercent.toInt()}% sv)")
                    views.setTextViewText(R.id.widget_budget_label_small, "Budget Used: $budgetProgress% (Limit: ₹${monthlyBudget.toInt()})")
                    views.setProgressBar(R.id.widget_budget_progress_small, 100, budgetProgress, false)
                }
                R.layout.current_month_stats_widget_medium -> {
                    views.setTextViewText(R.id.widget_total_spend_medium, "Bal: ₹${remainingBal.toInt()}")
                    views.setTextViewText(R.id.widget_top_category_medium, "In: ₹${totalIncome.toInt()} | Out: ₹${totalSpend.toInt()}")
                    
                    val changeStr = "Savings: ₹${netSavings.toInt()} (${savingsPercent.toInt()}%)"
                    views.setTextColor(R.id.widget_monthly_compare_medium, if (netSavings >= 0) Color.parseColor("#FF34D399") else Color.parseColor("#FFF87171"))
                    views.setTextViewText(R.id.widget_monthly_compare_medium, changeStr)

                    views.setTextViewText(R.id.widget_budget_label_medium, "Budget Usage: $budgetProgress% of ₹${monthlyBudget.toInt()}")
                    views.setProgressBar(R.id.widget_budget_progress_medium, 100, budgetProgress, false)

                    // Draw mini week bar chart
                    val chartBitmap = drawMiniBarChart(context, weeklySpent)
                    views.setImageViewBitmap(R.id.widget_chart_medium, chartBitmap)
                }
                R.layout.current_month_stats_widget_large -> {
                    views.setTextViewText(R.id.widget_total_spend_large, "Bal: ₹${remainingBal.toInt()}")
                    
                    val changeStr = "In: ₹${totalIncome.toInt()}  |  Out: ₹${totalSpend.toInt()}"
                    views.setTextColor(R.id.widget_monthly_compare_large, Color.parseColor("#FFD0BCFF"))
                    views.setTextViewText(R.id.widget_monthly_compare_large, changeStr)

                    views.setTextViewText(R.id.widget_txns_count_large, "Savings: ₹${netSavings.toInt()} (${savingsPercent.toInt()}% Rate)")
                    views.setTextViewText(R.id.widget_avg_daily_large, "Top Spend: $topCategoryName (₹${topCategoryAmount.toInt()})")
                    views.setTextViewText(R.id.widget_highest_expense_large, "Top Inc: $topIncomeSource")

                    val remainingBudget = (monthlyBudget - totalSpend).coerceAtLeast(0.0).toInt()
                    views.setTextViewText(R.id.widget_budget_label_large, "Limit Used: $budgetProgress% (Rem: ₹$remainingBudget)")
                    views.setProgressBar(R.id.widget_budget_progress_large, 100, budgetProgress, false)

                    views.setTextViewText(R.id.widget_top_categories_large, "Highest spend segment: ₹${peakAmount.toInt()} ($peakTitle)")

                    // Draw weekly chart
                    val chartBitmap = drawMiniBarChart(context, weeklySpent)
                    views.setImageViewBitmap(R.id.widget_chart_large, chartBitmap)
                }
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun drawMiniBarChart(context: Context, weeklySpent: List<Double>): Bitmap {
            val width = 200
            val height = 110
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            // Dynamic scaling factor
            val maxVal = weeklySpent.maxOrNull()?.coerceAtLeast(100.0) ?: 100.0

            // Grid lines drawing
            val gridPaint = Paint().apply {
                color = Color.parseColor("#15FFFFFF")
                strokeWidth = 1f
            }
            canvas.drawLine(0f, height * 0.25f, width.toFloat(), height * 0.25f, gridPaint)
            canvas.drawLine(0f, height * 0.5f, width.toFloat(), height * 0.5f, gridPaint)
            canvas.drawLine(0f, height * 0.75f, width.toFloat(), height * 0.75f, gridPaint)

            val barColor = Color.parseColor("#FFD0BCFF")
            val barPaint = Paint().apply {
                color = barColor
                style = Paint.Style.FILL
                isAntiAlias = true
            }

            val textPaint = Paint().apply {
                color = Color.parseColor("#FFCAC4D0")
                textSize = 9f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }

            val numWeeks = weeklySpent.size
            val barWidth = 24f
            val spacing = (width - (numWeeks * barWidth)) / (numWeeks + 1)

            for (i in 0 until numWeeks) {
                val spent = weeklySpent[i]
                val ratio = spent / maxVal
                val barHeight = (height - 25) * ratio

                val left = spacing + i * (barWidth + spacing)
                val top = (height - 20) - barHeight.toFloat()
                val right = left + barWidth
                val bottom = (height - 18).toFloat()

                // Rounded rectangular bar
                canvas.drawRoundRect(left, top, right, bottom, 4f, 4f, barPaint)

                // Label below the bar
                canvas.drawText("W${i + 1}", left + barWidth / 2, (height - 5).toFloat(), textPaint)
            }

            return bitmap
        }
    }
}
