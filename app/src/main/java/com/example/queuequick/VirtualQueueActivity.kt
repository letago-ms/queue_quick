package com.example.queuequick

import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
import java.util.Locale

class VirtualQueueActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    // department whose queue the patient is viewing.
    private val departmentName = "Outpatient"
    private val counterDocumentId = "outpatient"

    // UI components
    private lateinit var tvQueueNumber: TextView
    private lateinit var tvPeopleAhead: TextView
    private lateinit var tvQueueStatus: TextView
    private lateinit var tvQueueMessage: TextView

    private lateinit var queueList: LinearLayout

    private lateinit var joinButton: Button
    private lateinit var refreshButton: Button
    private lateinit var cancelButton: Button

    // Firestore ticket information
    private var queueListener: ListenerRegistration? = null
    private var myTicketId: String? = null
    private var myQueueNumber: String? = null
    private var myStatus: String? = null

    // Prevent multiple requests
    private var isJoining = false
    private var isCancelling = false
    private var isRefreshing = false

    private val activeStatuses = setOf(
        "waiting",
        "called",
        "being_served",
        "delayed"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_virtual)

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        // Connect XML components
        tvQueueNumber = findViewById(R.id.tvQueueNumber)
        tvPeopleAhead = findViewById(R.id.tvPeopleAhead)
        tvQueueStatus = findViewById(R.id.tvQueueStatus)
        tvQueueMessage = findViewById(R.id.tvQueueMessage)

        queueList = findViewById(R.id.layoutQueueList)

        joinButton = findViewById(R.id.btnJoinQueue)
        refreshButton = findViewById(R.id.btnRefreshQueue)
        cancelButton = findViewById(R.id.btnCancelQueue)

        if (auth.currentUser == null) {
            Toast.makeText(
                this,
                "Please log in first.",
                Toast.LENGTH_LONG
            ).show()

            finish()
            return
        }
        // button action
        joinButton.setOnClickListener {
            joinQueue()
        }
        refreshButton.setOnClickListener {
            refreshQueue()
        }
        cancelButton.setOnClickListener {
            cancelQueue()
        }
        // start automatic updates
        listenToQueue()
    }

    // real time firestore queue listener
    private fun listenToQueue() {
        // remove an existing listener before creating another.
        queueListener?.remove()

        queueListener = db.collection("queueEntries")
            .whereEqualTo("departmentName", departmentName)
            .addSnapshotListener { snapshot, error ->

                if (error != null) {
                    tvQueueMessage.text =
                        "Unable to receive live queue updates."

                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                renderQueue(snapshot.documents)
            }
    }

    // display queue information
    private fun renderQueue(
        documents: List<DocumentSnapshot>
    ) {
        val entries = documents
            .filter {
                it.getString("status") in activeStatuses
            }
            .sortedWith(
                compareBy<DocumentSnapshot> {
                    it.getTimestamp("createdAt")
                        ?.toDate()?.time ?: Long.MAX_VALUE
                }.thenBy {
                    it.id
                }
            )
        queueList.removeAllViews()

        val currentUserId = auth.currentUser?.uid
        if (entries.isEmpty()) {
            tvQueueMessage.text =
                "There are no patients currently in the queue."
        } else {
            tvQueueMessage.text =
                "Queue updates automatically."

            entries.forEachIndexed { index, document ->
                val number =
                    document.getString("queueNumber") ?: "Unknown"

                val status =
                    document.getString("status") ?: "waiting"

                val isMine =
                    document.getString("userId") == currentUserId

                // display queue number and status
                // do not display other patients name
                val row = TextView(this).apply {
                    text = buildString {
                        append(number)
                        append(".")
                        append(status.replace("_", ""))

                        if (isMine) {
                            append(". YOU")
                        }
                    }
                    textSize = 16f
                    setPadding(16, 20, 16, 20)

                    if (isMine) {
                        setTypeface(null, Typeface.BOLD)

                        setBackgroundColor(
                            android.graphics.Color.rgb(
                                225, 240, 255
                            )
                        )
                    }
                }
                queueList.addView(row)
                // display the logged-in patient's ticket.
                if (isMine) {
                    myTicketId = document.id
                    myQueueNumber = number
                    myStatus = status

                    tvQueueNumber.text =
                        "Your queue number: $number"

                    tvQueueStatus.text =
                        "Status: ${status.replace("_", "")}"

                    // count waiting patients ahead
                    val peopleAhead = entries
                        .take(index)
                        .count {
                            it.getString("status") == "waiting"
                        }
                    tvPeopleAhead.text =
                        "People ahead: $peopleAhead"

                    cancelButton.isEnabled =
                        !isCancelling &&
                                (status == "waiting" || status == "delayed")
                }
            }
        }
        // check whether the patient has an active ticket.
        val myTicket = entries.firstOrNull {
            it.getString("userId") == currentUserId
        }
        if (myTicket == null) {
            myTicketId = null
            myQueueNumber = null
            myStatus = null

            tvQueueNumber.text =
                "Your queue number: Not joined"

            tvPeopleAhead.text =
                "People ahead: __"

            tvQueueStatus.text =
                "Status: Not in queue"

            joinButton.isEnabled = !isJoining
            cancelButton.isEnabled = false
        }
    }

    // join queue
    private fun joinQueue() {
        val userId = auth.currentUser?.uid ?: return
        if (isJoining) return

        isJoining = true
        joinButton.isEnabled = false

        db.collection("queueEntries")
            .whereEqualTo("userId", userId)
            .whereEqualTo("departmentName", departmentName)
            .get(Source.SERVER)
            .addOnSuccessListener { snapshot ->
                val alreadyJoined = snapshot.documents.any {
                    it.getString("status") in activeStatuses
                }
                if (alreadyJoined) {
                    Toast.makeText(
                        this,
                        "You already have an active queue ticket.",
                        Toast.LENGTH_LONG
                    ).show()

                    isJoining = false
                    joinButton.isEnabled = false

                    return@addOnSuccessListener
                }
                createQueueTicket(userId)
            }
            .addOnFailureListener {
                isJoining = false
                joinButton.isEnabled = true

                Toast.makeText(
                    this,
                    "Could not check your queue status.",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // create queue ticket
    private fun createQueueTicket(userId: String) {
        val counterRef = db.collection("QueueCounters")
            .document(counterDocumentId)

        val ticketRef = db.collection("queueEntries")
            .document()

        db.runTransaction { transaction ->
            val counter = transaction.get(counterRef)
            val nextNumber =
                (counter.getLong("lastNumber") ?: 0L) + 1L

            transaction.set(
                counterRef,
                mapOf("lastNumber" to nextNumber)
            )
            val ticket = hashMapOf(
                "userId" to userId,
                "queueNumber" to String.format(
                    Locale.US,
                    "Q%03d",
                    nextNumber
                ),
                "departmentName" to departmentName,
                "status" to "waiting",
                "createdAt" to FieldValue.serverTimestamp()
            )
            transaction.set(ticketRef, ticket)

            nextNumber
        }.addOnSuccessListener {
            isJoining = false
            Toast.makeText(
                this,
                "You have successfully joined the queue!",
                Toast.LENGTH_LONG
            ).show()

            // the real time listener will display the new ticket.
        }.addOnFailureListener {
            isJoining = false
            joinButton.isEnabled = true

            Toast.makeText(
                this,
                "Unable to join the queue. Please try again.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // refresh queue button
    private fun refreshQueue() {
        if (isRefreshing) return
        isRefreshing = true

        refreshButton.isEnabled = false
        refreshButton.text = "Refreshing..."

        db.collection("queueEntries")
            .whereEqualTo("departmentName", departmentName)
            .get(Source.SERVER)
            .addOnSuccessListener { snapshot ->
                renderQueue(snapshot.documents)
                Toast.makeText(
                    this,
                    "Queue refreshed successfully.",
                    Toast.LENGTH_LONG
                ).show()
            }
            .addOnFailureListener {
                Toast.makeText(
                    this,
                    "Unable to refresh the queue.",
                    Toast.LENGTH_LONG
                ).show()
            }
            .addOnCompleteListener {
                isRefreshing = false
                refreshButton.isEnabled = true
                refreshButton.text = "Refresh Queue"
            }
    }

    // cancel queue button
    private fun cancelQueue() {
        val userId = auth.currentUser?.uid
        val ticketId = myTicketId

        if (userId == null || ticketId == null) {
            Toast.makeText(
                this,
                "You do not have an active queue ticket.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        if (isCancelling) return

        AlertDialog.Builder(this)
            .setTitle("Cancel Queue Ticket?")
            .setMessage(
                "Are you sure you want to cancel " +
                        (myQueueNumber ?: "your ticket") + "?"
            )
            .setNegativeButton("Keep ticket", null)
            .setPositiveButton("Yes, Cancel") { _, _ ->
                performCancelQueue(userId, ticketId)
            }
            .show()
    }

    private fun performCancelQueue(userId: String, ticketId: String) {
        isCancelling = true
        cancelButton.isEnabled = false

        val ticketRef = db.collection("queueEntries")
            .document(ticketId)

        // check ownership and status before updating.
        db.runTransaction { transaction ->
            val ticket = transaction.get(ticketRef)

            if (!ticket.exists()) {
                throw IllegalStateException(
                    "Queue ticket not found."
                )
            }
            val ticketOwner = ticket.getString("userId")
            val currentStatus = ticket.getString("status")

            if (ticketOwner != userId) {
                throw IllegalStateException(
                    "You cannot cancel another patient's ticket."
                )
            }
            if (currentStatus !in listOf("waiting", "delayed")) {
                throw IllegalStateException(
                    "This ticket can no longer be cancelled."
                )
            }
            transaction.update(
                ticketRef,
                "status",
                "Cancelled"
            )
            null
        }.addOnSuccessListener {
            Toast.makeText(
                this,
                "Your queue ticket has been cancelled.",
                Toast.LENGTH_LONG
            ).show()
        }.addOnFailureListener { error ->
            Toast.makeText(
                this,
                error.message ?: "Cancellation failed.",
                Toast.LENGTH_LONG
            ).show()
        }.addOnCompleteListener {
            isCancelling = false
            cancelButton.isEnabled =
                myTicketId != null &&
                        myStatus in listOf("waiting", "delayed")
        }
    }

    // stop listener when screen closes
    override fun onDestroy() {
        queueListener?.remove()
        queueListener = null
        super.onDestroy()
    }
}
