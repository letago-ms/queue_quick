package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        // If a session is already active, skip login
        if (auth.currentUser != null) {
            routeUserByRole(auth.currentUser!!.uid)
            return
        }

        val email = findViewById<EditText>(R.id.etEmail)
        val password = findViewById<EditText>(R.id.etPassword)
        val loginButton = findViewById<Button>(R.id.btnLogin)
        val ssoButton = findViewById<Button>(R.id.btnSsoLogin)
        val registerText = findViewById<TextView>(R.id.tvRegister)

        // Password reveal toggle
        PasswordToggleHelper.attach(R.id.btnTogglePassword, password, this)

        ssoButton?.setOnClickListener {
            Toast.makeText(this, "Single Sign-On (SSO) coming soon", Toast.LENGTH_SHORT).show()
        }

        loginButton.setOnClickListener {
            val emailText = email.text.toString().trim()
            val passwordText = password.text.toString().trim()

            if (emailText.isEmpty() || passwordText.isEmpty()) {
                Toast.makeText(this, "Please enter your email and password", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            loginButton.isEnabled = false

            auth.signInWithEmailAndPassword(emailText, passwordText)
                .addOnCompleteListener { task ->
                    if (!task.isSuccessful) {
                        loginButton.isEnabled = true
                        Toast.makeText(
                            this,
                            "Invalid email or password: ${task.exception?.localizedMessage}",
                            Toast.LENGTH_LONG
                        ).show()
                        return@addOnCompleteListener
                    }

                    val uid = auth.currentUser?.uid
                    if (uid == null) {
                        loginButton.isEnabled = true
                        Toast.makeText(this, "Login failed: no user id", Toast.LENGTH_SHORT).show()
                        return@addOnCompleteListener
                    }

                    Toast.makeText(this, "Login successful", Toast.LENGTH_SHORT).show()
                    routeUserByRole(uid)
                }
        }

        registerText.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun routeUserByRole(uid: String) {
        firestore.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    Toast.makeText(this, "User profile missing", Toast.LENGTH_LONG).show()
                    auth.signOut()
                    return@addOnSuccessListener
                }
                val role = doc.getString("role") ?: "Patient"
                val target = if (role.equals("Staff", ignoreCase = true))
                    StaffHomeActivity::class.java
                else
                    PatientHomeActivity::class.java

                startActivity(Intent(this, target))
                finish()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load profile: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                auth.signOut()
            }
    }
}