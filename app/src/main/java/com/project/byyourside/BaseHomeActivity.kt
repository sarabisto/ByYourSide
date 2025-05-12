package com.project.byyourside

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth

abstract class BaseHomeActivity:AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var navigationView: NavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(getLayoutResource())

        setupCommonViews()
        setupSpecificViews()
        setupGreetingText()
    }

    abstract fun getLayoutResource(): Int
    abstract fun setupSpecificViews()

    private fun setupCommonViews(){
        navigationDrawer()
        natigationListener()
    }

    private fun navigationDrawer(){

        drawerLayout = findViewById(R.id.drawer_layout)
        navigationView = findViewById(R.id.navigationView)

        navigationView.setNavigationItemSelectedListener { menuItem ->
            // Handle menu item selected
            menuItem.isChecked = true

            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }
        onBackPressedDispatcher.addCallback(this, callback)
    }

    private val callback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (::drawerLayout.isInitialized && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                drawerLayout.closeDrawer(GravityCompat.START)
            } else {
                isEnabled = false // Disabilita temporaneamente per evitare ricorsione
                onBackPressedDispatcher.onBackPressed()
            }
        }
    }

    private fun natigationListener(){
        navigationView.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_logout -> {
                    logoutUser()
                    true
                }
                R.id.action_search -> {
                    val menuItemTitle = menuItem.title.toString()
                    if (menuItemTitle == "Cerca Caregiver") {
                        startActivity(Intent(this, SearchCaregiverActivity::class.java))
                    } else if (menuItemTitle == "Cerca Utente") {
                        startActivity(Intent(this, SearchUserActivity::class.java))
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun logoutUser() {
        AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Sei sicuro di voler uscire?")
            .setPositiveButton("Sì") { _, _ ->
                FirebaseAuth.getInstance().signOut()  // Esempio con Firebase
                startActivity(Intent(this, Login::class.java))
                finish()
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun setupGreetingText(){
        val greetingText = findViewById<TextView>(R.id.greetingText)

        val headerView = navigationView.getHeaderView(0)
        val nameSurnameText = headerView.findViewById<TextView>(R.id.textViewName)
        val emailText = headerView.findViewById<TextView>(R.id.textViewEmail)

        val menu = navigationView.menu
        val searchMenuItem = menu.findItem(R.id.action_search)

        val user = FirebaseAuth.getInstance().currentUser
        val email = user?.email

        if (email != null) {
            val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
            db.collection("users")
                .whereEqualTo("email", email)
                .get()
                .addOnSuccessListener { result ->
                    if (!result.isEmpty) {
                        val document = result.documents[0]
                        val name = document.getString("name")?.replaceFirstChar { it.uppercaseChar() } ?: "Utente"
                        val surname = document.getString("surname")?.replaceFirstChar { it.uppercaseChar() } ?: "Utente"
                        greetingText.text = getString(R.string.greeting_message, name)

                        val userType = document.getString("userType") ?: "user"
                        searchMenuItem?.title = if (userType == "User") "Cerca Caregiver" else "Cerca Utente"

                        nameSurnameText.text = getString(R.string.full_name_format, name, surname)
                        emailText.text = email

                        val caregiverInfoText = headerView.findViewById<TextView>(R.id.textViewCaregiverInfo)
                        val userId = FirebaseAuth.getInstance().currentUser?.uid

                        if (userId != null) {
                            db.collection("relazioni")
                                .document(userId)
                                .get()
                                .addOnSuccessListener { relazione ->
                                    if (relazione.exists()) {
                                        searchMenuItem?.isVisible = false
                                        val caregiverId = relazione.getString("caregiverId")
                                        if (caregiverId != null) {
                                            db.collection("users")
                                                .whereEqualTo("email", caregiverId)
                                                .get()
                                                .addOnSuccessListener { result ->
                                                    val document = result.documents[0]
                                                    val caregiverName = document.getString("name")?.replaceFirstChar { it.uppercaseChar() } ?: ""
                                                    val caregiverSurname = document.getString("surname")?.replaceFirstChar { it.uppercaseChar() } ?: ""
                                                    caregiverInfoText.text = "Caregiver: $caregiverName $caregiverSurname"
                                                }
                                                .addOnFailureListener {
                                                    caregiverInfoText.text = "Caregiver assegnato"
                                                }
                                        } else {
                                            caregiverInfoText.text = "Caregiver assegnato"
                                        }
                                    } else {
                                        caregiverInfoText.text = ""
                                    }
                                }
                        }
                    } else {
                        greetingText.text = getString(R.string.greeting_message, "Utente")
                    }
                }
                .addOnFailureListener {
                    greetingText.text = getString(R.string.greeting_message, "Utente")
                }
        }
    }

}