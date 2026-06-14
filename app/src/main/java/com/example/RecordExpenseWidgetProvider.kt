package com.example

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import android.widget.Toast
import com.example.data.local.AppDatabase
import com.example.data.model.Expense
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class RecordExpenseWidgetProvider : AppWidgetProvider() {

    companion object {
        const val PREFS_NAME = "widget_rupee_tracker_prefs"
        const val ACTION_INC = "com.example.widget.INC"
        const val ACTION_DEC = "com.example.widget.DEC"
        const val ACTION_TOGGLE_TAG = "com.example.widget.TOGGLE_TAG"
        const val ACTION_RESET = "com.example.widget.RESET"
        const val ACTION_SAVE = "com.example.widget.SAVE"

        const val EXTRA_DENOM = "extra_denom"
        const val EXTRA_TAG = "extra_tag"

        val denomsList = listOf("C_1", "C_2", "C_5", "N_10", "N_20", "N_50", "N_100", "N_200", "N_500")

        val denomLabels = mapOf(
            "C_1" to "₹1",
            "C_2" to "₹2",
            "C_5" to "₹5",
            "N_10" to "₹10",
            "N_20" to "₹20",
            "N_50" to "₹50",
            "N_100" to "₹100",
            "N_200" to "₹200",
            "N_500" to "₹500"
        )

        val denomValues = mapOf(
            "C_1" to 1.0,
            "C_2" to 2.0,
            "C_5" to 5.0,
            "N_10" to 10.0,
            "N_20" to 20.0,
            "N_50" to 50.0,
            "N_100" to 100.0,
            "N_200" to 200.0,
            "N_500" to 500.0
        )

        val decViewIds = mapOf(
            "C_1" to R.id.btn_dec_C_1,
            "C_2" to R.id.btn_dec_C_2,
            "C_5" to R.id.btn_dec_C_5,
            "N_10" to R.id.btn_dec_N_10,
            "N_20" to R.id.btn_dec_N_20,
            "N_50" to R.id.btn_dec_N_50,
            "N_100" to R.id.btn_dec_N_100,
            "N_200" to R.id.btn_dec_N_200,
            "N_500" to R.id.btn_dec_N_500
        )

        val incViewIds = mapOf(
            "C_1" to R.id.btn_inc_C_1,
            "C_2" to R.id.btn_inc_C_2,
            "C_5" to R.id.btn_inc_C_5,
            "N_10" to R.id.btn_inc_N_10,
            "N_20" to R.id.btn_inc_N_20,
            "N_50" to R.id.btn_inc_N_50,
            "N_100" to R.id.btn_inc_N_100,
            "N_200" to R.id.btn_inc_N_200,
            "N_500" to R.id.btn_inc_N_500
        )

        val qtyViewIds = mapOf(
            "C_1" to R.id.widget_qty_C_1,
            "C_2" to R.id.widget_qty_C_2,
            "C_5" to R.id.widget_qty_C_5,
            "N_10" to R.id.widget_qty_N_10,
            "N_20" to R.id.widget_qty_N_20,
            "N_50" to R.id.widget_qty_N_50,
            "N_100" to R.id.widget_qty_N_100,
            "N_200" to R.id.widget_qty_N_200,
            "N_500" to R.id.widget_qty_N_500
        )

        val tagViewIds = mapOf(
            "Food & Chai" to R.id.chip_tag_food,
            "Auto/Metro Fare" to R.id.chip_tag_transit,
            "Groceries" to R.id.chip_tag_grocery,
            "Shopping" to R.id.chip_tag_shop,
            "Utility Bills" to R.id.chip_tag_bills
        )
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        when (action) {
            ACTION_INC -> {
                val denom = intent.getStringExtra(EXTRA_DENOM) ?: return
                val current = prefs.getInt("count_$denom", 0)
                prefs.edit().putInt("count_$denom", current + 1).apply()
                triggerWidgetsUpdate(context)
            }
            ACTION_DEC -> {
                val denom = intent.getStringExtra(EXTRA_DENOM) ?: return
                val current = prefs.getInt("count_$denom", 0)
                if (current > 0) {
                    prefs.edit().putInt("count_$denom", current - 1).apply()
                }
                triggerWidgetsUpdate(context)
            }
            ACTION_TOGGLE_TAG -> {
                val tag = intent.getStringExtra(EXTRA_TAG) ?: return
                val currentTagsStr = prefs.getString("selected_tags", "") ?: ""
                val currentTagsList = currentTagsStr.split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .toMutableList()

                if (currentTagsList.contains(tag)) {
                    currentTagsList.remove(tag)
                } else {
                    currentTagsList.add(tag)
                }

                prefs.edit().putString("selected_tags", currentTagsList.joinToString(",")).apply()
                triggerWidgetsUpdate(context)
            }
            ACTION_RESET -> {
                clearWidgetPrefs(context)
                triggerWidgetsUpdate(context)
                Toast.makeText(context, "Entry reset", Toast.LENGTH_SHORT).show()
            }
            ACTION_SAVE -> {
                saveExpenseFromWidget(context)
            }
        }
    }

    private fun clearWidgetPrefs(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val edit = prefs.edit()
        for (denom in denomsList) {
            edit.remove("count_$denom")
        }
        edit.remove("selected_tags")
        edit.apply()
    }

    private fun triggerWidgetsUpdate(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val thisAppWidget = ComponentName(context.packageName, RecordExpenseWidgetProvider::class.java.name)
        val appWidgetIds = appWidgetManager.getAppWidgetIds(thisAppWidget)
        onUpdate(context, appWidgetManager, appWidgetIds)
    }

    private fun saveExpenseFromWidget(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        
        // Calculate amount and gather denominations
        var totalAmount = 0.0
        val mapOfDenoms = mutableMapOf<String, Int>()
        for (denom in denomsList) {
            val count = prefs.getInt("count_$denom", 0)
            if (count > 0) {
                mapOfDenoms[denom] = count
                totalAmount += (denomValues[denom] ?: 0.0) * count
            }
        }

        if (totalAmount <= 0.0) {
            Toast.makeText(context, "Please add a denomination first!", Toast.LENGTH_SHORT).show()
            return
        }

        // Selected tags/category
        val selectedTagsStr = prefs.getString("selected_tags", "") ?: ""
        val selectedTagsList = selectedTagsStr.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val finalCategory = selectedTagsList.firstOrNull() ?: "Other Fees"
        
        // Build final tags including 'widget' & selected tags
        val finalTags = (selectedTagsList + "widget").distinct()
        val finalTagsJoined = finalTags.joinToString(",")

        // Build simple denominations JSON
        val denomJson = mapOfDenoms.entries.joinToString(separator = ",", prefix = "{", postfix = "}") {
            "\"${it.key}\":${it.value}"
        }

        // DB Insert on IO thread
        val db = AppDatabase.getDatabase(context)
        CoroutineScope(Dispatchers.IO).launch {
            val expense = Expense(
                title = "Recorded via Widget",
                amount = totalAmount,
                date = System.currentTimeMillis(),
                category = finalCategory,
                tags = finalTagsJoined,
                denominationsJson = denomJson
            )
            db.expenseDao().insertExpense(expense)
            
            // Back on main thread to clear state and toast
            CoroutineScope(Dispatchers.Main).launch {
                clearWidgetPrefs(context)
                triggerWidgetsUpdate(context)
                Toast.makeText(context, "Expense saved: ₹${totalAmount.toInt()} 💰", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun updateAppWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        val views = RemoteViews(context.packageName, R.layout.record_expense_widget)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Read counts & calculate total
        var totalAmount = 0.0
        for (denom in denomsList) {
            val count = prefs.getInt("count_$denom", 0)
            totalAmount += (denomValues[denom] ?: 0.0) * count

            val qtyTextId = qtyViewIds[denom] ?: continue
            val label = denomLabels[denom] ?: ""
            views.setTextViewText(qtyTextId, "$label ×$count")
            
            // Set text color highlighting if count > 0
            if (count > 0) {
                views.setTextColor(qtyTextId, Color.parseColor("#FFD0BCFF")) // Highlight accent
            } else {
                views.setTextColor(qtyTextId, Color.parseColor("#FFFFFFFF")) // Default white
            }

            // Decrement PendingIntent
            val decIntent = Intent(context, RecordExpenseWidgetProvider::class.java).apply {
                action = ACTION_DEC
                putExtra(EXTRA_DENOM, denom)
            }
            val decPI = PendingIntent.getBroadcast(
                context,
                (denom.hashCode() * 3) + 1,
                decIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(decViewIds[denom] ?: continue, decPI)

            // Increment PendingIntent
            val incIntent = Intent(context, RecordExpenseWidgetProvider::class.java).apply {
                action = ACTION_INC
                putExtra(EXTRA_DENOM, denom)
            }
            val incPI = PendingIntent.getBroadcast(
                context,
                (denom.hashCode() * 3) + 2,
                incIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(incViewIds[denom] ?: continue, incPI)
        }

        // Set total amount labels
        views.setTextViewText(R.id.widget_running_total, "Total: ₹${totalAmount.toInt()}")
        views.setTextViewText(R.id.btn_widget_save, "💾 Save Expense (₹${totalAmount.toInt()})")

        // Read selected tags
        val selectedTagsStr = prefs.getString("selected_tags", "") ?: ""
        val selectedTagsList = selectedTagsStr.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        // Render tag chips
        for ((tag, viewId) in tagViewIds) {
            val isSelected = selectedTagsList.contains(tag)
            if (isSelected) {
                views.setInt(viewId, "setBackgroundResource", R.drawable.widget_chip_selected)
                views.setTextColor(viewId, Color.WHITE)
            } else {
                views.setInt(viewId, "setBackgroundResource", R.drawable.widget_chip_normal)
                views.setTextColor(viewId, Color.parseColor("#FFCAC4D0")) // Muted secondary text
            }

            // Click pending intent
            val tagIntent = Intent(context, RecordExpenseWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_TAG
                putExtra(EXTRA_TAG, tag)
            }
            val tagPI = PendingIntent.getBroadcast(
                context,
                tag.hashCode(),
                tagIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(viewId, tagPI)
        }

        // Reset Button
        val resetIntent = Intent(context, RecordExpenseWidgetProvider::class.java).apply {
            action = ACTION_RESET
        }
        val resetPI = PendingIntent.getBroadcast(
            context,
            9998,
            resetIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.btn_widget_reset, resetPI)

        // Save Button
        val saveIntent = Intent(context, RecordExpenseWidgetProvider::class.java).apply {
            action = ACTION_SAVE
        }
        val savePI = PendingIntent.getBroadcast(
            context,
            9999,
            saveIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.btn_widget_save, savePI)

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }
}
