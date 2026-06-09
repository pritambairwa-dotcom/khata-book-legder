package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.util.Log
import androidx.core.content.FileProvider
import com.example.data.Customer
import com.example.data.TransactionEntry
import com.example.ui.CustomerWithBalance
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object PdfExporter {

    private const val TAG = "PdfExporter"

    fun exportLedgerPdf(
        context: Context,
        customer: Customer,
        transactions: List<TransactionEntry>,
        stats: CustomerWithBalance
    ) {
        try {
            // 1. Create PDF document
            val pdfDocument = PdfDocument()
            val pageWidth = 595 // A4 width
            val pageHeight = 842 // A4 height
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()

            // Running metrics
            var currentPageNumber = 1
            var page = pdfDocument.startPage(pageInfo)
            var canvas = page.canvas

            // Paints config
            val textPaint = Paint().apply {
                isAntiAlias = true
                color = Color.BLACK
                textSize = 11f
            }

            val boldPaint = Paint().apply {
                isAntiAlias = true
                color = Color.BLACK
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val headerPaint = Paint().apply {
                isAntiAlias = true
                color = Color.rgb(139, 0, 0) // Crimson
                textSize = 22f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val subHeaderPaint = Paint().apply {
                isAntiAlias = true
                color = Color.DKGRAY
                textSize = 10f
            }

            val linePaint = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 1f
            }

            val accentPaint = Paint().apply {
                color = Color.rgb(46, 125, 50) // Green
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val crimsonPaint = Paint().apply {
                color = Color.rgb(198, 40, 40) // Red
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            var y = 50f

            // Helper to draw Header on a new page
            fun drawPageHeader(isFirstPage: Boolean) {
                if (isFirstPage) {
                    // Big Title
                    canvas.drawText("KHATA BOOK - STATEMENT", 40f, y, headerPaint)
                    y += 18f

                    // Timestamp
                    val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
                    canvas.drawText("Statement Date: $dateStr", 40f, y, subHeaderPaint)
                    y += 25f

                    // Divider
                    canvas.drawLine(40f, y, 555f, y, linePaint)
                    y += 20f

                    // Customer Details Card Background
                    val bgPaint = Paint().apply { color = Color.rgb(245, 245, 240) }
                    canvas.drawRect(40f, y, 555f, y + 65f, bgPaint)

                    // Draw Customer Info
                    canvas.drawText("CUSTOMER DETAILS", 50f, y + 20f, boldPaint)
                    canvas.drawText("Name: ${customer.name}", 50f, y + 38f, textPaint)
                    canvas.drawText("Mobile: ${customer.mobileNumber}", 50f, y + 54f, textPaint)

                    // Draw Net Balance inside customer card
                    val balancePaint = Paint().apply {
                        textSize = 14f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val balanceText = String.format("Balance: ₹%.2f", stats.balance)
                    val balanceLabel = if (stats.balance > 0) "PENDING" else if (stats.balance < 0) "ADVANCE" else "CLEAR"
                    
                    if (stats.balance > 0) {
                        balancePaint.color = Color.rgb(198, 40, 40) // Red warning
                    } else if (stats.balance < 0) {
                        balancePaint.color = Color.rgb(46, 125, 50) // Green advance
                    } else {
                        balancePaint.color = Color.DKGRAY
                    }
                    
                    canvas.drawText(balanceText, 380f, y + 28f, balancePaint)
                    
                    val lblPaint = Paint().apply {
                        textSize = 9f
                        color = balancePaint.color
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    canvas.drawText(balanceLabel, 380f, y + 44f, lblPaint)
                    
                    y += 85f

                    // Metrics row
                    canvas.drawText("Udhaar Given: ₹${String.format("%.2f", stats.totalUdhaar)}", 40f, y, crimsonPaint)
                    canvas.drawText("Total Received: ₹${String.format("%.2f", stats.totalReceived)}", 300f, y, accentPaint)
                    y += 25f

                    canvas.drawLine(40f, y, 555f, y, linePaint)
                    y += 25f

                } else {
                    canvas.drawText("Khata Book Statement: ${customer.name} (Mobile: ${customer.mobileNumber})", 40f, y, boldPaint)
                    y += 10f
                    canvas.drawText("Page $currentPageNumber", 500f, y, subHeaderPaint)
                    y += 15f
                    canvas.drawLine(40f, y, 555f, y, linePaint)
                    y += 20f
                }

                // Table Header Row
                canvas.drawText("DATE", 40f, y, boldPaint)
                canvas.drawText("PARTICULARS / REMARK", 160f, y, boldPaint)
                canvas.drawText("GIVEN (-)", 375f, y, boldPaint)
                canvas.drawText("RECEIVED (+)", 470f, y, boldPaint)
                y += 10f
                canvas.drawLine(40f, y, 555f, y, linePaint)
                y += 15f
            }

            // Draw first page header
            drawPageHeader(isFirstPage = true)

            // Loop and draw transaction rows
            val rowHeight = 22f
            val maxRowY = 780f

            for (txn in transactions) {
                // If we overflow the page, finish page and start a new one
                if (y > maxRowY) {
                    pdfDocument.finishPage(page)
                    currentPageNumber++
                    page = pdfDocument.startPage(pageInfo)
                    canvas = page.canvas
                    y = 50f
                    drawPageHeader(isFirstPage = false)
                }

                // Format Date
                val formattedDate = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(txn.date))
                canvas.drawText(formattedDate, 40f, y, textPaint)

                // Notes / Remark (limit characters to avoid overflow)
                val rawNotes = txn.notes.ifBlank { "N/A" }
                val notes = if (rawNotes.length > 28) rawNotes.substring(0, 25) + "..." else rawNotes
                canvas.drawText(notes, 160f, y, textPaint)

                // Amounts
                val amountStr = String.format("₹%.2f", txn.amount)
                if (txn.type == "UDHAAR") {
                    canvas.drawText(amountStr, 375f, y, crimsonPaint)
                } else {
                    canvas.drawText(amountStr, 470f, y, accentPaint)
                }

                y += rowHeight
                canvas.drawLine(40f, y - 5f, 555f, y - 5f, Paint().apply { color = Color.rgb(240, 240, 240); strokeWidth = 1f })
            }

            // Draw Footer on the final page
            if (y > 780f) {
                pdfDocument.finishPage(page)
                currentPageNumber++
                page = pdfDocument.startPage(pageInfo)
                canvas = page.canvas
                y = 50f
                canvas.drawText("Final Ledger Summary", 40f, y, boldPaint)
                y += 20f
            }
            
            y = 790f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 14f
            
            val infoBottomPaint = Paint().apply {
                isAntiAlias = true
                color = Color.GRAY
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            }
            canvas.drawText("Khata Book (Digital Business Record Book)", 40f, y, infoBottomPaint)
            canvas.drawText("Page $currentPageNumber", 500f, y, infoBottomPaint)

            pdfDocument.finishPage(page)

            // Save the PDF file to internal cache directory
            val reportsDir = File(context.cacheDir, "ledger_reports")
            if (!reportsDir.exists()) {
                reportsDir.mkdirs()
            }

            // Create unique file name
            val cleanName = customer.name.replace("\\s+".toRegex(), "_")
            val pdfFile = File(reportsDir, "KhataBook_${cleanName}_Statement.pdf")
            if (pdfFile.exists()) {
                pdfFile.delete()
            }

            FileOutputStream(pdfFile).use { out ->
                pdfDocument.writeTo(out)
            }
            pdfDocument.close()

            Log.d(TAG, "PDF saved successfully at: ${pdfFile.absolutePath}")

            // 2. Share the file via Intent FileProvider
            val fileUri = FileProvider.getUriForFile(
                context,
                "com.aistudio.khatabook.zqxbwr.fileprovider",
                pdfFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, fileUri)
                putExtra(Intent.EXTRA_SUBJECT, "Ledger Account Statement: ${customer.name}")
                putExtra(Intent.EXTRA_TEXT, "Dear ${customer.name},\nPlease find attached your ledger statement.\n\nGenerated via Khata Book App.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooserIntent = Intent.createChooser(shareIntent, "Share Ledger Statement").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooserIntent)

        } catch (e: Exception) {
            Log.e(TAG, "Error generating or sharing PDF statement", e)
        }
    }
}
