package com.example.queuequick

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.bottomnavigation.BottomNavigationView

class StaffAnalyticsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_staff_analytics)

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

        // Placeholder actions — wire real logic later
        findViewById<Button>(R.id.btnGenerateReport).setOnClickListener {
            Toast.makeText(this, "Generating report…", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnExportPdf).setOnClickListener {
            Toast.makeText(this, "Export PDF — coming soon", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnExportCsv).setOnClickListener {
            Toast.makeText(this, "Export CSV — coming soon", Toast.LENGTH_SHORT).show()
        }
        findViewById<ImageView>(R.id.imgStaffAvatar).setOnClickListener {
            // handled by drawer helper? No — avatar logout not wired for staff, leave as no-op or add
        }
    }
}