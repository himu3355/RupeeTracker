package com.example.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.model.Expense
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object PDFReportGenerator {

    fun generatePDFReport(context: Context, expenses: List<Expense>): File? {
        val pdfDocument = PdfDocument()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val dateFormater = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val generatedTime = sdf.format(Date())

        val pageWidth = 595 // A4 Width in points (1/72 inch)
        val pageHeight = 842 // A4 Height in points
        val margin = 40

        // Statistics
        val totalAmount = expenses.sumOf { it.amount }
        val count = expenses.size
        val avgAmount = if (count > 0) totalAmount / count else 0.0

        // Formatting list of items across multiple pages
        val itemsPerPage = 20
        val tempFile = File(context.cacheDir, "rupee_tracker_report.pdf")
        var resultFile: File? = null

        try {
            var currentPageNumber = 1
            var currentIndex = 0

            val totalPages = Math.ceil(expenses.size.toDouble() / itemsPerPage).toInt().coerceAtLeast(1)

            while (currentIndex < expenses.size || currentIndex == 0) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNumber).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas

                val titlePaint = Paint().apply {
                    color = Color.parseColor("#4F378B") // Deep Violet Accent
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 20f
                    isAntiAlias = true
                }

                val subPaint = Paint().apply {
                    color = Color.parseColor("#7A7A7A") // Slate Grey
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    textSize = 10f
                    isAntiAlias = true
                }

                val textPaint = Paint().apply {
                    color = Color.parseColor("#1C1B1F") // Deep Charcoals
                    textSize = 10f
                    isAntiAlias = true
                }

                val boldTextPaint = Paint().apply {
                    color = Color.parseColor("#1C1B1F")
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 10f
                    isAntiAlias = true
                }

                var currentY = margin.toFloat()

                // Page 1 Header
                if (currentPageNumber == 1) {
                    canvas.drawText("RupeeTracker Expense Report", margin.toFloat(), currentY + 20, titlePaint)
                    canvas.drawText("Generated Offline on $generatedTime", margin.toFloat(), currentY + 36, subPaint)

                    // Draw a divider line
                    val dividerPaint = Paint().apply {
                        color = Color.parseColor("#CAC4D0")
                        strokeWidth = 1f
                    }
                    canvas.drawLine(margin.toFloat(), currentY + 48, (pageWidth - margin).toFloat(), currentY + 48, dividerPaint)

                    // Draw Summary KPI Box
                    val kpiPaint = Paint().apply {
                        color = Color.parseColor("#F3EDF7") // Light Purple Lavender Tint
                        style = Paint.Style.FILL
                    }
                    canvas.drawRoundRect(margin.toFloat(), currentY + 60, (pageWidth - margin).toFloat(), currentY + 120, 8f, 8f, kpiPaint)

                    // Draw KPI labels and values
                    val kpiTitlePaint = Paint().apply {
                        color = Color.parseColor("#4F378B")
                        textSize = 9f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        isAntiAlias = true
                    }
                    val kpiValuePaint = Paint().apply {
                        color = Color.parseColor("#1C1B1F")
                        textSize = 15f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        isAntiAlias = true
                    }

                    // Stat Columns
                    canvas.drawText("TOTAL SPEND", margin + 20f, currentY + 80, kpiTitlePaint)
                    canvas.drawText("₹${String.format("%,.2f", totalAmount)}", margin + 20f, currentY + 104, kpiValuePaint)

                    canvas.drawText("TRANSACTIONS", margin + 180f, currentY + 80, kpiTitlePaint)
                    canvas.drawText("$count Records", margin + 180f, currentY + 104, kpiValuePaint)

                    canvas.drawText("AVERAGE EXPENSE", margin + 340f, currentY + 80, kpiTitlePaint)
                    canvas.drawText("₹${String.format("%,.2f", avgAmount)}", margin + 340f, currentY + 104, kpiValuePaint)

                    currentY += 140
                } else {
                    // Subsequent page minimalist header
                    canvas.drawText("RupeeTracker Report - Page $currentPageNumber", margin.toFloat(), currentY + 15, boldTextPaint)
                    canvas.drawLine(margin.toFloat(), currentY + 22, (pageWidth - margin).toFloat(), currentY + 22, Paint().apply {
                        color = Color.parseColor("#E0E0E0")
                        strokeWidth = 1f
                    })
                    currentY += 40
                }

                // Table Header
                val headerRectPaint = Paint().apply {
                    color = Color.parseColor("#4F378B")
                    style = Paint.Style.FILL
                }
                canvas.drawRect(margin.toFloat(), currentY, (pageWidth - margin).toFloat(), currentY + 25f, headerRectPaint)

                val headerTextPaint = Paint().apply {
                    color = Color.WHITE
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 10f
                    isAntiAlias = true
                }

                canvas.drawText("Date", margin + 10f, currentY + 16f, headerTextPaint)
                canvas.drawText("Title", margin + 100f, currentY + 16f, headerTextPaint)
                canvas.drawText("Category", margin + 280f, currentY + 16f, headerTextPaint)
                canvas.drawText("Amount", pageWidth - margin - 70f, currentY + 16f, headerTextPaint)

                currentY += 25f

                // Draw Table rows
                val rowHeight = 24f
                val endOfListIndex = (currentIndex + itemsPerPage).coerceAtMost(expenses.size)
                
                var rowIndex = 0
                val rowAltPaint = Paint().apply {
                    color = Color.parseColor("#F9F9FA")
                    style = Paint.Style.FILL
                }

                for (i in currentIndex until endOfListIndex) {
                    val exp = expenses[i]

                    // Zebra striping
                    if (rowIndex % 2 == 1) {
                        canvas.drawRect(margin.toFloat(), currentY, (pageWidth - margin).toFloat(), currentY + rowHeight, rowAltPaint)
                    }

                    // Bottom horizontal row separator lines
                    canvas.drawLine(margin.toFloat(), currentY + rowHeight, (pageWidth - margin).toFloat(), currentY + rowHeight, Paint().apply {
                        color = Color.parseColor("#E0E0E0")
                        strokeWidth = 0.5f
                    })

                    val formattedDate = dateFormater.format(Date(exp.date))
                    val truncatedTitle = if (exp.title.length > 28) exp.title.substring(0, 25) + "..." else exp.title
                    val truncatedCat = if (exp.category.length > 20) exp.category.substring(0, 17) + "..." else exp.category
                    
                    canvas.drawText(formattedDate, margin + 10f, currentY + 16f, textPaint)
                    canvas.drawText(truncatedTitle, margin + 100f, currentY + 16f, textPaint)
                    canvas.drawText(truncatedCat, margin + 280f, currentY + 16f, textPaint)
                    
                    val amtStr = "₹${String.format("%.0f", exp.amount)}"
                    canvas.drawText(amtStr, pageWidth - margin - 70f, currentY + 16f, boldTextPaint)

                    currentY += rowHeight
                    rowIndex++
                }

                currentIndex = endOfListIndex

                // Draw Page Footer
                val footerPaint = Paint().apply {
                    color = Color.parseColor("#8E8E93")
                    textSize = 8f
                    isAntiAlias = true
                }
                val pageIndicatorStr = "Page $currentPageNumber of $totalPages"
                canvas.drawText("RupeeTracker Secure Offline Export", margin.toFloat(), (pageHeight - margin + 15).toFloat(), footerPaint)
                canvas.drawText(pageIndicatorStr, (pageWidth - margin - 60).toFloat(), (pageHeight - margin + 15).toFloat(), footerPaint)

                pdfDocument.finishPage(page)
                currentPageNumber++

                if (currentIndex >= expenses.size) {
                    break
                }
            }

            FileOutputStream(tempFile).use { out ->
                pdfDocument.writeTo(out)
            }
            resultFile = tempFile
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            pdfDocument.close()
        }
        return resultFile
    }
}
