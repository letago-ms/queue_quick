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

import android.content.MutableContextWrapper
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.FirebaseUser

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

        // Find the Forgot Password link on the login screen.
        val forgotPassword = findViewById<TextView>(R.id.txtForgotPassword)

// Send a password-reset email when the link is clicked.
        forgotPassword.setOnClickListener {
            val emailText = email.text.toString().trim()

            if (emailText.isEmpty()) {
                email.error = "Please enter your email address"
                return@setOnClickListener
            }

            auth.sendPasswordResetEmail(emailText)
                .addOnSuccessListener {
                    Toast.makeText(
                        this,
                        "If the account is eligible, a password reset email will be sent.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                .addOnFailureListener {
                    Toast.makeText(
                        this,
                        "Unable to send reset email. Please try again.",
                        Toast.LENGTH_LONG
                    ).show()
                }
        }

        // Password reveal toggle
        PasswordToggleHelper.attach(R.id.btnTogglePassword, password, this)

// Opens Google's account-selection interface when SSO is clicked.
        ssoButton?.setOnClickListener {
            startGoogleSignIn()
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


    // Opens Google Sign-In and authenticates the selected account with Firebase.
    private fun startGoogleSignIn() {

        // Uses the web client ID generated by your Firebase configuration.
        val googleOption = GetSignInWithGoogleOption.Builder(
            getString(R.string.google_signin_client_id)
        ).build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()

        // Ask Android to display the Google account-selection interface.
        CredentialManager.create(this).getCredentialAsync(
            MutableContextWrapper(this),
            request,
            null,
            ContextCompat.getMainExecutor(this),
            object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {

                override fun onResult(result: GetCredentialResponse) {
                    val credential = result.credential

                    // Verify that Google returned the expected credential.
                    if (credential !is CustomCredential ||
                        credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                    ) {
                        Toast.makeText(
                            this@LoginActivity,
                            "Invalid Google credential",
                            Toast.LENGTH_SHORT
                        ).show()
                        return
                    }

                    try {
                        // Extract the Google ID token.
                        val googleToken = GoogleIdTokenCredential
                            .createFrom(credential.data)
                            .idToken

                        // Exchange the Google token for a Firebase session.
                        val firebaseCredential =
                            GoogleAuthProvider.getCredential(googleToken, null)

                        auth.signInWithCredential(firebaseCredential)
                            .addOnSuccessListener { result ->
                                val user = result.user

                                if (user != null) {
                                    prepareGoogleUser(user)
                                } else {
                                    Toast.makeText(
                                        this@LoginActivity,
                                        "Google authentication failed",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            .addOnFailureListener { error ->
                                Toast.makeText(
                                    this@LoginActivity,
                                    "Google login failed: ${error.localizedMessage}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }

                    } catch (error: Exception) {
                        Toast.makeText(
                            this@LoginActivity,
                            "Unable to process Google account: ${error.localizedMessage}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                override fun onError(e: GetCredentialException) {
                    Toast.makeText(
                        this@LoginActivity,
                        "Google sign-in cancelled or failed: ${e.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }


    // Ensures Google users have a Firestore profile before entering QueueQuick.
    private fun prepareGoogleUser(user: FirebaseUser) {

        val userRef = firestore.collection("users").document(user.uid)

        userRef.get()
            .addOnSuccessListener { document ->

                // Existing users retain their original role and profile.
                if (document.exists()) {
                    routeUserByRole(user.uid)
                    return@addOnSuccessListener
                }

                // Extract the first name and surname from the Google account.
                val nameParts = user.displayName.orEmpty()
                    .trim()
                    .split("\\s+".toRegex())
                    .filter { it.isNotBlank() }

                // New Google users are registered as Patients by default.
                val profile = hashMapOf(
                    "name" to nameParts.firstOrNull().orEmpty(),
                    "surname" to nameParts.drop(1).joinToString(" "),
                    "email" to user.email.orEmpty(),
                    "phone" to "",
                    "role" to "Patient"
                )

                // Save the profile to Firestore before opening the home screen.
                userRef.set(profile)
                    .addOnSuccessListener {
                        routeUserByRole(user.uid)
                    }
                    .addOnFailureListener { error ->
                        auth.signOut()
                        Toast.makeText(
                            this,
                            "Could not create profile: ${error.localizedMessage}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
            }
            .addOnFailureListener { error ->
                auth.signOut()
                Toast.makeText(
                    this,
                    "Could not load profile: ${error.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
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