package com.project.byyourside.ui.auth

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.google.firebase.messaging.FirebaseMessaging
import com.project.byyourside.alarm.ActivityAlarmScheduler
import com.project.byyourside.R
import com.project.byyourside.ui.home.HomeCaregiver
import com.project.byyourside.ui.home.HomeUser


class Login : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private var db = Firebase.firestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_login)
        auth = FirebaseAuth.getInstance()

        val signUp = findViewById<Button>(R.id.buttonCreateAccount)
        signUp.setOnClickListener {
            startActivity(Intent(this, Registration::class.java))
        }

        val logIn = findViewById<Button>(R.id.buttonLogin)

        logIn.setOnClickListener {
            loginUser()
        }
    }

    public override fun onStart(){
        super.onStart()
        val currentUser = auth.currentUser
        if (currentUser != null) {
            db.collection("users")
                .whereEqualTo("email", currentUser.email)
                .get()
                .addOnSuccessListener { documents ->
                    if (!documents.isEmpty) {
                        val userType = documents.documents[0].getString("userType")
                        if (userType == "User") {
                            startActivity(Intent(this, HomeUser::class.java))
                        } else {
                            startActivity(Intent(this, HomeCaregiver::class.java))
                        }
                        finish() // chiude la schermata di login
                    }
                }
        }
    }

    private fun loginUser(){
        val email = findViewById<EditText>(R.id.Email)
        val password = findViewById<EditText>(R.id.Password)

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
                val user = auth.currentUser
                if(user != null){
                    db.collection("users").whereEqualTo("email",user.email).get().addOnSuccessListener { documents ->
                        if(!documents.isEmpty){
                            val userType = documents.documents[0].getString("userType")
                            val userId = documents.documents[0].id

                            FirebaseMessaging.getInstance().token
                                .addOnSuccessListener { token ->
                                    Log.d("FCM_TOKEN", "Token ottenuto al login: $token")
                                    db.collection("users").document(userId).update("token", token)
                                        .addOnSuccessListener {
                                            Log.d("FCM_TOKEN", "Token salvato nel database per: ${user.email}")
                                        }
                                        .addOnFailureListener { e ->
                                            Log.e("FCM_TOKEN", "Errore salvataggio token", e)
                                        }
                                }

                            if(userType!=null) {
                                if (userType == "User") {
                                    disableAllAlarmsForUser(user.email?:"")
                                    startActivity(Intent(this, HomeUser::class.java))
                                } else {
                                    startActivity(Intent(this, HomeCaregiver::class.java))
                                }

                            }
                        }
                    }.addOnFailureListener{ exception ->
                        Log.w("Errore durante il recupero del tipo di utente",exception)
                    }
                }
            } else {
                Toast.makeText(this, getString(R.string.errorLogin), Toast.LENGTH_SHORT).show()
            }
        }

    }

    private fun disableAllAlarmsForUser(userEmail: String) {
        val db = FirebaseFirestore.getInstance()
        val alarmScheduler = ActivityAlarmScheduler(this)

        db.collection("alarms")
            .whereEqualTo("userId", userEmail)
            .whereEqualTo("isEnabled", true)
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (!querySnapshot.isEmpty) {
                    val batch = db.batch()

                    querySnapshot.documents.forEach { document ->
                        val alarmId = document.id
                        val alarmTitle = document.getString("title") ?: "N/A"

                        alarmScheduler.cancelAlarm(alarmId)

                        batch.update(document.reference, "isEnabled", false)

                        Log.d("LOGIN_ALARMS", "Allarme disattivato: $alarmTitle")
                    }

                    // Esegui il batch update
                    batch.commit()
                        .addOnSuccessListener {
                            Log.d("LOGIN_ALARMS", "allarmi disattivati per l'utente: $userEmail")
                        }
                        .addOnFailureListener { e ->
                            Log.e("LOGIN_ALARMS", "Errore disattivazione allarmi: ${e.message}")
                        }
                } else {
                    Log.d("LOGIN_ALARMS", "ℹNessun allarme attivo trovato per: $userEmail")
                }
            }
            .addOnFailureListener { e ->
                Log.e("LOGIN_ALARMS", "Errore ricerca allarmi: ${e.message}")
            }
    }
}