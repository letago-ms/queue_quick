package com.example.queuequick

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.google.android.material.bottomnavigation.BottomNavigationView

class StaffAnalyticsActivity : AppCompatActivity() {

    private lateinit var lineChart: LineChart
    private lateinit var pieChart: PieChart
    private lateinit var legendContainer: LinearLayout
    private var currentAnalytics: AnalyticsRepository.Analytics? = null

    private val rangeOptions = listOf("Last 7 Days", "Last 30 Days", "Today")
    private val rangeDays = listOf(7, 30, 1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_staff_analytics)

        // Insets
        val main = findViewById<View>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(main) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(left = bars.left, top = bars.top, right = bars.right)
            insets
        }
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(bottom = bars.bottom)
            insets
        }

        StaffDrawerHelper.setup(this, menuButtonId = R.id.btnOpenMenu)
        StaffBottomNavHelper.setup(this, currentTab = R.id.nav_staff_home)

        StaffAuthHelper.attachAvatarLogout(this, R.id.imgStaffAvatar)

        lineChart = findViewById(R.id.chartDailyVolume)
        pieChart = findViewById(R.id.chartPriority)
        legendContainer = findViewById(R.id.containerLegend)

        // Date range spinner
        val spinner = findViewById<Spinner>(R.id.spinnerDateRange)
        spinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            rangeOptions
        )
        spinner.setSelection(0)  // "Last 7 Days"
        spinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                loadData(rangeDays[position])
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

        // Placeholder actions
        findViewById<Button>(R.id.btnGenerateReport).setOnClickListener {
            val data = currentAnalytics
            if (data != null) {
                Toast.makeText(this, "Generating PDF…", Toast.LENGTH_SHORT).show()
                ReportGenerator.generatePdf(this, data)
            } else {
                Toast.makeText(this, "No data available yet", Toast.LENGTH_SHORT).show()
            }
        }
        findViewById<Button>(R.id.btnExportPdf).setOnClickListener {
            val data = currentAnalytics
            if (data != null) {
                ReportGenerator.generatePdf(this, data)
            } else {
                Toast.makeText(this, "No data available yet", Toast.LENGTH_SHORT).show()
            }
        }
        findViewById<Button>(R.id.btnExportCsv).setOnClickListener {
            val data = currentAnalytics
            if (data != null) {
                ReportGenerator.generateCsv(this, data)
            } else {
                Toast.makeText(this, "No data available yet", Toast.LENGTH_SHORT).show()
            }
        }

        // Style the charts once
        styleLineChart()
        stylePieChart()

        // Initial load
        loadData(7)
    }

    private fun loadData(days: Int) {
        AnalyticsRepository.loadAnalytics(days) { a ->
            if (isFinishing || isDestroyed) return@loadAnalytics

            currentAnalytics = a // Save for export

            findViewById<TextView>(R.id.txtTotalPatients).text = a.totalPatients.toString()
            findViewById<TextView>(R.id.txtAvgWait).text =
                if (a.avgWaitMinutes == 0) "0m" else "${a.avgWaitMinutes}m"
            findViewById<TextView>(R.id.txtPeakHours).text = a.peakHourRange
            findViewById<TextView>(R.id.txtCompletionRate).text = "${a.completionRatePercent}%"

            bindLineChart(a.dailyLabels, a.dailyVolume)
            bindPieChart(a.priorityCounts, a.totalPriority)
        }
    }

    // ───────────── Line chart ─────────────

    private fun styleLineChart() {
        lineChart.apply {
            description.isEnabled = false
            legend.isEnabled = false
            setTouchEnabled(true)
            isDragEnabled = true
            setScaleEnabled(false)
            setDrawGridBackground(false)
            axisRight.isEnabled = false
            axisLeft.apply {
                axisMinimum = 0f
                textColor = Color.parseColor("#9E9E9E")
                gridColor = Color.parseColor("#33333333")
                setDrawAxisLine(false)
            }
            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                textColor = Color.parseColor("#9E9E9E")
                setDrawGridLines(false)
                setDrawAxisLine(false)
                granularity = 1f
            }
            setNoDataText("No data for this period")
            setNoDataTextColor(Color.parseColor("#9E9E9E"))
        }
    }

    private fun bindLineChart(labels: List<String>, values: List<Int>) {
        if (labels.isEmpty() || values.isEmpty()) {
            lineChart.clear()
            lineChart.invalidate()
            return
        }

        val entries = values.mapIndexed { i, v -> Entry(i.toFloat(), v.toFloat()) }

        val dataSet = LineDataSet(entries, "Patients").apply {
            color = Color.parseColor("#4CAF50")
            lineWidth = 2.5f
            setCircleColor(Color.parseColor("#4CAF50"))
            circleRadius = 4f
            setDrawValues(false)
            mode = LineDataSet.Mode.CUBIC_BEZIER
            setDrawFilled(true)
            fillColor = Color.parseColor("#4CAF50")
            fillAlpha = 40
        }

        lineChart.data = LineData(dataSet)
        lineChart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
        lineChart.xAxis.labelCount = labels.size
        lineChart.invalidate()
    }

    // ───────────── Pie chart ─────────────

    private fun stylePieChart() {
        pieChart.apply {
            description.isEnabled = false
            legend.isEnabled = false
            isDrawHoleEnabled = true
            holeRadius = 65f
            transparentCircleRadius = 70f
            setHoleColor(Color.TRANSPARENT)
            setEntryLabelColor(Color.parseColor("#FFFFFF"))
            setEntryLabelTextSize(11f)
            setUsePercentValues(true)
            setNoDataText("No data")
            setNoDataTextColor(Color.parseColor("#9E9E9E"))
        }
    }

    private fun bindPieChart(counts: Map<String, Int>, total: Int) {
        legendContainer.removeAllViews()

        if (counts.isEmpty() || total == 0) {
            pieChart.clear()
            pieChart.invalidate()
            return
        }

        // Colors per priority
        val colorMap = mapOf(
            "STANDARD" to Color.parseColor("#9E9E9E"),
            "SENIOR"   to Color.parseColor("#2196F3"),
            "URGENT"   to Color.parseColor("#F44336")
        )

        val entries = counts.entries.map { (k, v) ->
            PieEntry(v.toFloat(), k)
        }
        val colors = counts.keys.map { colorMap[it] ?: Color.GRAY }

        val dataSet = PieDataSet(entries, "").apply {
            this.colors = colors
            sliceSpace = 3f
            setDrawValues(false)
        }
        pieChart.data = PieData(dataSet)
        pieChart.invalidate()

        // Legend rows
        counts.entries.forEach { (priority, count) ->
            val pct = if (total == 0) 0 else (count * 100) / total

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 8, 0, 8)
            }

            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(16, 16)
                setBackgroundColor(colorMap[priority] ?: Color.GRAY)
            }
            row.addView(dot)

            val label = TextView(this).apply {
                text = priority.lowercase().replaceFirstChar { it.uppercase() }
                setTextColor(Color.parseColor("#E0E0E0"))
                textSize = 13f
                setPadding(20, 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            row.addView(label)

            val value = TextView(this).apply {
                text = "$pct%"
                setTextColor(Color.parseColor("#E0E0E0"))
                textSize = 13f
            }
            row.addView(value)

            legendContainer.addView(row)
        }
    }
}