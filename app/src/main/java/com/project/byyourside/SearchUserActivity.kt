package com.project.byyourside

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class SearchUserActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var confirmButton: Button
    private lateinit var adapter: UserAdapter
    private var selectedUser: User? = null

    private val db = FirebaseFirestore.getInstance()
    private val currentCaregiverId = FirebaseAuth.getInstance().currentUser?.email

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search_user)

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
                saveRelation(user.email)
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
                                    email = doc.getString("email") ?: "",
                                    unreadMessages = 0
                                )
                                userList.add(user)
                            }
                        }
                        adapter.submitList(userList)
                    }
            }
    }

    private fun saveRelation(userEmail: String) {
        if (currentCaregiverId == null) return

        val data = mapOf(
            "userId" to userEmail,
            "caregiverId" to currentCaregiverId
        )

        db.collection("relazioni")
            .document()
            .set(data)
            .addOnSuccessListener {
                finish() // torna alla home
            }
            .addOnFailureListener {
                Toast.makeText(this, "Errore nel salvataggio", Toast.LENGTH_SHORT).show()
            }
    }
}