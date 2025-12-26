package com.project.byyourside.ui.search

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.project.byyourside.R
import com.project.byyourside.adapter.user.UserAdapter
import com.project.byyourside.model.User

class SearchUserActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var confirmButton: Button
    private lateinit var adapter: UserAdapter
    private lateinit var emptyText: TextView
    private var selectedUser: User? = null

    private val db = FirebaseFirestore.getInstance()
    private val currentCaregiverId = FirebaseAuth.getInstance().currentUser?.email

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search_user)

        findViewById<ImageButton>(R.id.btnBackStatus).setOnClickListener { finish() }
        emptyText = findViewById(R.id.tvEmptyUsers)

        recyclerView = findViewById(R.id.recyclerViewUsers)
        confirmButton = findViewById(R.id.buttonConfirmUser)
        confirmButton.visibility = View.GONE

        adapter = UserAdapter { user ->
            selectedUser = user
            confirmButton.visibility = View.VISIBLE
        }

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        confirmButton.setOnClickListener {
            selectedUser?.let { user ->
                saveRelation(user)
            }
        }

        loadUsers()
    }

    private fun loadUsers() {
        db.collection("relazioni")
            .get()
            .addOnSuccessListener { relazioni ->
                val emails = relazioni.mapNotNull { it.getString("userId")}

                db.collection("users")
                    .whereEqualTo("userType", "User")
                    .get()
                    .addOnSuccessListener { result ->
                        val userList = mutableListOf<User>()
                        for (doc in result) {
                            if (!emails.contains(doc.getString("email"))) {
                                val user = User(
                                    name = doc.getString("name")
                                        ?.replaceFirstChar { it.uppercaseChar() } ?: "",
                                    surname = doc.getString("surname")
                                        ?.replaceFirstChar { it.uppercaseChar() } ?: "",
                                    email = doc.getString("email") ?: ""
                                )
                                userList.add(user)
                            }
                        }
                        adapter.submitList(userList)
                        if (userList.isEmpty()) {
                            emptyText.visibility = View.VISIBLE
                            recyclerView.visibility = View.GONE
                            confirmButton.visibility = View.GONE
                            selectedUser = null
                        } else {
                            emptyText.visibility = View.GONE
                            recyclerView.visibility = View.VISIBLE
                        }
                    }
            }
    }

    private fun saveRelation(user: User) {
        if (currentCaregiverId == null) return

        val data = mapOf(
            "userId" to user.email,
            "caregiverId" to currentCaregiverId
        )

        db.collection("relazioni")
            .document()
            .set(data)
            .addOnSuccessListener {
                val fullname = getString(R.string.full_name_format, intent.getStringExtra("name"), intent.getStringExtra("surname"))
                addNotification(
                    user.email,
                    fullname,
                )
                finish()
            }
            .addOnFailureListener {
                Toast.makeText(this, getString(R.string.err_save_relation), Toast.LENGTH_SHORT).show()            }
    }
    private fun addNotification(userId:String?,utente:String){
        val notification = hashMapOf(
            "userId" to userId,
            "utente" to utente,
            "type" to "new_caregiver",
            "read" to false,
            "timestamp" to com.google.firebase.Timestamp.now()
        )
        db.collection("notifications")
            .add(notification)
            .addOnSuccessListener {
                Log.d("Notifications", "Notifica aggiunta con successo")
            }
            .addOnFailureListener{
                Log.e("Notifications", "Errore durante l'aggiunta della notifica: ${it.message}")
            }
    }
}