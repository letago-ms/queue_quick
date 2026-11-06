package com.example.queuequick

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DecoratedBarcodeView

class QRScannerActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var barcodeView: DecoratedBarcodeView
    private var handlingResult = false

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            barcodeView.resume()
        } else {
            Toast.makeText(
                this,
                "Camera permission is required to scan QR codes",
                Toast.LENGTH_LONG
            ).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_qrscanner)

        auth = FirebaseAuth.getInstance()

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

        DrawerHelper.setup(this, menuButtonId = R.id.btnOpenMenu)
        BottomNavHelper.setup(this, currentTab = R.id.nav_live)

        // Avatar → logout
        findViewById<ImageView>(R.id.imgScannerAvatar).setOnClickListener {
            auth.signOut()
            val i = Intent(this, LoginActivity::class.java)
            i.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(i)
            finish()
        }

        barcodeView = findViewById(R.id.barcodeScanner)

        // Ensure camera permission first
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            startScanning()
        } else {
            requestCameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startScanning() {
        barcodeView.decodeContinuous(object : BarcodeCallback {
            override fun barcodeResult(result: BarcodeResult?) {
                if (handlingResult) return
                val raw = result?.text ?: return
                handlingResult = true
                barcodeView.pause()
                handleScannedToken(raw.trim())
            }

            override fun possibleResultPoints(resultPoints: MutableList<com.google.zxing.ResultPoint>?) {
                // no-op
            }
        })
        barcodeView.resume()
    }

    private fun handleScannedToken(queueId: String) {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            Toast.makeText(this, "Please sign in first", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        val localTicket = OfflineQueueDbHelper.getInstance(this)
            .getLatestLocalTicket(uid, queueId)
        if (localTicket != null &&
            localTicket.status in listOf("PENDING_SYNC", "PENDING_CANCEL", "ACTIVE", "JOIN_SYNCED")
        ) {
            val savedTicket = localTicket
            val message = if (savedTicket.status == "PENDING_CANCEL") {
                R.string.queue_cancel_pending
            } else if (savedTicket.status == "PENDING_SYNC") {
                R.string.queue_join_pending
            } else {
                R.string.queue_already_joined
            }
            val text = if (savedTicket.status == "ACTIVE" || savedTicket.status == "JOIN_SYNCED") {
                getString(message, savedTicket.ticketNumber ?: 0L)
            } else {
                getString(message)
            }
            Toast.makeText(this, text, Toast.LENGTH_LONG).show()
            startActivity(Intent(this, ViewQueueActivity::class.java))
            finish()
            return
        }

        // Check if they already have an active entry in ANY queue
        QueueRepository.findActiveEntry(uid) { existing ->
            if (existing != null) {
                Toast.makeText(
                    this,
                    "You're already in the queue (Q-${existing.ticketNumber})",
                    Toast.LENGTH_LONG
                ).show()
                startActivity(Intent(this, ViewQueueActivity::class.java))
                finish()
                return@findActiveEntry
            }

            // Not queued yet — confirm before joining
            confirmJoin(queueId, uid)
        }
    }

    private fun confirmJoin(queueId: String, uid: String) {
        if (!NetworkUtils.isNetworkAvailable(this)) {
            // Let the patient explicitly confirm a queued request when queue details cannot load.
            AlertDialog.Builder(this)
                .setTitle(R.string.queue_join_pending_title)
                .setMessage(R.string.queue_offline_join_confirm)
                .setNegativeButton(android.R.string.cancel) { _, _ ->
                    handlingResult = false
                    barcodeView.resume()
                }
                .setPositiveButton(R.string.action_join_queue) { _, _ ->
                    doJoin(queueId, uid)
                }
                .setCancelable(false)
                .show()
            return
        }

        // Fetch the queue's display info first
        FirebaseFirestore.getInstance()
            .collection("queues").document(queueId).get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    Toast.makeText(this, "That QR code isn't a valid queue", Toast.LENGTH_LONG).show()
                    handlingResult = false
                    barcodeView.resume()
                    return@addOnSuccessListener
                }

                val facility = doc.getString("facilityName") ?: ""
                val dept = doc.getString("departmentName") ?: ""
                val status = doc.getString("status") ?: "CLOSED"

                if (status != "OPEN") {
                    Toast.makeText(this, "That queue isn't accepting entries right now", Toast.LENGTH_LONG).show()
                    handlingResult = false
                    barcodeView.resume()
                    return@addOnSuccessListener
                }

                AlertDialog.Builder(this)
                    .setTitle("Join this queue?")
                    .setMessage("$facility\n$dept\n\nTap Join to take a ticket.")
                    .setNegativeButton("Cancel") { _, _ ->
                        handlingResult = false
                        barcodeView.resume()
                    }
                    .setPositiveButton("Join") { _, _ ->
                        doJoin(queueId, uid)
                    }
                    .setCancelable(false)
                    .show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Couldn't load queue: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                handlingResult = false
                barcodeView.resume()
            }
    }

    private fun doJoin(queueId: String, uid: String) {
        // Fetch patient's display name
        FirebaseFirestore.getInstance()
            .collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val name = doc.getString("name").orEmpty()
                val surname = doc.getString("surname").orEmpty()
                val display = listOf(name, surname).filter { it.isNotEmpty() }
                    .joinToString(" ").ifEmpty { "Patient" }

                submitJoin(queueId, uid, display)
            }
            .addOnFailureListener {
                // Fall back to generic name
                submitJoin(queueId, uid, "Patient")
            }
    }

    private fun submitJoin(queueId: String, uid: String, displayName: String) {
        QueueRepository.joinQueueWithOfflineSupport(
            context = this,
            patientUid = uid,
            patientName = displayName,
            queueId = queueId,
            onComplete = { outcome, entry ->
                val message = if (outcome == QueueRepository.JoinOutcome.SYNCED) {
                    getString(R.string.queue_join_success, checkNotNull(entry).ticketNumber)
                } else {
                    getString(R.string.queue_join_pending)
                }
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                startActivity(Intent(this, ViewQueueActivity::class.java))
                finish()
            },
            onError = { e ->
                Toast.makeText(this, "Couldn't join: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                handlingResult = false
                barcodeView.resume()
            }
        )
    }

    override fun onResume() {
        super.onResume()
        OfflineQueueSyncScheduler.enqueue(this)
        if (::barcodeView.isInitialized) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
            ) {
                barcodeView.resume()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (::barcodeView.isInitialized) {
            barcodeView.pause()
        }
    }
}