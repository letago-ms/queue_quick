package com.example.queuequick

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object ReportGenerator {

    fun generateCsv(context: Context, analytics: AnalyticsRepository.Analytics) {
        val report = StringBuilder()

        // Header
        report.append("QueueQuick Analytics Report\n")
        report.append("Generated on,${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date())}\n\n")

        // Summary Stats
        report.append("Summary Metric,Value\n")
        report.append("Total Patients,${analytics.totalPatients}\n")
        report.append("Average Wait (min),${analytics.avgWaitMinutes}\n")
        report.append("Peak Hours,${analytics.peakHourRange}\n")
        report.append("Completion Rate,${analytics.completionRatePercent}%\n\n")

        // Daily Volume
        report.append("Daily Volume\n")
        report.append("Day,Count\n")
        for (i in analytics.dailyLabels.indices) {
            report.append("${analytics.dailyLabels[i]},${analytics.dailyVolume.getOrElse(i) { 0 }}\n")
        }
        report.append("\n")

        // Priority Distribution
        report.append("Priority Distribution\n")
        report.append("Priority,Count\n")
        analytics.priorityCounts.forEach { (priority, count) ->
            report.append("$priority,$count\n")
        }

        val file = writeToCache(context, "QueueQuick_Report_${System.currentTimeMillis()}.csv", report.toString())
        shareFile(context, file, "text/csv")
    }

    fun generatePdf(context: Context, analytics: AnalyticsRepository.Analytics) {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 size
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val paint = Paint()
        val titlePaint = Paint().apply {
            textSize = 24f
            color = Color.BLACK
            isFakeBoldText = true
        }
        val headerPaint = Paint().apply {
            textSize = 16f
            color = Color.DKGRAY
            isFakeBoldText = true
        }
        paint.textSize = 14f
        paint.color = Color.BLACK

        var y = 50f
        val leftMargin = 40f

        // Title
        canvas.drawText("QueueQuick Analytics Report", leftMargin, y, titlePaint)
        y += 30f
        canvas.drawText("Generated: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date())}", leftMargin, y, paint)
        y += 40f

        // Summary
        canvas.drawText("Summary Metrics", leftMargin, y, headerPaint)
        y += 25f
        canvas.drawText("• Total Patients: ${analytics.totalPatients}", leftMargin, y, paint); y += 20f
        canvas.drawText("• Average Wait: ${analytics.avgWaitMinutes} mins", leftMargin, y, paint); y += 20f
        canvas.drawText("• Peak Hours: ${analytics.peakHourRange}", leftMargin, y, paint); y += 20f
        canvas.drawText("• Completion Rate: ${analytics.completionRatePercent}%", leftMargin, y, paint); y += 40f

        // Daily Volume
        canvas.drawText("Daily Patient Volume", leftMargin, y, headerPaint)
        y += 25f
        for (i in analytics.dailyLabels.indices) {
            val label = analytics.dailyLabels[i]
            val count = analytics.dailyVolume.getOrElse(i) { 0 }
            canvas.drawText("• $label: $count patients", leftMargin, y, paint)
            y += 20f
        }
        y += 20f

        // Priority Distribution
        canvas.drawText("Priority Distribution", leftMargin, y, headerPaint)
        y += 25f
        analytics.priorityCounts.forEach { (priority, count) ->
            canvas.drawText("• $priority: $count", leftMargin, y, paint)
            y += 20f
        }

        document.finishPage(page)

        val file = File(context.cacheDir, "reports/QueueQuick_Report_${System.currentTimeMillis()}.pdf")
        file.parentFile?.mkdirs()

        try {
            val fos = FileOutputStream(file)
            document.writeTo(fos)
            document.close()
            fos.close()
            shareFile(context, file, "application/pdf")
        } catch (e: Exception) {
            e.printStackTrace()
            android.widget.Toast.makeText(context, "Failed to generate PDF", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun writeToCache(context: Context, fileName: String, content: String): File {
        val file = File(context.cacheDir, "reports/$fileName")
        file.parentFile?.mkdirs()
        file.writeText(content)
        return file
    }

    private fun shareFile(context: Context, file: File, mimeType: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(intent, "Share Report"))
    }
}