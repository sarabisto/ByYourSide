package com.project.byyourside

import android.content.Intent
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
    private val userList = mutableListOf<User>()
    private lateinit var adapter: UserAdapter
    private var selectedUser: User? = null

    private val db = FirebaseFirestore.getInstance()
    private val currentCaregiverId = FirebaseAuth.getInstance().currentUser?.uid

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search_user)

        recyclerView = findViewById(R.id.recyclerViewUsers)
        confirmButton = findViewById(R.id.buttonConfirmUser)
        confirmButton.visibility = View.GONE

        adapter = UserAdapter(userList) { user ->
            selectedUser = user
            confirmButton.visibility = View.VISIBLE
        }

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        confirmButton.setOnClickListener {
            selectedUser?.let { user ->
                saveRelation(user.id)
            }
        }

        loadUsers()
    }

    private fun loadUsers() {
        db.collection("users")
            .whereEqualTo("userType", "User")
            .get()
            .addOnSuccessListener { result ->
                userList.clear()
                for (doc in result) {
                    val user = User(
                        id = doc.id,
                        name = doc.getString("name")?.replaceFirstChar { it.uppercaseChar() } ?: "",
                        surname = doc.getString("surname")?.replaceFirstChar { it.uppercaseChar() } ?: "",
                        email = doc.getString("email") ?: ""
                    )
                    userList.add(user)
                }
                adapter.notifyDataSetChanged()
            }
    }

    private fun saveRelation(userId: String) {
        if (currentCaregiverId == null) return

        val data = mapOf(
            "userId" to userId,
            "caregiverId" to currentCaregiverId
        )

        db.collection("relazioni")
            .document(userId)
            .set(data)
            .addOnSuccessListener {
                Toast.makeText(this, "Utente assegnato", Toast.LENGTH_SHORT).show()
                finish() // torna alla home
            }
            .addOnFailureListener {
                Toast.makeText(this, "Errore nel salvataggio", Toast.LENGTH_SHORT).show()
            }
    }
}