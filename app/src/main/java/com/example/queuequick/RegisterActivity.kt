package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class RegisterActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_register)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        val name = findViewById<EditText>(R.id.etName)
        val surname = findViewById<EditText>(R.id.etSurname)
        val email = findViewById<EditText>(R.id.etEmail)
        val password = findViewById<EditText>(R.id.etPassword)
        val roleSpinner = findViewById<Spinner>(R.id.spinnerRole)
        val registerButton = findViewById<Button>(R.id.btnRegister)
        val loginText = findViewById<TextView>(R.id.tvLogin)

        // Password reveal toggle
        PasswordToggleHelper.attach(R.id.btnToggleRegisterPassword, password, this)

        val roles = arrayOf("Patient", "Staff")
        roleSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            roles
        )

        registerButton.setOnClickListener {
            val nameText = name.text.toString().trim()
            val surnameText = surname.text.toString().trim()
            val emailText = email.text.toString().trim()
            val passwordText = password.text.toString().trim()
            val roleText = roleSpinner.selectedItem.toString()

            if (nameText.isEmpty() || surnameText.isEmpty() ||
                emailText.isEmpty() || passwordText.isEmpty()
            ) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (passwordText.length < 6) {
                Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            registerButton.isEnabled = false

            // 1) Create the Firebase Auth user
            auth.createUserWithEmailAndPassword(emailText, passwordText)
                .addOnCompleteListener { task ->
                    if (!task.isSuccessful) {
                        registerButton.isEnabled = true
                        Toast.makeText(
                            this,
                            "Registration failed: ${task.exception?.localizedMessage}",
                            Toast.LENGTH_LONG
                        ).show()
                        return@addOnCompleteListener
                    }

                    val uid = auth.currentUser?.uid
                    if (uid == null) {
                        registerButton.isEnabled = true
                        Toast.makeText(this, "Registration failed: no user id", Toast.LENGTH_SHORT).show()
                        return@addOnCompleteListener
                    }

                    // 2) Save the profile document in Firestore
                    val userDoc = hashMapOf(
                        "uid" to uid,
                        "name" to nameText,
                        "surname" to surnameText,
                        "email" to emailText,
                        "role" to roleText,
                        "createdAt" to System.currentTimeMillis()
                    )

                    firestore.collection("users").document(uid)
                        .set(userDoc)
                        .addOnSuccessListener {
                            // Sign out the auto-signed-in user so Login shows properly
                            auth.signOut()

                            Toast.makeText(
                                this,
                                "Registration successful. Please sign in.",
                                Toast.LENGTH_LONG
                            ).show()

                            startActivity(Intent(this, LoginActivity::class.java))
                            finish()
                        }
                        .addOnFailureListener { e ->
                            registerButton.isEnabled = true
                            Toast.makeText(
                                this,
                                "Profile save failed: ${e.localizedMessage}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                }
        }

        loginText.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }
}