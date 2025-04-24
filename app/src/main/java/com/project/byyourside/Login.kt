package com.project.byyourside

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth

class Login : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_login)

        val signUp = findViewById<Button>(R.id.buttonCreateAccount)
        signUp.setOnClickListener {
            startActivity(Intent(this, Registration::class.java))
        }

        var logIn = findViewById<Button>(R.id.buttonLogin)

        logIn.setOnClickListener {
            loginUser()
        }
    }

    public fun OnStart(){
        super.onStart()
        val currentUser = auth.currentUser
        if(currentUser != null){
            //startActivity(Intent(this, Home::class.java))
        }
    }

    fun loginUser(){
        var email = findViewById<EditText>(R.id.Email)
        var password = findViewById<EditText>(R.id.Password)

        if(email.text.toString().isEmpty()){
            email.error = getString(R.string.errorEmail)
            email.requestFocus()
            return
        }

        if(password.text.toString().isEmpty()){
            password.error = getString(R.string.errorPassword)
            password.requestFocus()
            return
        }

        if(!Patterns.EMAIL_ADDRESS.matcher(email.text.toString()).matches()){
            password.error = getString(R.string.errorMatchEmail)
            password.requestFocus()
            return
        }

        auth.signInWithEmailAndPassword(email.text.toString(),password.text.toString()).addOnCompleteListener(this) { task ->
            if (task.isSuccessful) {
                //startActivity(Intent(this, Home::class.java))
            } else {
                Toast.makeText(this, getString(R.string.errorLogin), Toast.LENGTH_SHORT).show()
            }
        }

    }
}