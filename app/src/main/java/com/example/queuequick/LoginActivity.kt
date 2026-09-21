package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat


class LoginActivity : AppCompatActivity() {
    private lateinit var databaseHelper: DatabaseHelper
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_login)

        databaseHelper= DatabaseHelper(this)

        val email=findViewById<EditText>(R.id.etEmail)
        val password=findViewById<EditText>(R.id.etPassword)
        val loginButton=findViewById<Button>(R.id.btnLogin)
        val registerText=findViewById<TextView>(R.id.tvRegister)

        loginButton.setOnClickListener {
            val emailText=email.text.toString().trim()
            val passwordText=password.text.toString().trim()

            if(
                emailText.isEmpty() ||
                passwordText.isEmpty()
            ){
                Toast.makeText(
                    this,
                    "Please enter your email and password",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }
            val role=databaseHelper.loginUser(
                emailText,
                passwordText
            )
            if(role !=null){
                Toast.makeText(
                    this,
                    "Login successful",
                    Toast.LENGTH_SHORT
                ).show()
                if(role=="Patient"){
                    val intent= Intent(
                        this,
                        PatientHomeActivity::class.java
                    )
                    startActivity(intent)
                }else{
                    val intent=Intent(
                        this,
                        StaffHomeActivity::class.java
                    )
                    startActivity(intent)
                }
                finish()
            }else{
                Toast.makeText(
                    this,
                    "Invalid email or password",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        registerText.setOnClickListener {
            val intent=Intent(
                this,
                RegisterActivity::class.java
            )
            startActivity(intent)
        }
    }
}